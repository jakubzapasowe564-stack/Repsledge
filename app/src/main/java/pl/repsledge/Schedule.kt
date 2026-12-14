package pl.repsledge

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate

/** Plans follow the local calendar, even when the phone moves to a different time zone. */
@Serializable
data class Appointment(val planId: String, val epochDay: Long, val series: String) {
    val day: LocalDate get() = LocalDate.ofEpochDay(epochDay)
    val key get() = planId to epochDay
}

fun datesForPlan(start: LocalDate, weeks: Int, weekdays: Set<DayOfWeek>): List<LocalDate> {
    require(weeks in 0..12)
    if (weeks == 0) return listOf(start)
    return (0 until 7 * weeks).map { start.plusDays(it.toLong()) }.filter { it.dayOfWeek in weekdays }
}

fun Logbook.remainingDates(planId: String, dates: List<LocalDate>): List<LocalDate> {
    val taken = schedule.asSequence().filter { it.planId == planId }.map { it.day }.toMutableSet()
    history.filter { it.planId == planId }.mapTo(taken) { it.trainingDay() }
    return dates.distinct().filterNot { it in taken }
}

fun Logbook.schedulePlan(planId: String, dates: List<LocalDate>): Logbook {
    require(plans.any { it.id == planId })
    val series = uid()
    val added = remainingDates(planId, dates).map { Appointment(planId, it.toEpochDay(), series) }
    return copy(schedule = (schedule + added).sortedBy { it.epochDay })
}

fun Logbook.moveAppointment(item: Appointment, to: LocalDate): Logbook {
    require(item in schedule && !item.completedBy(history) && remainingDates(item.planId, listOf(to)).isNotEmpty())
    return copy(schedule = schedule.map { if (it == item) item.copy(epochDay = to.toEpochDay()) else it }
        .sortedBy { it.epochDay })
}

fun Appointment.completedBy(sessions: List<Workout>) =
    sessions.any { it.planId == planId && it.trainingDay() == day }

fun Logbook.pendingAppointments(from: LocalDate, through: LocalDate? = null): List<Appointment> {
    if (schedule.isEmpty()) return emptyList()
    val completed = history.mapNotNull { session ->
        session.planId?.let { it to session.trainingDay().toEpochDay() }
    }.toHashSet()
    return schedule.filter { it.day >= from && (through == null || it.day <= through) && it.key !in completed }
}

fun Logbook.seriesFrom(item: Appointment) = pendingAppointments(item.day).filter {
    it.series == item.series && it.planId == item.planId
}

fun Logbook.cancelAppointment(item: Appointment, restOfSeries: Boolean = false): Logbook {
    val removed = if (restOfSeries) seriesFrom(item).toSet()
        else if (item.completedBy(history)) emptySet() else setOf(item)
    return copy(schedule = schedule.filterNot { it in removed })
}

fun Logbook.removePlan(planId: String) = copy(
    plans = plans.filterNot { it.id == planId }, schedule = schedule.filterNot { it.planId == planId }
)

fun Logbook.validateSchedule() {
    val ids = plans.map { it.id }.toSet()
    require(schedule.distinctBy { it.key }.size == schedule.size)
    require(schedule.all { it.planId in ids && it.series.isNotBlank() && it.epochDay in 0L..2932896L })
}
