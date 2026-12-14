package pl.repsledge

fun Logbook.toggleFavorite(id: String): Logbook {
    exercise(id)
    return copy(favorites = if (id in favorites) favorites - id else favorites + id)
}

fun Logbook.exerciseList(replace: Exercise? = null): List<Exercise> {
    val recent = history.asSequence().flatMap { it.blocks.asSequence() }.map { it.exercise }
        .distinct().withIndex().associate { it.value to it.index }
    return (custom + builtIns.values).filterNot { it.id == replace?.id }.sortedWith(compareBy(
        { replace != null && it.muscle != replace.muscle },
        { replace != null && it.kind != replace.kind },
        { it.id !in favorites }, { recent[it.id] ?: Int.MAX_VALUE }, { it.name.searchKey() }
    ))
}

/** Keep work already done under its original exercise. Never copy a weight onto a different movement. */
fun Logbook.substitute(workout: Workout, index: Int, id: String, mode: Mode): Workout {
    val original = workout.blocks[index]
    val live = mode == Mode.LIVE
    val previous = if (live) previous(id, workout.started) else null
    val oldKind = exercise(original.exercise).kind
    val newKind = exercise(id).kind
    val pending = original.sets.filter { !it.done }
    val sameUnits = oldKind == newKind || (oldKind in listOf(Kind.LOAD, Kind.REPS) && newKind in listOf(Kind.LOAD, Kind.REPS))
    val target = pending.filter { it.type != SetType.WARM }.map {
        Entry(reps = if (sameUnits && newKind != Kind.CARDIO) it.reps else "", type = it.type)
    }.ifEmpty { listOf(Entry()) }
    val replacement = Block(id, target, rest = original.rest ?: previous?.rest, linkNext = original.linkNext)
        .withPrevious(previous, fillBlanksOnly = true)
    val keep = live && original.completed().isNotEmpty()
    val blocks = workout.blocks.toMutableList()
    blocks[index] = replacement
    if (keep) {
        val inChain = original.linkNext || blocks.getOrNull(index - 1)?.linkNext == true
        blocks.add(index, original.copy(sets = original.completed(), linkNext = inChain))
    }
    return workout.copy(blocks = blocks)
}
