package pl.repsledge

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** A separate, throwaway logbook for trying the app. No user entries feed this generator. */
fun demoJournal(today: LocalDate): Logbook {
    val plans = starterPlans()
    val zone = ZoneId.systemDefault()
    fun at(day: LocalDate, hour: Int) = day.atTime(hour, 15).atZone(zone).toInstant().toEpochMilli()
    val start = today.withDayOfYear(1).minusYears(1)
    val days = ChronoUnit.DAYS.between(start, today)
    val loads = listOf(
        listOf(55, 16, 12, 5, 15),
        listOf(45, 50, 40, 15, 10),
        listOf(65, 65, 120, 35, 40)
    )
    val workouts = buildList {
        for (i in 0 until days) {
            val day = start.plusDays(i)
            val index = when (day.dayOfWeek.value) {
                1 -> 0
                3 -> 1
                5 -> 2
                else -> continue
            }
            if ((i / 7) % 13 == 4L || i % 19 == 3L) continue
            val plan = plans[index]
            val step = (i * 10 / days).toInt()
            val blocks = plan.blocks.mapIndexed { pos, block ->
                val load = loads[index][pos] + if (pos == 0) 2.5 * step else step / 3 * 2.5
                val sets = block.sets.mapIndexed { n, set ->
                    val reps = (set.amount + (i / 7 + pos) % 3 - n).toInt()
                    set.copy(weight = load.label(), reps = reps.toString(), done = true, rpe = listOf("7","8","8,5")[n])
                }
                val warm = if (pos == 0) listOf(Entry("20","12",type = SetType.WARM, done = true)) else emptyList()
                block.copy(sets = warm + sets)
            }
            add(Workout(plan.name, blocks = blocks, planId = plan.id, started = at(day, if (i%5==0L) 9 else 18),
                seconds = 2520 + (i * 43 % 1300).toInt(), startZone = zone.id))
        }
    }
    val measurements = (0..9).map { i ->
        Measurement(at(today.minusDays(1 + i * 7L), 7), mapOf(Measure.WEIGHT to 78.4 + (i%3)*.2 + i*.1,
            Measure.WAIST to 83.0 + i*.25))
    }
    val sample = Logbook(plans = plans, history = workouts.reversed(), measurements = measurements,
        favorites = setOf("bench","lat","squat","pec"), goals = listOf(ExerciseGoal("bench", 80.0, 8),
            ExerciseGoal("lat", 67.5, 12), ExerciseGoal("squat", 85.0, 8)))
    return (0..2).fold(sample) { book, i ->
        val day = today.plusDays(i * 2L)
        book.schedulePlan(plans[i].id, datesForPlan(day, 4, setOf(day.dayOfWeek)))
    }
}
