package com.game.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductCraftTest {
    @Test
    fun dailyGoalTrackerTracksSameDayConsecutiveAndResetStreaks() {
        var today = 100L
        val tracker = DailyGoalTracker(prefs = null, todayProvider = { today })
        assertEquals(0, tracker.currentTodayCount())
        assertEquals(0, tracker.currentStreakDays())
        assertFalse(tracker.isGoalReachedToday())

        repeat(4) { tracker.recordActivity() }
        assertEquals(4, tracker.currentTodayCount())
        assertEquals(1, tracker.currentStreakDays())
        assertFalse(tracker.isGoalReachedToday())

        tracker.recordActivity()
        assertEquals(5, tracker.currentTodayCount())
        assertTrue(tracker.isGoalReachedToday())
        assertEquals(1.0f, tracker.progressFractionToday(), 0.001f)

        // Consecutive day keeps and increments streak
        today = 101L
        assertEquals(0, tracker.currentTodayCount())
        assertEquals(1, tracker.currentStreakDays())
        tracker.recordActivity()
        assertEquals(2, tracker.currentStreakDays())

        // Skipping a day resets streak back to 1 on next activity
        today = 105L
        assertEquals(0, tracker.currentStreakDays())
        tracker.recordActivity()
        assertEquals(1, tracker.currentStreakDays())
    }

    @Test
    fun quizResultSummaryComputesThreeStarThresholds() {
        assertEquals(3, QuizResultSummary.starsFor(10, 10))
        assertEquals(3, QuizResultSummary.starsFor(9, 10))
        assertEquals(2, QuizResultSummary.starsFor(8, 10))
        assertEquals(2, QuizResultSummary.starsFor(6, 10))
        assertEquals(1, QuizResultSummary.starsFor(5, 10))
        assertEquals("⭐⭐☆", QuizResultSummary.starRow(2))
    }

    @Test
    fun routeQuestionPoolPrefersMatchingDomainsAndFallsBackCleanly() {
        fun sample(id: String, domain: String) = KnowledgeQuestion(
            id, 1, domain, "主题", "单选题", 1, "题$id", "答", listOf("答", "B", "C", "D"), "解", ""
        )
        val nature = ExplorerRoutes.byId("nature")
        val mixedPool = listOf(
            sample("n1", "自然科学"), sample("n2", "自然科学"),
            sample("n3", "环境保护"), sample("n4", "自然科学"),
            sample("g1", "地理"), sample("g2", "地理")
        )
        val matched = ExplorerBoardEngine.routeQuestionPool(nature, mixedPool)
        assertEquals(4, matched.size)
        assertTrue(matched.all { it.domain in nature.preferredDomains })

        // Too few matching questions -> safely falls back to full grade-filtered pool
        val geoPool = listOf(sample("n1", "自然科学"), sample("g1", "地理"), sample("g2", "地理"), sample("g3", "地理"))
        assertEquals(geoPool, ExplorerBoardEngine.routeQuestionPool(nature, geoPool))
    }

    @Test
    fun wonderUpgradeTechHalfPriceAndBuyoutWorkAccurately() {
        val tech = ExplorerRoutes.byId("tech")
        val nature = ExplorerRoutes.byId("nature")
        val techWonder = tech.tiles[1]
        val natureWonder = nature.tiles[1]
        assertTrue(ExplorerBoardEngine.upgradeCost(tech, techWonder, 1) < ExplorerBoardEngine.upgradeCost(nature, natureWonder, 1))

        // Upgrade own wonder from 1★ to 2★
        var own = ExplorerBoardEngine.newGame("tech", BoardMode.SOLO_AI)
        own = own.copy(
            owners = mapOf(1 to 0),
            tileLevels = mapOf(1 to 1),
            players = listOf(own.players[0].copy(position = 0, coins = 30, cards = listOf(1)), own.players[1])
        )
        val promptUpgrade = ExplorerBoardEngine.move(own, listOf(0))
        assertEquals(BoardPhase.DECISION, promptUpgrade.phase)
        assertEquals(BoardDecisionKind.UPGRADE, promptUpgrade.decisionKind)
        val upgraded = ExplorerBoardEngine.decideWonder(promptUpgrade, accept = true)
        assertEquals(2, upgraded.levelOf(1))
        assertEquals(2, upgraded.starsOf(0))

        // Buyout rival wonder on "life" route
        val life = ExplorerRoutes.byId("life")
        var rival = ExplorerBoardEngine.newGame("life", BoardMode.FAMILY, playerCount = 2)
        rival = rival.copy(
            owners = mapOf(1 to 1),
            tileLevels = mapOf(1 to 1),
            players = listOf(rival.players[0].copy(position = 0, coins = 50, cards = listOf(1)), rival.players[1].copy(coins = 10))
        )
        val promptBuyout = ExplorerBoardEngine.move(rival, listOf(0))
        assertEquals(BoardPhase.DECISION, promptBuyout.phase)
        assertEquals(BoardDecisionKind.BUYOUT, promptBuyout.decisionKind)
        val boughtOut = ExplorerBoardEngine.decideWonder(promptBuyout, accept = true)
        assertEquals(0, boughtOut.owners[1])
        assertEquals(1, boughtOut.levelOf(1))
        assertTrue(boughtOut.players[1].coins > 10)
    }

    @Test
    fun campDividendsEarnedStarsMechanicTipsAndStorePersistNewFields() {
        val nature = ExplorerRoutes.byId("nature")
        val poetry = ExplorerRoutes.byId("poetry")
        assertEquals(19, ExplorerBoardEngine.campBonusCoins(nature, playerStars = 2))
        assertEquals(14, ExplorerBoardEngine.campBonusCoins(poetry, playerStars = 2))
        assertEquals(3, ExplorerBoardEngine.earnedStars(nature, turns = 5))
        assertEquals(2, ExplorerBoardEngine.earnedStars(nature, turns = 8))
        assertEquals(1, ExplorerBoardEngine.earnedStars(nature, turns = 15))

        val poetryState = ExplorerBoardEngine.newGame("poetry", BoardMode.SOLO_AI)
        assertNotNull(ExplorerBoardEngine.explorerMechanicTip(poetryState))
        assertNull(ExplorerBoardEngine.explorerMechanicTip(poetryState, dismissed = setOf("tip_combo")))

        val dir = kotlin.io.path.createTempDirectory("board_v2_store_").toFile()
        try {
            val store = ExplorerBoardStore(dir)
            val state = poetryState.copy(
                phase = BoardPhase.DECISION,
                decisionKind = BoardDecisionKind.UPGRADE,
                owners = mapOf(1 to 0),
                tileLevels = mapOf(1 to 2)
            )
            store.save(ExplorerBoardArchive(clearedRoutes = setOf("nature"), bestStars = mapOf("nature" to 3), savedGames = mapOf("poetry" to state)))
            val loaded = store.load()
            assertEquals(3, loaded.bestStars["nature"])
            val restored = loaded.savedGames["poetry"]
            assertNotNull(restored)
            assertEquals(BoardDecisionKind.UPGRADE, restored?.decisionKind)
            assertEquals(2, restored?.levelOf(1))
        } finally {
            dir.deleteRecursively()
        }
    }
}
