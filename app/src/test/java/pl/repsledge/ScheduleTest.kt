package pl.repsledge

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class ScheduleTest {
    private val first = LocalDate.of(2026, 12, 28)
    private val plan = "push"
    private val dates = datesForPlan(first, 4, setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
    private fun session(day: LocalDate, id: String? = plan) = Workout("Push", planId = id,
        blocks = listOf(Block("bench", listOf(Entry("65", "8", done = true)))),
        started = day.atTime(23, 55).atZone(ZoneId.of("America/New_York")).toInstant().toEpochMilli(),
        startZone = "America/New_York")

    @Test fun noDriftOrDuplicatesAcrossYearAndDst() {
        assertEquals(8, dates.size)
        assertEquals(LocalDate.of(2027, 1, 21), dates.last())
        assertEquals(listOf(first), datesForPlan(first, 0, emptySet()))
        val spring = LocalDate.of(2027, 3, 26)
        assertEquals(listOf(spring.plusDays(2), spring.plusDays(9)), datesForPlan(spring, 2, setOf(DayOfWeek.SUNDAY)))
        val once = Logbook().schedulePlan(plan, dates + dates)
        assertEquals(8, once.schedule.size)
        assertEquals(once, once.schedulePlan(plan, dates))
        val twice = once.schedulePlan("pull", dates)
        assertEquals(16, twice.schedule.size)
        assertEquals(2, twice.pendingAppointments(first, first).size)
        assertEquals(2, twice.schedule.distinctBy { it.series }.size)
        assertEquals(twice, decodeBackup(storageJson.encodeToString(twice)))
        assertNull(twice.active)
        assertTrue(twice.history.isEmpty())
    }

    @Test fun saveMoveEditAndDeleteTrackTheActualTrainingDay() {
        val scheduled = Logbook().schedulePlan(plan, dates)
        val w = session(first)
        val saved = scheduled.saved(w, w.started + 3_600_000L)
        assertTrue(saved.pendingAppointments(first, first).isEmpty())
        assertEquals(dates.drop(1), saved.pendingAppointments(first).map { it.day })
        val edited = saved.saved(w.copy(started = session(dates[1]).started), w.started, editing = true)
        assertEquals(first, edited.pendingAppointments(first).first().day)
        assertTrue(edited.pendingAppointments(dates[1], dates[1]).isEmpty())
        assertEquals(8, edited.copy(history = emptyList()).pendingAppointments(first).size)
        assertEquals(8, scheduled.saved(session(first, null), w.started).pendingAppointments(first).size)
        assertEquals(8, scheduled.saved(session(first, "pull"), w.started).pendingAppointments(first).size)
        assertEquals(emptyList<LocalDate>(), saved.copy(schedule = emptyList()).remainingDates(plan, listOf(first)))
    }

    @Test fun cancellationOnlyAffectsTheSelectedCycleAndNeverRemovesHistory() {
        val second = first.plusDays(2)
        val w = session(dates[2])
        val book = Logbook().schedulePlan(plan, dates).schedulePlan(plan, listOf(second)).saved(w, w.started)
        val original = book.schedule.first()
        assertThrows(IllegalArgumentException::class.java) { book.moveAppointment(original, second) }
        val moved = book.moveAppointment(original, first.plusDays(1))
        assertEquals(original.series, moved.schedule.first().series)
        val removed = moved.cancelAppointment(moved.schedule.first())
        assertEquals(8, removed.schedule.size)
        val cancelled = removed.cancelAppointment(removed.schedule[1], true)
        assertEquals(listOf(second, dates[2]), cancelled.schedule.map { it.day })
        assertEquals(listOf(second), cancelled.pendingAppointments(first).map { it.day })
        assertEquals(cancelled, cancelled.cancelAppointment(cancelled.schedule.last()))
        val noPlan = cancelled.removePlan(plan).validate()
        assertTrue(noPlan.schedule.isEmpty())
        assertEquals(listOf(w), noPlan.history)
    }

    @Test fun oldBackupsLoadAndInvalidReferencesCannotReplaceTheJournal() {
        val old = storageJson.encodeToString(Logbook()).replace(",\"schedule\":[]", "")
        assertTrue(decodeBackup(old).schedule.isEmpty())
        val valid = Logbook().schedulePlan(plan, dates)
        val slot = valid.schedule.first()
        listOf(slot.copy(planId = "missing"), slot.copy(epochDay = Long.MAX_VALUE), slot.copy(series = ""), slot)
            .forEach { bad ->
                assertThrows(IllegalArgumentException::class.java) {
                    decodeBackup(storageJson.encodeToString(valid.copy(schedule = valid.schedule + bad)))
                }
            }
    }
}
