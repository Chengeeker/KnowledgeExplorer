package com.game.knowledge

import org.junit.Assert.*
import org.junit.Test

class StudyScopeTest {
    private val item = KnowledgeQuestion("1",1,"自然科学","四季", "单选题",1,
        "题目","春",listOf("春","夏","秋","冬"),"解析","")
    private val extra = item.copy(id="2", topic="季风", extension=true)
    private val bank = listOf(item,extra,item.copy(id="3",grade=2,domain="生活常识",topic="购物"))

    @Test fun oldFiltersRecoverWithinGrade() {
        val old = QuestionFilter(1,"自然科学","四季","判断题")
        val restored = QuestionFilterChoices.restore(bank,old)
        assertEquals(old.copy(kind="全部"),restored)
        assertEquals(listOf(item),KnowledgeBank.matching(bank,restored))
        assertEquals(QuestionFilter(1),QuestionFilterChoices.restore(bank,old.copy(domain="生活常识")))
        assertEquals(QuestionFilter(1),QuestionFilterChoices.restore(bank,QuestionFilter(7)))
    }

    @Test fun extraContentRequiresExplicitOptInEvenAcrossGrades() {
        assertEquals(2,KnowledgeBank.matching(bank,QuestionFilter(-1)).size)
        assertEquals(listOf("四季"),QuestionFilterChoices.topics(bank,QuestionFilter(1)))
        val challenge = QuestionFilter(1,"自然科学","季风",includeExtension=true)
        assertEquals(listOf(extra), KnowledgeBank.round(bank,challenge,10))
        val core = QuestionFilterChoices.restore(bank,challenge.copy(includeExtension=false))
        assertEquals("全部",core.topic)
        assertEquals("自然科学",core.domain)
        assertEquals(listOf(item),KnowledgeBank.round(bank,core,10))
        assertEquals("1年级 · 自然科学 · 每轮1题",QuestionFilterChoices.summary(core,10,1))
    }

    @Test fun reviewCountsDifferentDaysAndReopensAfterAMistake() {
        val missed = Recall(0,60)
        assertTrue(missed.due(60))
        val first = missed.next(true,60)
        assertFalse(first.due(60))
        assertTrue(first.due(61))
        assertEquals(first,first.next(true,60))
        val mastered = first.next(true,61)
        assertEquals(2,mastered.streak)
        assertFalse(mastered.due(62))
        assertTrue(mastered.next(false,63).due(63))
    }

    @Test fun variantsRotateEvenWhenOneSkillHasManyMoreCards() {
        val examples=(1..20).map { item.copy(id="a$it",family="shop") }
        val group=examples+item+item.copy(id="b",family="clock")
        repeat(16) { seed ->
            val deck=KnowledgeBank.round(group,QuestionFilter(),3,kotlin.random.Random(seed))
            assertEquals(setOf("shop","clock",""),deck.map { it.family }.toSet())
        }
        val older=KnowledgeBank.round(examples,QuestionFilter(),4,
            avoidIds=examples.map { it.id }.toSet())
        assertEquals(listOf("a20","a19","a18","a17"),older.map { it.id })
    }
}
