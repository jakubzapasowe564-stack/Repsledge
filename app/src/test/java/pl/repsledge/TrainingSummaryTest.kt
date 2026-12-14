package pl.repsledge

import org.junit.Assert.*
import org.junit.Test

class TrainingSummaryTest {
    private val book = Logbook()
    private fun single(id: String, load: String, reps: String, type: SetType = SetType.NORMAL) =
        Workout("Wieczorny", blocks = listOf(Block(id, listOf(Entry(load, reps, type = type, done = true)), note = "Osobiste")),
            started = 1770000000000L, note = "Prywatna uwaga")

    @Test fun nonStrengthSessionsNeverShowZeroKilograms() {
        assertEquals(WorkoutMetric("Dystans", "3,2 km"), book.workoutMetric(single("run","3,2","900")))
        assertEquals(WorkoutMetric("Powtórzenia", "12"), book.workoutMetric(single("pushup","","12")))
        assertEquals(WorkoutMetric("Czas serii", "35 s"), book.workoutMetric(single("plank","","35")))
        assertEquals(WorkoutMetric("Objętość", "525 kg"), book.workoutMetric(single("bench","52,5","10")))
        assertEquals("Ćwiczenia", book.workoutMetric(single("bench","20","10",SetType.WARM)).title)
    }

    @Test fun exportOmitsNotesAndRespectsHiddenExerciseNamesAndDates() {
        val w = single("bench","75","9")
        val full = book.shareText(w, true, true)
        val filtered = book.shareText(w, false, false)
        val card = book.workoutCard(w, false, false)
        assertTrue(full.contains("Wieczorny"))
        assertTrue(full.contains("Wyciskanie"))
        assertTrue(full.contains("75 kg × 9"))
        assertFalse(full.contains("Prywatna"))
        assertFalse(full.contains("Osobiste"))
        assertFalse(filtered.contains("Wieczorny"))
        assertFalse(filtered.contains("Wyciskanie"))
        assertFalse(filtered.contains(w.trainingDay().label("d MMM yyyy")))
        assertTrue(card.highlights.isEmpty())
        assertNull(card.date)
        assertEquals("Mój trening", card.title)
    }

    @Test fun featuredSetIsARealSetAndRepeatedExercisesAreGrouped() {
        val w = single("bench","75","9")
        val repeated = w.copy(blocks = w.blocks + Block("bench", listOf(
            Entry("25", "18", type = SetType.WARM, done = true), Entry("90", "4", done = true))))
        val card = book.workoutCard(repeated, true, true)
        assertEquals(3, card.sets)
        assertEquals(1, card.exercises)
        assertEquals("90 kg × 4", card.highlights.single().result)
        assertEquals(2, card.highlights.single().setCount)
    }
}
