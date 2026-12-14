package pl.repsledge

import java.time.LocalDate

enum class PeriodLength(val title: String, val months: Long) {
    HALF("Półrocze", 6), YEAR("Rok", 12);

    fun beginning(day: LocalDate): LocalDate {
        val offset = (day.monthValue - 1) % months
        return day.withDayOfMonth(1).minusMonths(offset)
    }
    fun titleFor(first: LocalDate) = when (this) {
        HALF -> (if (first.monthValue == 1) "Styczeń – czerwiec " else "Lipiec – grudzień ") + first.year
        YEAR -> first.year.toString()
    }
    fun periods(history: List<Workout>, today: LocalDate): List<LocalDate> =
        (listOf(beginning(today)) + history.map { it.trainingDay() }.filter { it <= today }.map(::beginning))
            .distinct().sortedDescending()
}

fun List<Workout>.during(first: LocalDate, until: LocalDate) =
    filter { val day = it.trainingDay(); day >= first && day < until }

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
    if (rows.isEmpty()) null else workout.trainingDay() to rows
}

data class Milestone(val exercise: Exercise, val best: Best)
fun Logbook.periodRecords(sessions: List<Workout>, start: LocalDate): List<Milestone> {
    val past = history.filter { it.trainingDay() < start }
    val warm = settings.warmups
    // Group all blocks from the same workout together, even if an exercise was added twice.
    val first = mutableMapOf<String, List<Entry>>()
    val current = mutableMapOf<String, MutableList<Entry>>()
    for (session in sessions.sortedBy { it.started }) {
        for ((id, blocks) in session.blocks.groupBy { it.exercise }) {
            val rows = blocks.flatMap { it.completed(warm) }
            if (rows.isEmpty()) continue
            first.putIfAbsent(id, rows)
            current.getOrPut(id) { mutableListOf() }.addAll(rows)
        }
    }
    val prior = past.asSequence().flatMap { it.blocks }.filter { it.exercise in current }.groupBy { it.exercise }
    return current.mapNotNull { (id, rows) ->
        val ex = exercise(id)
        val pastRows = prior[id]?.flatMap { it.completed(warm) }.orEmpty()
        val baseline = pastRows.ifEmpty { first.getValue(id) }
        val before = baseline.bests(ex.kind)
        val after = rows.bests(ex.kind)
        val improved = after.filterIndexed { i, b -> before.isNotEmpty() && b.value > before[i].value + 0.0001 }
        improved.firstOrNull()?.let { Milestone(ex, it) }
    }
}
