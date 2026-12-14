package com.game.knowledge

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CantoneseStoriesTest {
    @Test fun eachStoryHasTwoRolesAndAPracticalTask() {
        assertEquals(6,cantoneseStories.distinctBy {it.id}.size)
        for(story in cantoneseStories) {
            assertTrue(story.id,story.opening.isNotBlank() && story.mission.isNotBlank())
            assertEquals(story.id,5,story.turns.size)
            assertEquals(story.id,2,story.turns.distinctBy {it.speaker}.size)
            for(line in story.turns) {
                assertTrue(story.id,line.speaker.isNotBlank() && line.meaning.isNotBlank())
                assertTrue(story.id,line.text.length in 1..120)
                assertEquals(story.id,line.text.length,line.traditional.length)
                assertTrue(story.id,listOf(line.text,line.traditional,line.meaning)
                    .none {it.contains('�') || it.contains("http")})
            }
        }
    }

    @Test fun eachStoryLinksTwoWordsAndAPhraseFromTheOfflineBank() {
        val dir=generateSequence(File(System.getProperty("user.dir"))) {it.parentFile}
            .map {File(it,"question_bank/source")}.first {it.isDirectory}
        val kinds=listOf("beginner","expanded","daily").flatMap {name->
            File(dir,"cantonese_$name.psv").readLines().drop(1)
        }.associate {line->
            val fields=line.split('|')
            fields[0] to fields[1]
        }
        for(story in cantoneseStories) {
            assertEquals(story.id,3,story.focus.distinct().size)
            assertEquals(story.id,listOf("word","word","phrase"),story.focus.map {kinds.getValue(it)})
        }
    }
}
