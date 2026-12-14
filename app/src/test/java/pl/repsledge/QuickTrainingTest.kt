package pl.repsledge

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class QuickTrainingTest {
    private val warm = Entry("20", "12", type = SetType.WARM, done = true)
    private val work = Entry("80", "8", "8,5", done = true)
    private val drop = Entry("50", "14", type = SetType.DROP, done = true)
    private val last = Block("bench", listOf(warm, work, drop, work.copy(weight = "70")))

    @Test fun pointsIncludeBothEndsAndClampOutsideDrags() {
        assertEquals(0, nearestPoint(-20f, 100, 4))
        assertEquals(0, nearestPoint(0f, 100, 4))
        assertEquals(2, nearestPoint(49f, 100, 5))
        assertEquals(4, nearestPoint(109f, 100, 5))
        assertEquals(0, nearestPoint(99f, 100, 1))
    }

    @Test fun changingWarmupsAndDropSetsDoesNotShiftWorkingSets() {
        val target = Block("bench", listOf(Entry(reps = "5"), Entry(), Entry(), Entry(type = SetType.DROP)))
        assertEquals(listOf(work, work.copy(weight = "70"), null, drop), target.alignedWith(last))
        val filled = target.withPrevious(last, fillBlanksOnly = true)
        assertEquals("5", filled.sets.first().reps)
        assertEquals("80", filled.sets.first().weight)
        assertTrue(filled.sets.all { !it.done && it.rpe.isEmpty() })
        assertEquals(Entry(), filled.sets[2])
        val completed = work.copy(weight = "77", reps = "6")
        val edited = target.copy(sets = listOf(completed, Entry(reps = "5", rpe = "9")))
        assertEquals(listOf(completed, Entry("70", "8", "9")), edited.withPrevious(last, false).sets)
    }

    @Test fun doubleExerciseReadsCorrectOccurrenceAndDoesNotCopyRpeFromLastTime() {
        val session = Workout("A", started = 1000, blocks = listOf(last, Block("bench", listOf(work.copy(weight = "45")))))
        val book = Logbook(history = listOf(session))
        val plan = Workout("B", blocks = listOf(Block("bench"), Block("bench")))
        val next = book.start(plan, 2000).active!!
        assertEquals(listOf("80", "45"), next.blocks.map { it.sets.first().weight })
        val repeat = book.start(session, 2000, true).active!!
        assertTrue(repeat.blocks.flatMap { it.sets }.all { !it.done && it.rpe.isEmpty() })
        assertNull(book.previous("bench", 900))
        assertNull(book.previous("bench", 2000, 2))
    }

    @Test fun substitutionKeepsLoggedWorkAndUsesOnlyTheNewMovementsOwnWeight() {
        val sets = listOf(work, Entry("92", "6"), Entry("90", "8"))
        val active = Workout("A", blocks = listOf(Block("bench", sets, linkNext = true, rest = 120), Block("dip")), started = 2000)
        val session = Workout("B", blocks = listOf(Block("dbbench", listOf(work.copy(weight = "25")))), started = 1000)
        val book = Logbook(history = listOf(session))
        val result = book.substitute(active, 0, "dbbench", Mode.LIVE)
        assertEquals(listOf("bench", "dbbench", "dip"), result.blocks.map { it.exercise })
        assertEquals(listOf(work), result.blocks.first().sets)
        assertEquals(listOf(Entry("25","6"), Entry("", "8")), result.blocks[1].sets)
        assertEquals(120, result.blocks[1].rest)
        assertEquals(1, result.nextInSuperset(2))
        assertEquals(2, result.nextInSuperset(1))
        assertEquals(1, result.checked)
        assertEquals(640.0, book.volume(result), 0.001)
        assertEquals(result, book.copy(active = result).validate().active)
        val timed = book.substitute(active, 0, "plank", Mode.LIVE)
        assertEquals(listOf(Entry(), Entry()), timed.blocks[1].sets)
        val reps = book.substitute(active, 0, "pushup", Mode.LIVE)
        assertEquals(listOf("6", "8"), reps.blocks[1].sets.map { it.reps })
        val noHistory = book.substitute(active, 0, "incline", Mode.LIVE)
        assertTrue(noHistory.blocks[1].sets.all { it.weight.isEmpty() })
    }

    @Test fun unequalSupersetsRestAfterLastAvailableMovement() {
        val pending = work.copy(done = false)
        val w = Workout("A", blocks = listOf(Block("bench", listOf(pending), linkNext = true),
            Block("squat", listOf(work))))
        assertEquals(91000L, w.toggleSet(0,0,Kind.LOAD,90,1000L,true).restUntil)
        assertNull(w.nextInSuperset(0))
    }

    @Test fun favoritesPrioritizeCustomAndBuiltInExercisesWithoutDuplicatingThem() {
        val custom = Exercise("abc", "Ćwiczenie", Muscle.CHEST, Gear.OTHER, Kind.LOAD)
        val book = Logbook(custom = listOf(custom)).toggleFavorite("abc").toggleFavorite("bench")
        assertEquals(setOf("bench","abc"), book.exerciseList().take(2).map { it.id }.toSet())
        assertEquals("abc", book.exerciseList(book.exercise("bench")).first().id)
        assertTrue(book.exerciseList(book.exercise("bench")).none { it.id == "bench" })
        assertEquals(193, book.exerciseList().size)
        assertEquals(setOf("abc"), book.toggleFavorite("bench").favorites)
        assertEquals(book, decodeBackup(storageJson.encodeToString(book)))
        assertThrows(Exception::class.java) { book.copy(favorites = setOf("missing")).validate() }
    }
}
