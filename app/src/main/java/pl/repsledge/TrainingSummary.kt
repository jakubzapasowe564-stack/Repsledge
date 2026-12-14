package pl.repsledge

import kotlin.math.roundToLong

data class WorkoutMetric(val title: String, val value: String)

fun Logbook.workoutMetric(w: Workout, rounded: Boolean = false): WorkoutMetric {
    val kg = volume(w)
    if (kg > 0) return WorkoutMetric("Objętość", (if (rounded && kg >= 1) kg.roundToLong().toString() else kg.label()) + " kg")
    var km = 0.0
    var reps = 0L
    var seconds = 0L
    for (block in w.blocks) {
        val entries = block.completed(settings.warmups)
        when (exercise(block.exercise).kind) {
            Kind.CARDIO -> km += entries.sumOf { it.load }
            Kind.REPS -> reps += entries.sumOf { it.amount.toLong() }
            Kind.TIME -> seconds += entries.sumOf { it.amount.toLong() }
            Kind.LOAD -> Unit
        }
    }
    return when {
        km > 0 -> WorkoutMetric("Dystans", "${km.label()} km")
        reps > 0 -> WorkoutMetric("Powtórzenia", reps.toString())
        seconds > 0 -> WorkoutMetric("Czas serii", seconds.duration())
        else -> WorkoutMetric("Ćwiczenia", w.blocks.count { it.sets.any(Entry::done) }.toString())
    }
}

fun Logbook.workoutStats(w: Workout, time: String = w.seconds.duration(), count: String = w.checked.toString(),
                         rounded: Boolean = false): Array<Pair<String, String>> {
    val metric = workoutMetric(w, rounded)
    return arrayOf("Czas" to time, metric.title to metric.value, "Serie" to count)
}

data class SetHighlight(val name: String, val result: String, val setCount: Int)
data class WorkoutCard(
    val title: String, val date: String?, val duration: String, val metric: WorkoutMetric,
    val sets: Int, val exercises: Int, val highlights: List<SetHighlight>, val demo: Boolean = false
)

fun Logbook.workoutCard(w: Workout, showNameDate: Boolean, showExercises: Boolean): WorkoutCard {
    val groups = w.blocks.groupBy { it.exercise }
    val highlights = if (!showExercises) emptyList() else groups.mapNotNull { (id, blocks) ->
        val ex = exercise(id)
        val rows = blocks.flatMap { it.completed(settings.warmups) }
        val representative = when (ex.kind) {
            Kind.LOAD -> rows.maxWithOrNull(compareBy({ it.load }, { it.amount }))
            Kind.TIME, Kind.REPS -> rows.maxByOrNull { it.amount }
            Kind.CARDIO -> rows.maxWithOrNull(compareBy({ it.load }, { -it.amount }))
        } ?: return@mapNotNull null
        SetHighlight(ex.name, representative.summary(ex.kind, false), rows.size)
    }
    return WorkoutCard(
        title = if (showNameDate) w.name else "Mój trening",
        date = if (showNameDate) w.trainingDay().label("d MMM yyyy") else null,
        duration = w.seconds.clock(), metric = workoutMetric(w), sets = w.checked,
        exercises = groups.size, highlights = highlights
    )
}

fun Logbook.shareText(w: Workout, showNameDate: Boolean = true, showExercises: Boolean = true) = buildString {
    val card = workoutCard(w, showNameDate, showExercises)
    appendLine(card.title + (card.date?.let { "  ·  $it" } ?: ""))
    appendLine("${card.duration}  ·  ${card.metric.title} ${card.metric.value}  ·  ${card.sets.sets()}")
    if (showExercises) w.blocks.forEach { block ->
        val ex = exercise(block.exercise)
        appendLine("\n${ex.name}")
        block.completed().forEach { set ->
            appendLine(set.summary(ex.kind) + if (set.type == SetType.NORMAL) "" else " (${set.type.title})")
        }
    }
    appendLine("\nRepsledge")
}
