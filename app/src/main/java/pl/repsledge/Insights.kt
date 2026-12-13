package pl.repsledge

import java.time.LocalDate

enum class PeriodLength(val title: String, val months: Long) {
    MONTH("Miesiąc", 1), HALF("Półrocze", 6), YEAR("Rok", 12);

    fun beginning(day: LocalDate): LocalDate {
        val offset = (day.monthValue - 1) % months
        return day.withDayOfMonth(1).minusMonths(offset)
    }
    fun titleFor(first: LocalDate) = when (this) {
        MONTH -> first.monthName()
        HALF -> (if (first.monthValue == 1) "Styczeń – czerwiec " else "Lipiec – grudzień ") + first.year
        YEAR -> first.year.toString()
    }
    fun periods(history: List<Workout>, today: LocalDate): List<LocalDate> =
        (listOf(beginning(today)) + history.map { beginning(it.started.day()) }).distinct().sortedDescending()
}

fun List<Workout>.during(first: LocalDate, until: LocalDate) =
    filter { it.started.day() >= first && it.started.day() < until }

fun List<Workout>.setCounts(includeWarmup: Boolean) =
    flatMap { it.blocks }.groupBy { it.exercise }.mapValues { (_, blocks) ->
        blocks.sumOf { it.completed(includeWarmup).size }
    }.filterValues { it > 0 }

fun Int.delta() = if (this > 0) "+$this" else toString()
fun Double.delta() = if (this > 0) "+${label()}" else label()

data class Comparison(val previous: Entry, val latest: Entry, val change: String)

// Compare the same movement at the same load or rep count. Keep unlike sets separate.
fun compareResults(kind: Kind, older: List<Entry>, newer: List<Entry>): Comparison? {
    if (older.isEmpty() || newer.isEmpty()) return null
    if (kind == Kind.LOAD) {
        val weight = older.map { it.load }.intersect(newer.map { it.load }.toSet()).maxOrNull()
        if (weight != null) {
            val a = older.filter { it.load == weight }.maxBy { it.amount }
            val b = newer.filter { it.load == weight }.maxBy { it.amount }
            return Comparison(a,b,"${(b.amount-a.amount).delta()} powt. przy ${weight.label()} kg")
        }
        val reps = older.map { it.amount }.intersect(newer.map { it.amount }.toSet()).minOrNull() ?: return null
        val a = older.filter { it.amount == reps }.maxBy { it.load }
        val b = newer.filter { it.amount == reps }.maxBy { it.load }
        return Comparison(a,b,"${(b.load-a.load).delta()} kg przy $reps powt.")
    }
    if (kind == Kind.CARDIO) {
        val distance = older.map { it.load }.intersect(newer.map { it.load }.toSet()).maxOrNull() ?: return null
        val a = older.filter { it.load == distance }.minBy { it.amount }
        val b = newer.filter { it.load == distance }.minBy { it.amount }
        return Comparison(a,b,"${(b.amount-a.amount).delta()} s na ${distance.label()} km")
    }
    val a = older.maxBy { it.amount }
    val b = newer.maxBy { it.amount }
    return Comparison(a,b,"${(b.amount-a.amount).delta()} " + if (kind == Kind.TIME) "s" else "powt.")
}

fun List<Workout>.performances(id: String) = mapNotNull { workout ->
    val rows = workout.blocks.filter { it.exercise == id }.flatMap { it.completed(false) }
    if (rows.isEmpty()) null else workout.started.day() to rows
}

data class Milestone(val exercise: Exercise, val best: Best)
fun Logbook.periodRecords(sessions: List<Workout>, start: LocalDate): List<Milestone> {
    val past = history.filter { it.started.day() < start }
    val warm = settings.warmups
    val current = sessions.flatMap { it.blocks }.groupBy { it.exercise }
    val prior = past.flatMap { it.blocks }.groupBy { it.exercise }
    return current.mapNotNull { (id, blocks) ->
        val ex = exercise(id)
        val pastRows = prior[id]?.flatMap { it.completed(warm) }.orEmpty()
        val baseline = pastRows.ifEmpty {
            sessions.sortedBy { it.started }.firstNotNullOfOrNull { session ->
                listOf(session).entries(id, warm).takeIf { it.isNotEmpty() }
            }.orEmpty()
        }
        val before = baseline.bests(ex.kind)
        val after = blocks.flatMap { it.completed(warm) }.bests(ex.kind)
        val improved = after.filterIndexed { i, b -> before.isNotEmpty() && b.value > before[i].value + 0.0001 }
        improved.firstOrNull()?.let { Milestone(ex, it) }
    }
}
