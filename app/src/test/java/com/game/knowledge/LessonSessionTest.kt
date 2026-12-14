package com.game.knowledge

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class LessonSessionTest {
    private val card = KnowledgeQuestion("PX2-write3", 2, "语文文学", "识字", "单选题", 2,
        "下面哪个字也常常表示一种树？", "柏", listOf("柏", "皮", "板", "泊"), "柏树四季常青。", "")

    @Test fun cluesAndNarrationShareOrderWithoutConsultingTheAnswer() {
        val prompt = StudyPrompt(card)
        assertEquals(card.options.toSet(), prompt.clues.toSet())
        assertEquals(prompt.clues, StudyPrompt(card.copy(answer="皮")).clues)
        assertTrue(prompt.speech.startsWith(card.question))
        assertTrue(prompt.speech.endsWith(prompt.clues.joinToString("。")))
        assertFalse(prompt.speech.contains(card.explanation))
    }

    @Test fun calculationCardsStillAllowIndependentReasoning() {
        val exercise = card.copy(family="step", question="2、4、6、□，再往后是多少？")
        assertEquals(exercise.question, StudyPrompt(exercise).speech)
        assertTrue(StudyPrompt(exercise).clues.isEmpty())
    }

    @Test fun repeatedPauseAndResumeExcludeBackgroundTime() {
        var now = 200L
        val clock = DuelClock { now }
        assertFalse(clock.active)
        clock.setRunning(true)
        now += 300
        clock.setRunning(false)
        now += 60_000
        clock.setRunning(false)
        assertEquals(300L, clock.now())
        clock.setRunning(true)
        now += 175
        clock.setRunning(true)
        assertEquals(475L, clock.now())
    }

    @Test fun scheduledTurnCannotCompleteWhilePaused() = runBlocking {
        val clock = DuelClock { 123L }
        val turn = launch(start=CoroutineStart.UNDISPATCHED) { clock.waitFor(0) }
        yield()
        assertFalse(turn.isCompleted)
        clock.setRunning(true)
        turn.join()
        assertTrue(turn.isCompleted)
    }
}
