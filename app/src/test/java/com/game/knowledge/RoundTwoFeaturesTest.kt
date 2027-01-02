package com.game.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class RoundTwoFeaturesTest {
    @Test
    fun tapGuardBlocksCrossLayerDoubleTapAndAllowsSameLayerOrFarTaps() {
        val guard = TapGuard()
        // Initial tap on layer A
        assertFalse(guard.block("A", time = 1000L, xDp = 100f, yDp = 200f))
        // Repeated tap on SAME layer is allowed immediately
        assertFalse(guard.block("A", time = 1050L, xDp = 100f, yDp = 200f))
        // Cross-layer tap within 450ms and 28dp is blocked
        assertTrue(guard.block("B", time = 1200L, xDp = 110f, yDp = 210f))
        // Third rapid tap is ALSO blocked because last was updated
        assertTrue(guard.block("B", time = 1500L, xDp = 105f, yDp = 205f))
        // Far tap on different layer is allowed immediately
        assertFalse(guard.block("B", time = 1550L, xDp = 220f, yDp = 205f))
        // After cooldown elapses, same position on a new layer is allowed
        assertFalse(guard.block("C", time = 2100L, xDp = 220f, yDp = 205f))
    }

    @Test
    fun sessionCheckpointStoreRoundTripsAndHandlesCorruption() {
        val file = File.createTempFile("cp_test_", ".json")
        try {
            val store = SessionCheckpointStore(file)
            assertNull(store.load())

            val cp = SessionCheckpoint(
                mode = SCREEN_QUIZ,
                questionIds = listOf("q1", "q2", "q3"),
                index = 1,
                revealed = false,
                score = 1,
                mistakeIds = listOf("q1"),
                targeted = true,
                remainingIds = listOf("q4"),
                savedAtMs = 123456L
            )
            store.save(cp)
            val loaded = store.load()
            assertNotNull(loaded)
            assertEquals(cp, loaded)

            // Corrupt JSON safely returns null
            file.writeText("{not valid json")
            assertNull(store.load())

            // Clear removes file
            store.clear()
            assertFalse(file.exists())
        } finally {
            file.delete()
        }
    }

    @Test
    fun duelAiAccuracyMatchesTieredRates() {
        val sample = KnowledgeQuestion(
            "t1", 1, "自然科学", "动物", "单选题", 1,
            "蝴蝶有几条腿？", "6条", listOf("4条", "6条", "8条", "10条"),
            "蝴蝶是昆虫，有6条腿。", ""
        )
        val rates = (0..3).map { level ->
            val rng = Random(42 + level)
            val correct = (0 until 2000).count {
                DuelRules.pickAiAnswer(sample, level, rng) == sample.answer
            }
            correct / 2000.0
        }
        assertTrue("Expected low tier near 0.72, got ${rates[0]}", rates[0] in 0.65..0.79)
        assertTrue("Expected mid tier near 0.84, got ${rates[1]}", rates[1] in 0.78..0.90)
        assertTrue("Expected fast tier near 0.92, got ${rates[2]}", rates[2] in 0.87..0.96)
        assertTrue("Expected extreme tier near 0.97, got ${rates[3]}", rates[3] >= 0.94)
    }

    @Test
    fun explorerBadgesComputeExpectedTiersAndRanks() {
        assertEquals(BadgeTier.EXPLORING, ExplorerBadges.tierFor(total = 20, explored = 0, mastered = 0))
        assertEquals(BadgeTier.BRONZE, ExplorerBadges.tierFor(total = 20, explored = 3, mastered = 0))
        assertEquals(BadgeTier.SILVER, ExplorerBadges.tierFor(total = 20, explored = 12, mastered = 1))
        assertEquals(BadgeTier.GOLD, ExplorerBadges.tierFor(total = 20, explored = 15, mastered = 10))
        assertTrue(ExplorerBadges.rankTitle(0, 0).contains("见习"))
        assertTrue(ExplorerBadges.rankTitle(25, 30).contains("领航员"))
        assertTrue(ExplorerBadges.rankTitle(200, 220).contains("小博士"))
    }

    @Test
    fun learningStatsStorePersistsAndClearsCleanly() {
        val file = File.createTempFile("stats_test_", ".json")
        try {
            val store = LearningStatsStore(file)
            store.recordAttempt("自然科学", true)
            store.recordAttempt("自然科学", false)
            store.recordAttempt("地理", true)
            store.recordRoundCompleted()
            assertEquals(3, store.totalAttempts())
            assertEquals(2, store.totalCorrect())
            assertEquals(66, store.overallAccuracyPercent())
            assertEquals(1, store.totalRounds)

            // Reload from disk
            val reloaded = LearningStatsStore(file)
            assertEquals(3, reloaded.totalAttempts())
            assertEquals(50, reloaded.snapshot()["自然科学"]?.accuracyPercent)
            assertEquals(100, reloaded.snapshot()["地理"]?.accuracyPercent)

            // Clear resets stats
            reloaded.clearAll()
            assertEquals(0, reloaded.totalAttempts())
            assertEquals(0, reloaded.totalRounds)
            assertTrue(reloaded.snapshot().isEmpty())
        } finally {
            file.delete()
        }
    }
}
