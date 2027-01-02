package com.game.knowledge

import android.media.AudioTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioAndPinyinEnhancementsTest {
    @Test
    fun staticPcmAllowsNoStaticDataBeforeFirstWrite() {
        var state = AudioTrack.STATE_NO_STATIC_DATA
        var writes = 0
        prefillStaticPcm(4800, { state }) {
            writes++
            state = AudioTrack.STATE_INITIALIZED
            4800
        }
        assertEquals(1, writes)
        assertEquals(AudioTrack.STATE_INITIALIZED, state)
    }

    @Test
    fun staticPcmRejectsShortWriteAndUninitializedTrack() {
        assertThrows(IllegalStateException::class.java) {
            prefillStaticPcm(4800, { AudioTrack.STATE_NO_STATIC_DATA }) { 2400 }
        }
        assertThrows(IllegalStateException::class.java) {
            prefillStaticPcm(4800, { AudioTrack.STATE_UNINITIALIZED }) { 4800 }
        }
        assertThrows(IllegalStateException::class.java) {
            prefillStaticPcm(4800, { AudioTrack.STATE_NO_STATIC_DATA }) { 4800 }
        }
    }

    @Test
    fun musicContinuitySkipsPauseDuringConfigChangesAndRestoresResetPosition() {
        assertFalse(MusicContinuityPolicy.shouldPauseForLifecycle(isChangingConfigurations = true))
        assertTrue(MusicContinuityPolicy.shouldPauseForLifecycle(isChangingConfigurations = false))
        assertTrue(MusicContinuityPolicy.shouldRestorePosition(currentPositionMs = 0, savedPositionMs = 5_400))
        assertFalse(MusicContinuityPolicy.shouldRestorePosition(currentPositionMs = 0, savedPositionMs = 200))
        assertFalse(MusicContinuityPolicy.shouldRestorePosition(currentPositionMs = 5_400, savedPositionMs = 5_400))
    }

    @Test
    fun pinyinGlyphLayoutScalesLongReadingsWithoutWideningHan() {
        assertEquals(7f, PinyinGlyphLayout.annotationSizePx(12f, 7f, 10f), 0.001f)
        assertEquals(10f, PinyinGlyphLayout.annotationSizePx(30f, 7f, 10f), 0.001f)
        assertEquals(1f, PinyinGlyphLayout.scaleFor(readingWidthPx = 10f, hanAdvancePx = 20f), 0.001f)
        assertTrue(PinyinGlyphLayout.scaleFor(readingWidthPx = 30f, hanAdvancePx = 20f) < 0.65f)
    }

    @Test
    fun pinyinLayoutPolicyCapsFontScaleOnSmallScreens() {
        assertEquals(1.15f, PinyinLayoutPolicy.adaptiveMenuScale(320, 2.0f), 0.001f)
        assertEquals(1.25f, PinyinLayoutPolicy.adaptiveMenuScale(400, 2.0f), 0.001f)
        assertEquals(2.0f, PinyinLayoutPolicy.adaptiveMenuScale(600, 2.0f), 0.001f)
        assertTrue(PinyinLayoutPolicy.useStackedPageHeading(true, 390f))
        assertFalse(PinyinLayoutPolicy.useStackedPageHeading(false, 390f))
        assertTrue(PinyinLayoutPolicy.isCompactWindow(360f, 640f))
        assertFalse(PinyinLayoutPolicy.isCompactWindow(900f, 600f))
    }

    @Test
    fun expandedPolyphonicAndContextualRulesApplyCorrectly() {
        val ordinal = mutableListOf("di", "yi", "ti")
        PinyinPolicy.correctReadings("第一题", ordinal)
        assertEquals(listOf("di", "yī", "tí"), ordinal)

        val counting = mutableListOf("zhi", "hu", "die")
        PinyinPolicy.correctReadings("只蝴蝶", counting, afterNumber = true)
        assertEquals("zhī", counting[0])

        val row = mutableListOf("xing")
        PinyinPolicy.correctReadings("行", row, afterNumber = true)
        assertEquals("háng", row[0])

        assertEquals(listOf("shōu", "cáng"), PinyinPolicy.phraseOverrides["收藏"])
        assertEquals(listOf("dì", "biāo"), PinyinPolicy.phraseOverrides["地标"])
        assertEquals(listOf("dá", "duì"), PinyinPolicy.phraseOverrides["答对"])
    }
}
