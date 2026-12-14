package pl.repsledge

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DemoJournalTest {
    @Test fun demoIsCompleteAtYearAndHalfYearBoundaries() {
        for (day in listOf(LocalDate.of(2028,1,1), LocalDate.of(2028,2,29),
            LocalDate.of(2028,6,30), LocalDate.of(2028,7,1), LocalDate.of(2028,12,31))) {
            val demo = demoJournal(day).validate()
            assertTrue(demo.history.all { it.trainingDay() < day })
            assertEquals(12, demo.schedule.size)
            assertEquals("push", demo.pendingAppointments(day, day).single().planId)
            assertEquals(3, demo.goals.size)
            assertTrue(demo.goals.any { demo.progressFor(it).achieved == null })
            assertTrue(demo.goals.any { demo.progressFor(it).achieved != null })
            for (period in PeriodLength.entries) {
                val last = period.beginning(day).minusMonths(period.months)
                val story = Story(demo, last, period, day, demo = true)
                assertTrue(story.complete)
                assertTrue(story.sessions.size > 40)
            }
        }
    }

    @Test fun appCanReadAOnePointOneBackupWithoutNewProperties() {
        val oldJson = """{"version":1,"plans":[],"history":[{"name":"Klatka","id":"w1","started":1750120000000,
            "seconds":3400,"blocks":[{"exercise":"pec","sets":[{"weight":"35","reps":"9","done":true}]}]}],
            "active":null,"measurements":[],"custom":[],"settings":{"goal":4,"sound":false}}"""
        val book = decodeBackup(oldJson)
        assertTrue(book.favorites.isEmpty() && book.goals.isEmpty() && book.schedule.isEmpty())
        assertEquals(315.0, book.volume(book.history.single()), .001)
        assertEquals(4, book.settings.goal)
        assertFalse(book.settings.sound)
        val newer = book.toggleFavorite("pec").setGoal(ExerciseGoal("pec", 37.5, 10))
        assertEquals(newer, decodeBackup(storageJson.encodeToString(newer)))
    }
}
