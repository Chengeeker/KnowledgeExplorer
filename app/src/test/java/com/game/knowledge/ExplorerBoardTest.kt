package com.game.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class ExplorerBoardTest {
    @Test
    fun allSixRoutesHaveValidTilesAndGoals() {
        assertEquals(6, ExplorerRoutes.all.size)
        ExplorerRoutes.all.forEach { route ->
            assertTrue("Route ${route.id} needs >= 12 tiles", route.tiles.size >= 12)
            assertEquals(BoardTileKind.CAMP, route.tiles.first().kind)
            val wonders = route.tiles.count { it.kind == BoardTileKind.WONDER }
            assertTrue("Route ${route.id} needs wonders >= targetStamps", wonders >= route.targetStamps)
            assertEquals(route.tiles.indices.toList(), route.tiles.map { it.index })
        }
    }

    @Test
    fun questionTokenPreventsDoubleRewardAndRejectsStaleTokens() {
        var state = ExplorerBoardEngine.newGame("nature", BoardMode.SOLO_AI)
        val initialCoins = state.currentPlayer.coins
        val initialCards = state.currentPlayer.cards.size
        state = ExplorerBoardEngine.beginQuestion(state, "q1", token = 777L)

        // Wrong token does nothing
        val (unchanged, awardedWrong) = ExplorerBoardEngine.resolveQuestion(state, 999L, true)
        assertFalse(awardedWrong)
        assertEquals(initialCoins, unchanged.currentPlayer.coins)

        // Correct token awards ONCE
        val (after, awardedFirst) = ExplorerBoardEngine.resolveQuestion(state, 777L, true, Random(1))
        assertTrue(awardedFirst)
        assertEquals(initialCoins + ExplorerBoardEngine.QUIZ_REWARD_COINS, after.currentPlayer.coins)
        assertEquals(initialCards + 1, after.currentPlayer.cards.size)

        // Replaying same token is a no-op
        val (replayed, awardedAgain) = ExplorerBoardEngine.resolveQuestion(after, 777L, true, Random(2))
        assertFalse(awardedAgain)
        assertEquals(after.currentPlayer.coins, replayed.currentPlayer.coins)
        assertEquals(after.currentPlayer.cards.size, replayed.currentPlayer.cards.size)
    }

    @Test
    fun stepCardsSupportSingleSumAndDifference() {
        val cards = listOf(1, 3, 2)
        assertEquals(3, ExplorerBoardEngine.stepValue(cards, listOf(1)))
        assertEquals(4, ExplorerBoardEngine.stepValue(cards, listOf(0, 1), subtract = false))
        assertEquals(2, ExplorerBoardEngine.stepValue(cards, listOf(0, 1), subtract = true))
        assertNull(ExplorerBoardEngine.stepValue(cards, emptyList()))
        assertNull(ExplorerBoardEngine.stepValue(cards, listOf(0, 0)))
        assertNull(ExplorerBoardEngine.stepValue(listOf(2, 2), listOf(0, 1), subtract = true))
    }

    @Test
    fun wonderPurchaseVictoryAndFamilyModePlayerCount() {
        val family = ExplorerBoardEngine.newGame("world", BoardMode.FAMILY, playerCount = 4)
        assertEquals(4, family.players.size)
        assertTrue(family.players.none { it.isAi })

        // Move player 0 onto tile 1 (Butterfly Valley, cost 12)
        var state = ExplorerBoardEngine.newGame("nature", BoardMode.SOLO_AI)
        state = ExplorerBoardEngine.move(state, listOf(0)) // card 1 -> tile 1
        assertEquals(BoardPhase.DECISION, state.phase)
        assertEquals(1, state.currentPlayer.position)

        // Buying wonder deducts cost, records ownership, advances turn to AI
        val bought = ExplorerBoardEngine.decideWonder(state, accept = true)
        assertEquals(BoardPhase.READY, bought.phase)
        assertEquals(0, bought.owners[1])
        assertEquals(13, bought.players[0].coins)
        assertEquals(1, bought.currentPlayerIndex)
        assertFalse(bought.coachActive)

        // Reaching target coins triggers victory immediately
        val rich = state.copy(
            phase = BoardPhase.READY,
            players = listOf(state.players[0].copy(coins = 50, cards = listOf(2)), state.players[1])
        )
        val won = ExplorerBoardEngine.move(rich, listOf(0)) // lands on treasure tile 3 (+12) -> 62 >= 55
        assertEquals(BoardPhase.FINISHED, won.phase)
        assertEquals(0, won.winnerId)
    }

    @Test
    fun rivalVisitFeeTransfersCoinsBetweenPlayers() {
        var state = ExplorerBoardEngine.newGame("nature", BoardMode.FAMILY, playerCount = 2)
        state = state.copy(
            owners = mapOf(1 to 0),
            currentPlayerIndex = 1,
            players = listOf(
                state.players[0].copy(coins = 20),
                state.players[1].copy(coins = 20, position = 0, cards = listOf(1))
            )
        )
        val after = ExplorerBoardEngine.move(state, listOf(0))
        // Tile 1 cost=12, bonus=max(5, 12/3)=5
        assertEquals(25, after.players[0].coins)
        assertEquals(15, after.players[1].coins)
    }

    @Test
    fun dualSlotStoreSavesLoadsAndRecoversFromSingleCorruptSlot() {
        val dir = kotlin.io.path.createTempDirectory("board_store_test_").toFile()
        try {
            val store = ExplorerBoardStore(dir)
            val s1 = ExplorerBoardEngine.newGame("nature", BoardMode.SOLO_AI)
            val a1 = store.save(ExplorerBoardArchive(clearedRoutes = setOf("nature"), bestTurns = mapOf("nature" to 6), savedGames = mapOf("nature" to s1)))
            assertEquals(1L, a1.generation)
            val s2 = s1.copy(turnNumber = 3)
            val a2 = store.save(a1.copy(savedGames = mapOf("nature" to s2)))
            assertEquals(2L, a2.generation)

            // Corrupt slot B (generation 2); store must transparently recover slot A (generation 1)
            File(dir, "explorer_board_b.dat").writeText("{corrupted")
            val recovered = store.load()
            assertEquals(1L, recovered.generation)
            assertEquals(setOf("nature"), recovered.clearedRoutes)
            assertEquals(6, recovered.bestTurns["nature"])
            assertNotNull(recovered.savedGames["nature"])
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun coachProgressesThroughFirstTurnStepsAndHidesOnOtherRoutes() {
        val other = ExplorerBoardEngine.newGame("poetry", BoardMode.SOLO_AI)
        assertNull(ExplorerBoardEngine.explorerCoachStep(other, 0))

        var state = ExplorerBoardEngine.newGame("nature", BoardMode.SOLO_AI)
        assertEquals(1, ExplorerBoardEngine.explorerCoachStep(state, 0)?.stepIndex)
        state = state.copy(answeredThisTurn = true)
        assertEquals(2, ExplorerBoardEngine.explorerCoachStep(state, 0)?.stepIndex)
        assertEquals(3, ExplorerBoardEngine.explorerCoachStep(state, 1)?.stepIndex)
        state = state.copy(phase = BoardPhase.DECISION)
        assertEquals(4, ExplorerBoardEngine.explorerCoachStep(state, 0)?.stepIndex)
        state = state.copy(coachActive = false)
        assertNull(ExplorerBoardEngine.explorerCoachStep(state, 0))
    }
}
