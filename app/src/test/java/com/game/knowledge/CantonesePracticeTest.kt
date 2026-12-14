package com.game.knowledge

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CantonesePracticeTest {
    private val bank=CantoneseSiteGameBank

    @Test fun everyExerciseHasAnExplanationAndAUniqueAnswer() {
        val choices=bank.replies+bank.listening+bank.task+bank.times
        assertEquals(60,bank.replies.size)
        assertEquals(18,bank.listening.size)
        assertEquals(24,bank.task.size)
        assertEquals(18,bank.sentences.size)
        val ids=choices.map {it.id}+bank.sentences.map {it.id}+bank.prices.map {it.id}
        assertEquals(384,ids.size)
        assertEquals(ids.size,ids.toSet().size)
        for(q in choices) {
            assertTrue(q.id,q.prompt.isNotBlank() && q.explanation.isNotBlank())
            assertEquals(q.id,1,q.options.count {it.id==q.answerId})
            assertEquals(q.id,q.options.size,q.options.distinctBy {it.text}.size)
        }
        for(q in bank.sentences) {
            assertTrue(q.id,q.explanation.isNotBlank())
            assertTrue(q.id,q.pieces.size>=3 && q.pieces.none {it.isBlank()})
        }
        bank.task.chunked(3).forEach { turns->
            assertEquals(1,turns.map {it.goal}.distinct().size)
            assertTrue(!turns.first().goal.isNullOrEmpty())
        }
        assertEquals(8,bank.task.map {it.goal}.toSet().size)
    }

    @Test fun pricesUseExactCentsAndCoverAllTenJiaoValues() {
        assertEquals(120,bank.prices.distinctBy {it.amountMinorUnits}.size)
        assertEquals(120,bank.prices.distinctBy {it.prompt}.size)
        bank.prices.forEach {
            assertEquals(it.id,it.amountMinorUnits,amountToMinorUnits(formatAmount(it.amountMinorUnits)))
            assertTrue(it.id,it.explanation.isNotBlank())
            assertTrue(it.id,it.prompt.contains("毫") == (it.amountMinorUnits%100!=0L))
        }
        assertEquals("杯饮品十五蚊五毫。",bank.prices.single {it.amountMinorUnits==1550L}.prompt)
        assertEquals(1550L,amountToMinorUnits("15,5"))
        assertNull(amountToMinorUnits("15.555"))
        assertNull(amountToMinorUnits("-5"))
    }

    @Test fun timesStayOnTheClockWithOneCorrectReading() {
        assertEquals(144,bank.times.distinctBy {it.prompt}.size)
        assertEquals(144,bank.times.distinctBy {it.answerId}.size)
        for(q in bank.times) {
            q.options.forEach {option->
                val (h,m)=option.text.split(":").map {it.toInt()}
                assertTrue(h in 0..23 && m in 0..59)
                assertEquals(option.id.toInt(),h*60+m)
            }
            assertTrue(q.explanation.contains(q.options.single {it.id==q.answerId}.text))
        }
        assertTrue(bank.times.single {it.answerId=="875"}.prompt.contains("下昼两点三十五分"))
        assertTrue(bank.times.single {it.answerId=="750"}.prompt.contains("中午十二点半"))
    }

    @Test fun shuffledDeckResumesByCursorAndCoversEachCardBeforeRepeating() {
        val ids=bank.prices.map {it.id}
        val cycle=(0 until ids.size/3).flatMap {cantoneseRound(ids,it,42)}
        assertEquals(ids.sorted(),cycle.sorted())
        assertEquals(cycle.slice(15..17),cantoneseRound(ids,5,42))
        assertNotEquals(cycle.take(3),cantoneseRound(ids,ids.size/3,42))
        for(region in cantoneseReplyRegions) {
            val items=bank.replies.filter {it.region==region}
            val firstCycle=(0..4).flatMap {cantoneseRound(items,it,42,ordered=true)}
            assertEquals(15,firstCycle.distinctBy {it.id}.size)
            assertEquals(items,firstCycle)
            val positions=firstCycle.mapIndexed {i,q->
                val shown=q.displayOptions(42,i/3)
                assertEquals(q.options.toSet(),shown.toSet())
                shown.indexOfFirst {it.id==q.answerId}
            }
            assertNotEquals(List(15){it%3},positions)
        }
    }

    @Test fun preferUniquePicturesAndRetainDedicatedSiuMaiDrawing() {
        val words=listOf("food_siumai" to "🍽️","fun" to "🍽️","turnip" to "🍰",
            "cake" to "🍰","bun" to "🍞","bun2" to "🍞").map {(id,emoji)->
            CantoneseWord(id,"word","点心茶楼",id,id,"zi6",id,emoji,"提示")
        }
        repeat(20) {seed->
            for(word in words) {
                val options=CantoneseRules.options(words,word,Random(seed))
                assertEquals(4,options.distinctBy {it.pictureKey}.size)
                assertTrue(word in options)
            }
        }
    }
}
