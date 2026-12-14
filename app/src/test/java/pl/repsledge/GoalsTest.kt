package pl.repsledge

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class GoalsTest {
    private val load = ExerciseGoal("bench", 80.0, 8)
    private fun row(weight: String, reps: Int) = Entry(weight, reps.toString(), done = true)
    private fun log(id: String, time: Long, vararg sets: Entry) =
        Workout("Cel", blocks = listOf(Block(id, sets.toList())), started = time)

    @Test fun noMixingDifferentSetsAndNoWarmupsEvenWhenIncludedInVolume() {
        val w = log("bench", 100, row("82", 5), row("70", 12), row("80", 10).copy(type = SetType.WARM))
        val book = Logbook(history = listOf(w), settings = Settings(warmups = true))
        val progress = book.progressFor(load)
        assertNull(progress.achieved)
        assertEquals(5f/8f, progress.fraction!!, .0001f)
        assertEquals(row("82", 5), progress.best)
        assertFalse(load.meets(row("80", 8).copy(done = false), Kind.LOAD))
        assertTrue(load.meets(row("80", 8), Kind.LOAD))
        assertFalse(load.achievedIn(log("squat", 50, row("90", 9)), Kind.LOAD))
        val none = Logbook(history = listOf(log("bench", 99, row("50", 5))))
        assertNull(none.progressFor(load).fraction)
    }

    @Test fun dateRecomputesWhenHistoryChanges() {
        val first = log("bench", 100L, row("80", 8))
        val second = log("bench", 200L, row("82,5", 10))
        val book = Logbook(history = listOf(second, first)).setGoal(load)
        assertEquals(first, book.progressFor(load).achieved)
        val edited = book.saved(log("bench", 100L, row("75",8)).copy(id = first.id), 300, editing = true)
        assertEquals(second, edited.progressFor(load).achieved)
        val remaining = edited.copy(history = edited.history.drop(1))
        assertNull(remaining.progressFor(load).achieved)
        assertEquals(75f/80, remaining.progressFor(load).fraction!!, .0001f)
        val replacement = book.setGoal(load.copy(amount = 20))
        assertEquals(1, replacement.goals.size)
        assertEquals(replacement, decodeBackup(storageJson.encodeToString(replacement)))
    }

    @Test fun distanceWithOptionalTimeLimitAndStopwatchTargets() {
        val fast = ExerciseGoal("run", 5.0, 1500)
        val far = fast.copy(amount = 0)
        val timed = ExerciseGoal("plank", amount = 120)
        val reps = ExerciseGoal("pushup", amount = 20)
        val book = Logbook(history = listOf(
            log("run", 300, row("5", 1561), row("4", 1050)),
            log("plank", 200, row("", 120)), log("pushup", 100, row("", 19))))
        assertTrue(book.progressFor(fast).detail.contains("01:01"))
        assertNull(book.progressFor(fast).achieved)
        assertFalse(fast.meets(row("4,99", 1490), Kind.CARDIO))
        assertTrue(fast.meets(row("5", 1500), Kind.CARDIO))
        assertNotNull(book.progressFor(far).achieved)
        assertNotNull(book.progressFor(timed).achieved)
        assertNull(book.progressFor(reps).achieved)
        val withGoals = book.setGoal(fast).setGoal(reps).setGoal(timed)
        assertEquals(withGoals, decodeBackup(storageJson.encodeToString(withGoals)))
    }

    @Test fun malformedOrDuplicatedTargetsDoNotOverwriteTheJournal() {
        val book = Logbook()
        listOf(load.copy(load = Double.NaN), load.copy(load = 0.0), load.copy(load = 80.125),
            load.copy(amount = -1), load.copy(exercise = "plank"), load.copy(exercise = "invalid")).forEach { goal ->
            assertThrows(Exception::class.java) { book.setGoal(goal) }
        }
        assertThrows(IllegalArgumentException::class.java) { book.copy(goals = listOf(load, load)).validate() }
    }
}
