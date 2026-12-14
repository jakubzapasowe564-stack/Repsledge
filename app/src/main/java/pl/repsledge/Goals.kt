package pl.repsledge

import kotlinx.serialization.Serializable

/** Each target is evaluated against one completed, non-warm-up set.
 *  For cardio, amount is an optional time limit in seconds (0 means distance alone). */
@Serializable
data class ExerciseGoal(val exercise: String, val load: Double = 0.0, val amount: Int = 0) {
    fun valid(kind: Kind): Boolean {
        val hasLoad = load.isFinite() && load in 0.01..99999.99 && load.label().decimal() == load
        return when (kind) {
            Kind.LOAD -> hasLoad && amount in 1..604800
            Kind.TIME, Kind.REPS -> load == 0.0 && amount in 1..604800
            Kind.CARDIO -> hasLoad && amount in 0..604800
        }
    }

    fun title(kind: Kind): String = when (kind) {
        Kind.LOAD -> "${load.label()} kg × $amount"
        Kind.REPS -> "$amount powt."
        Kind.TIME -> amount.clock()
        Kind.CARDIO -> "${load.label()} km" + if (amount > 0) " w ${amount.clock()}" else ""
    }

    fun meets(set: Entry, kind: Kind): Boolean {
        if (!set.done || set.type == SetType.WARM) return false
        return when (kind) {
            Kind.LOAD -> set.load >= load && set.amount >= amount
            Kind.TIME, Kind.REPS -> set.amount >= amount
            Kind.CARDIO -> set.load >= load && (amount == 0 || set.amount <= amount)
        }
    }

    fun achievedIn(workout: Workout, kind: Kind) = workout.blocks.any { block ->
        block.exercise == exercise && block.sets.any { meets(it, kind) }
    }
}

data class GoalProgress(
    val goal: ExerciseGoal, val exercise: Exercise, val achieved: Workout?,
    val best: Entry?, val fraction: Float?, val detail: String
) {
    val title get() = goal.title(exercise.kind)
}

fun Logbook.setGoal(goal: ExerciseGoal): Logbook {
    require(goal.valid(exercise(goal.exercise).kind))
    return copy(goals = listOf(goal) + goals.filterNot { it.exercise == goal.exercise })
}

fun Logbook.progressFor(goal: ExerciseGoal): GoalProgress {
    val ex = exercise(goal.exercise)
    val kind = ex.kind
    val achieved = history.asReversed().firstOrNull { goal.achievedIn(it, kind) }
    val rows = (achieved?.let { listOf(it) } ?: history).entries(ex.id, false)
    fun result(best: Entry?, fraction: Double?, message: String) =
        GoalProgress(goal, ex, achieved, best, fraction?.coerceIn(0.0, 1.0)?.toFloat(), message)
    if (achieved != null) {
        val set = rows.first { goal.meets(it, kind) }
        return result(set, 1.0, "Osiągnięty ${achieved.trainingDay().label("d MMM yyyy")}")
    }
    if (rows.isEmpty()) return result(null, null, "Czeka na pierwszą serię roboczą")
    fun ratio(set: Entry) = set.amount.toDouble() / goal.amount
    return when (kind) {
        Kind.REPS, Kind.TIME -> {
            val best = rows.maxBy { it.amount }
            val left = goal.amount - best.amount
            result(best, ratio(best), if (kind == Kind.REPS) "Brakuje $left powt." else "Brakuje ${left.clock()}")
        }
        Kind.LOAD -> {
            val atWeight = rows.filter { it.load >= goal.load }.maxByOrNull { it.amount }
            val atReps = rows.filter { it.amount >= goal.amount }.maxByOrNull { it.load }
            when {
                atWeight != null -> result(atWeight, ratio(atWeight), "Brakuje ${goal.amount - atWeight.amount} powt. przy ${goal.load.label()} kg")
                atReps != null -> result(atReps, atReps.load / goal.load,
                    "Brakuje ${(goal.load - atReps.load).label()} kg przy ${goal.amount} powt.")
                else -> result(rows.first(), null, "Brak serii z docelowym ciężarem lub liczbą powtórzeń")
            }
        }
        Kind.CARDIO -> {
            val atDistance = rows.filter { it.load >= goal.load }.minByOrNull { it.amount }
            if (atDistance != null) result(atDistance, goal.amount.toDouble() / atDistance.amount,
                "Do limitu czasu brakuje ${(atDistance.amount - goal.amount).clock()}")
            else {
                val longest = rows.maxBy { it.load }
                result(longest, longest.load / goal.load, "Do dystansu brakuje ${(goal.load - longest.load).label()} km")
            }
        }
    }
}
