package pl.repsledge

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ModelTest {
    private val now = 1770000000000L
    private val done = Entry("72,5", "8", "8,5", done = true)
    private fun session(time: Long, vararg sets: Entry) =
        Workout("Push", started = time, blocks = listOf(Block("bench", sets.toList())))

    @Test fun calendarAndResults() {
        val june = LocalDate.of(2026,6,30)
        assertEquals(june.withDayOfYear(1), PeriodLength.HALF.beginning(june))
        assertEquals(june.plusDays(1), PeriodLength.HALF.beginning(june.plusDays(1)))
        assertEquals(LocalDate.of(2027,1,1), PeriodLength.YEAR.beginning(june.plusYears(1)))
        assertEquals("+2 powt. przy 72,5 kg", compareResults(Kind.LOAD, listOf(done), listOf(done.copy(reps="10")))?.change)
        assertNull(compareResults(Kind.LOAD, listOf(done), listOf(Entry("75","7"))))
    }

    @Test fun firstYearIncludesImprovementsSinceDebut() {
        val workouts = listOf(session(now + 86400000L, done.copy(weight="80")), session(now,done))
        val book = Logbook(history=workouts)
        assertEquals(80.0, book.periodRecords(workouts,now.day()).single().best.value,0.001)
        assertTrue(book.periodRecords(workouts.takeLast(1),now.day()).isEmpty())
    }

    @Test fun batchAndSuperset() {
        val warm = done.copy(type=SetType.WARM, done=false)
        val block = Block("bench", listOf(warm, done, Entry()), linkNext=true).adjustSeries(3,"80","5")
        assertEquals(listOf(warm,done) + List(3) { Entry("80","5") }, block.sets)
        val session = session(now,done).copy(blocks=listOf(block,block.copy(linkNext=false)))
        assertEquals(1,session.nextInSuperset(0))
        assertEquals(0,session.nextInSuperset(1))
    }

    @Test fun catalogueAndPlansResolve() {
        assertEquals(builtIns.keys,photoPacks.keys + diagrams.keys)
        assertEquals(192, builtIns.size)
        assertTrue(builtIns.values.all { it.tip.isNotEmpty() })
        assertEquals("sciaganie drazka", "Ściąganie drążka".searchKey())
        val book = Logbook().validate()
        assertEquals(6, book.plans.size)
        for (plan in book.plans) {
            val active = book.start(plan, now).active!!
            assertNotEquals(active.id, plan.id)
            assertEquals(plan.id, active.planId)
            assertEquals(plan.total, active.total)
            assertEquals(0, active.checked)
        }
    }

    @Test fun cannotOverwriteLiveWorkout() {
        val book = Logbook().start(null, now)
        assertThrows(IllegalStateException::class.java) { book.start(null, now) }
    }

    @Test fun timePausesAndSurvivesPersistence() {
        val active = Logbook().start(null, now).active!!.togglePause(now + 74000)
        assertEquals(74, active.elapsed(now + 80000))
        val book = Logbook(active = active.togglePause(now + 84000).copy(restUntil = now + 90000))
        val decoded = decodeBackup(storageJson.encodeToString(book))
        assertEquals(book, decoded)
        assertEquals(79, decoded.active!!.elapsed(now + 89000))
        assertEquals(90, decoded.active!!.finished(now + 100000).seconds)
        assertEquals(0L, decoded.active!!.finished(now + 100000).restUntil)
    }

    @Test fun validatesTypeSpecificFields() {
        assertTrue(done.valid(Kind.LOAD))
        assertFalse(done.copy(weight = "0").valid(Kind.LOAD))
        assertFalse(done.copy(reps = "0").valid(Kind.LOAD))
        assertFalse(done.copy(rpe = "11").valid(Kind.LOAD))
        assertFalse(done.copy(weight = "Infinity").valid(Kind.LOAD))
        assertFalse(Entry(reps = "45").valid(Kind.CARDIO))
        assertTrue(Entry(reps = "45").valid(Kind.TIME))
        assertTrue(Entry(reps = "7").valid(Kind.REPS))
        assertEquals(12.0, listOf(Entry("1,5", "450")).bests(Kind.CARDIO).last().value, 0.0001)
    }

    @Test fun onlyCompletedSetsCountAndRestIsCleared() {
        val w = session(now, done, done.copy(done = false), done.copy(type = SetType.WARM))
            .copy(runningSince = now, restUntil = now + 20000, blocks = listOf(
                Block("bench", listOf(done, done.copy(done = false), done.copy(type = SetType.WARM)), linkNext = true),
                Block("squat", listOf(Entry()))
            ))
        val book = Logbook(active = w).saved(w, now + 15000)
        val saved = book.history.single()
        assertNull(book.active)
        assertFalse(saved.blocks.single().linkNext)
        assertEquals(2, saved.total)
        assertEquals(15, saved.seconds)
        assertEquals(580.0, book.volume(saved), .01)
        assertEquals(1160.0, book.copy(settings = Settings(warmups = true)).volume(saved), .01)
        assertThrows(IllegalArgumentException::class.java) { book.saved(session(now, Entry()), now) }
    }

    @Test fun recordsOnlyCompareEarlierSessionsAndSkipWarmups() {
        val w = session(now, done)
        val old = session(now-1, done.copy(weight = "70"), done.copy(weight = "90", type = SetType.WARM))
        val book = Logbook(history = listOf(session(now+1, done.copy(weight = "100")), w, old))
        assertEquals(3, book.records(w).size)
        assertTrue(book.records(old).isEmpty())
        assertEquals(72.5, done.copy(reps = "1").maxEstimate(), .01)
        assertEquals(91.833, done.maxEstimate(), .01)
    }

    @Test fun planWeightsAndPreviousResults() {
        val book = Logbook(history = listOf(session(now-1000, done)))
        val plan = book.plans.first()
        val active = book.start(plan, now).active!!
        val first = active.blocks.first()
        assertEquals("72,5", first.sets.first().weight)
        val edited = active.update(0, first.copy(sets = listOf(done.copy(weight = "75"))))
        val result = book.saved(edited, now, updatePlan = true)
        assertEquals("75", result.plans.first().blocks.first().sets.single().weight)
        assertEquals(0, result.plans.first().checked)
        assertEquals(1, result.history.first().checked)
        assertEquals(2, result.history.size)
        val repeat = result.start(result.history.first(), now+1, repeat = true)
        assertEquals(0, repeat.active!!.checked)
        assertNull(repeat.active!!.planId)
        val edit = repeat.saved(session(now-1000, done).copy(id = result.history.last().id), now, editing = true)
        assertEquals(repeat.active, edit.active)
        assertEquals(2, edit.history.size)
    }

    @Test fun backupRejectsUnknownSchemaAndInvalidReferences() {
        assertThrows(IllegalArgumentException::class.java) { decodeBackup("{}") }
        val invalid = Logbook(version = 3)
        assertThrows(IllegalArgumentException::class.java) { decodeBackup(storageJson.encodeToString(invalid)) }
        val unknown = Logbook(active = Workout("Plan", blocks = listOf(Block("unknown"))))
        assertThrows(Exception::class.java) { decodeBackup(storageJson.encodeToString(unknown)) }
    }

    @Test fun streakAllowsCurrentWeekInProgress() {
        val monday = LocalDate.of(2026,12,7)
        fun workout(days: Long) = session(monday.minusDays(days).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), done)
        val sessions = listOf(workout(1), workout(3), workout(8), workout(22))
        assertEquals(2, sessions.streak(monday))
        assertEquals(3, (sessions + workout(0)).streak(monday))
        assertEquals(0, sessions.streak(monday.plusWeeks(1)))
    }

    @Test fun supersetWaitsUntilLastExerciseAndPrefillRespectsTargets() {
        val blank = Entry(reps = "10")
        val b = Block("bench", listOf(done.copy(done = false), blank), linkNext = true)
        val w = Workout("Para", blocks = listOf(b, Block("dip", listOf(blank)), Block("squat")))
        val first = w.toggleSet(0, 0, Kind.LOAD, 90, now, true)
        assertEquals(0L, first.restUntil)
        assertEquals("72,5", first.blocks[0].sets[1].weight)
        assertEquals("10", first.blocks[0].sets[1].reps)
        val second = first.toggleSet(1, 0, Kind.REPS, 90, now, true)
        assertEquals(now + 90000, second.restUntil)
        assertFalse(second.moved(1, 2).blocks[0].linkNext)
        assertTrue(second.moved(2, 0).blocks[1].linkNext)
    }

    @Test fun calculatorSplitsBothSidesAndReportsRemainder() {
        val result = splitPlates(103.0, 20.0)
        assertEquals(mapOf(25.0 to 1, 15.0 to 1, 1.25 to 1), result.counts)
        assertEquals(.5, result.remaining, .001)
        assertEquals(0.0, splitPlates(20.0, 20.0).remaining, .001)
    }
}
