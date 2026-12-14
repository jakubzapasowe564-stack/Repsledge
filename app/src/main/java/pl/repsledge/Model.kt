package pl.repsledge

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

val polish = Locale.forLanguageTag("pl-PL")
val storageJson = Json { encodeDefaults = true; ignoreUnknownKeys = true }
fun uid() = UUID.randomUUID().toString()
fun timestamp() = System.currentTimeMillis()
fun Long.localTime(): LocalDateTime = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDateTime()
fun Long.day(): LocalDate = localTime().toLocalDate()
fun LocalDate.monday(): LocalDate = minusDays(dayOfWeek.value - 1L)
fun LocalDate.label(pattern: String = "d MMMM"): String = format(DateTimeFormatter.ofPattern(pattern, polish))
fun String.decimal() = replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
fun Double.label() = String.format(Locale.ROOT, "%.2f", this).trimEnd('0').trimEnd('.').replace('.', ',')
fun Int.clock(): String = if (this >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", this/3600, this/60%60, this%60)
    else String.format(Locale.ROOT, "%02d:%02d", this/60, this%60)
fun Int.duration(): String = when {
    this >= 3600 -> "${this/3600} godz. ${this/60%60} min"
    this >= 60 -> "${this/60} min"
    else -> "$this s"
}
fun Int.count(one: String, few: String, many: String) = "$this " + when {
    this == 1 -> one
    this % 10 in 2..4 && this % 100 !in 12..14 -> few
    else -> many
}
fun Int.exercises() = count("ćwiczenie", "ćwiczenia", "ćwiczeń")
fun Int.sets() = count("seria", "serie", "serii")
fun Int.sessions() = count("trening", "treningi", "treningów")
fun <T> List<T>.replacing(index: Int, item: T) = toMutableList().apply { set(index, item) }.toList()

enum class Kind(val title: String) {
    LOAD("Ciężar i powtórzenia"), REPS("Powtórzenia"), TIME("Czas"), CARDIO("Dystans i czas")
}
enum class Muscle(val title: String) {
    CHEST("Klatka piersiowa"), BACK("Plecy"), SHOULDERS("Barki"), BICEPS("Biceps"),
    TRICEPS("Triceps"), FOREARMS("Przedramiona"), QUADS("Przód ud"), HAMSTRINGS("Tył ud"),
    GLUTES("Pośladki"), CALVES("Łydki"), CORE("Brzuch"), FULL("Całe ciało"), CARDIO("Kardio")
}
enum class Gear(val title: String) {
    BAR("Sztanga"), DB("Hantle"), MACHINE("Maszyna"), CABLE("Wyciąg"), BODY("Masa ciała"),
    BAND("Guma"), KB("Kettlebell"), OTHER("Inne")
}
enum class SetType(val title: String, val tag: String) {
    NORMAL("Zwykła", ""), WARM("Rozgrzewka", "R"), DROP("Drop set", "D"), FAILURE("Do upadku", "U")
}

@Serializable
data class Exercise(
    val id: String, val name: String, val muscle: Muscle, val gear: Gear,
    val kind: Kind, val tip: String = "", val aliases: String = ""
)

@Serializable
data class Entry(
    val weight: String = "", val reps: String = "", val rpe: String = "",
    val type: SetType = SetType.NORMAL, val done: Boolean = false
) {
    // The second field stores seconds for timed activities. For cardio the first field is km.
    val amount get() = reps.toIntOrNull() ?: 0
    val load get() = weight.decimal()
    fun valid(kind: Kind) = amount in 1..604800 &&
        (kind != Kind.LOAD && kind != Kind.CARDIO ||
            weight.matches(Regex("[0-9]{1,5}([.,][0-9]{0,2})?")) && load > 0) &&
        (rpe.isBlank() || rpe.decimal() in 1.0..10.0)
    fun summary(kind: Kind, withRpe: Boolean = true): String = when (kind) {
        Kind.LOAD -> "${weight.ifBlank { "–" }} kg × ${reps.ifBlank { "–" }}"
        Kind.REPS -> "${reps.ifBlank { "–" }} powt."
        Kind.TIME -> amount.clock()
        Kind.CARDIO -> "${weight.ifBlank { "–" }} km · ${amount.clock()}"
    } + if (withRpe && rpe.isNotEmpty()) "  @ $rpe" else ""
    fun volume(kind: Kind) = if (kind == Kind.LOAD) load * amount else 0.0
    fun maxEstimate() = if (amount == 1) load else load * (1 + amount / 30.0)
}

@Serializable
data class Block(
    val exercise: String,
    val sets: List<Entry> = listOf(Entry()),
    val note: String = "",
    val rest: Int? = null,
    val linkNext: Boolean = false,
    val key: String = uid()
) {
    fun completed(warmups: Boolean = true) = sets.filter { it.done && (warmups || it.type != SetType.WARM) }

    // Match the nth set of each type, even if a warm-up or a drop set was added.
    fun alignedWith(past: Block?): List<Entry?> {
        val groups = past?.sets.orEmpty().groupBy { it.type }
        val positions = IntArray(SetType.entries.size)
        return sets.map { groups[it.type]?.getOrNull(positions[it.type.ordinal]++) }
    }

    fun withPrevious(past: Block?, fillBlanksOnly: Boolean): Block {
        val matched = alignedWith(past)
        return copy(sets = sets.mapIndexed { i, current ->
            val last = matched[i]
            if (current.done || last == null) current
            else current.copy(
                weight = if (fillBlanksOnly && current.weight.isNotBlank()) current.weight else last.weight,
                reps = if (fillBlanksOnly && current.reps.isNotBlank()) current.reps else last.reps
            )
        })
    }
}

@Serializable
data class Workout(
    val name: String,
    val id: String = uid(),
    val blocks: List<Block> = emptyList(),
    val note: String = "",
    val folder: String = "",
    val planId: String? = null,
    val started: Long = 0,
    val seconds: Int = 0,
    val runningSince: Long? = null,
    val restUntil: Long = 0,
    // Older backups only recorded the instant. New workouts keep their original local calendar date.
    val startZone: String? = null
) {
    fun zone(): ZoneId = startZone?.let { ZoneId.of(it) } ?: ZoneId.systemDefault()
    fun localStart(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(started), zone())
    fun trainingDay(): LocalDate = localStart().toLocalDate()
    val total get() = blocks.sumOf { it.sets.size }
    val checked get() = blocks.sumOf { it.sets.count(Entry::done) }
    fun elapsed(now: Long) = (seconds + (runningSince?.let { ((now - it) / 1000).coerceAtLeast(0) } ?: 0))
        .coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
    fun togglePause(now: Long) = copy(seconds = elapsed(now), runningSince = if (runningSince == null) now else null)
    fun asPlan(newName: String = name, newId: String = uid()) = Workout(
        name = newName.trim(), id = newId, note = note, folder = folder,
        blocks = blocks.map { b -> b.copy(sets = b.sets.map { it.copy(done = false, rpe = "") }) }
    )
    fun finished(now: Long): Workout = copy(
        name = name.trim().ifEmpty { "Trening dowolny" }, runningSince = null,
        seconds = elapsed(now), restUntil = 0,
        blocks = blocks.mapIndexedNotNull { i, block ->
            block.completed().takeIf { it.isNotEmpty() }?.let {
                block.copy(sets = it, linkNext = block.linkNext && blocks.getOrNull(i+1)?.completed()?.isNotEmpty() == true)
            }
        }
    )
    fun update(i: Int, block: Block) = copy(blocks = blocks.replacing(i, block))

    fun moved(from: Int, to: Int): Workout {
        val pairs = blocks.zipWithNext().filter { it.first.linkNext }.associate { it.first.key to it.second.key }
        val ordered = blocks.toMutableList().apply { add(to, removeAt(from)) }
        return copy(blocks = ordered.mapIndexed { pos, b ->
            b.copy(linkNext = b.linkNext && pos < ordered.lastIndex && pairs[b.key] == ordered[pos + 1].key)
        })
    }

    fun toggleSet(i: Int, j: Int, kind: Kind, rest: Int, now: Long, live: Boolean): Workout {
        val b = blocks[i]
        val entry = b.sets[j]
        require(entry.valid(kind))
        val checked = !entry.done
        val rows = b.sets.toMutableList()
        rows[j] = entry.copy(done = checked)
        val next = rows.getOrNull(j + 1)
        if (live && checked && kind == Kind.LOAD && entry.type == SetType.NORMAL &&
            next != null && !next.done && next.type == SetType.NORMAL && next.weight.isBlank()) {
            rows[j + 1] = next.copy(weight = entry.weight)
        }
        val nextInRound = nextInSuperset(i)?.let { it > i } == true
        val end = if (live && checked && !nextInRound && rest > 0) now + rest * 1000L else 0
        return update(i, b.copy(sets = rows)).copy(restUntil = end)
    }
}

enum class Measure(val title: String, val unit: String) {
    WEIGHT("Masa ciała", "kg"), WAIST("Talia", "cm"), CHEST("Klatka", "cm"),
    ARM("Ramię", "cm"), THIGH("Udo", "cm"), HIP("Biodra", "cm"), FAT("Tkanka tłuszczowa", "%")
}
@Serializable
data class Measurement(val date: Long, val values: Map<Measure, Double>, val id: String = uid())

@Serializable
data class Settings(
    val goal: Int = 3, val rest: Int = 90, val warmups: Boolean = false, val rpe: Boolean = true,
    val sound: Boolean = true, val keepAwake: Boolean = true
)

@Serializable
data class Logbook(
    val version: Int = 1,
    val plans: List<Workout> = starterPlans(),
    val history: List<Workout> = emptyList(),
    val custom: List<Exercise> = emptyList(),
    val measurements: List<Measurement> = emptyList(),
    val active: Workout? = null,
    val settings: Settings = Settings(),
    val schedule: List<Appointment> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val goals: List<ExerciseGoal> = emptyList()
) {
    fun exercise(id: String) = builtIns[id] ?: custom.first { it.id == id }
    fun previous(id: String, before: Long = Long.MAX_VALUE, occurrence: Int = 0) = history.asSequence()
        .filter { it.started < before }.mapNotNull { session ->
            session.blocks.asSequence().filter { it.exercise == id }.drop(occurrence).firstOrNull()
        }.firstOrNull()
    fun volume(workout: Workout) = workout.blocks.sumOf { b ->
        val kind = exercise(b.exercise).kind
        b.completed(settings.warmups).sumOf { it.volume(kind) }
    }
    fun start(plan: Workout?, now: Long, repeat: Boolean = false): Logbook {
        check(active == null)
        val base = plan?.asPlan() ?: Workout("Trening dowolny")
        val blocks = base.blocks.mapIndexed { index, b ->
            val occurrence = base.blocks.take(index).count { it.exercise == b.exercise }
            val past = previous(b.exercise, now, occurrence)
            b.withPrevious(past, fillBlanksOnly = true)
        }
        return copy(active = base.copy(started = now, startZone = ZoneId.systemDefault().id, runningSince = now, blocks = blocks,
            planId = if (repeat) null else plan?.id))
    }
    fun saved(w: Workout, now: Long, updatePlan: Boolean = false, editing: Boolean = false): Logbook {
        val session = w.finished(now).copy(startZone = w.zone().id)
        require(session.started > 0 && session.checked > 0 && session.blocks.all { b -> b.sets.all { it.valid(exercise(b.exercise).kind) } })
        return copy(
            active = if (editing) active else null,
            history = (history.filterNot { it.id == w.id } + session).sortedByDescending { it.started },
            plans = if (!updatePlan) plans else if (w.planId == null) listOf(session.asPlan()) + plans
            else plans.map { if (it.id == w.planId) w.asPlan(w.name, it.id).copy(folder = it.folder) else it }
        )
    }
    fun validate(): Logbook {
        require(version == 1 && settings.goal in 1..14 && settings.rest in 0..3600)
        validateSchedule()
        favorites.forEach { exercise(it) }
        require(goals.distinctBy { it.exercise }.size == goals.size && goals.all { it.valid(exercise(it.exercise).kind) })
        require(custom.all { it.id !in builtIns && it.name.isNotBlank() } && custom.distinctBy { it.id }.size == custom.size)
        val all = plans + history + listOfNotNull(active)
        require(all.distinctBy { it.id }.size == all.size)
        all.forEach { w ->
            w.zone() // Validate the optional zone before accepting imported history.
            require(w.started >= 0 && w.seconds >= 0 && w.blocks.distinctBy { it.key }.size == w.blocks.size)
            require(w.blocks.lastOrNull()?.linkNext != true)
            w.blocks.forEach { b ->
                val kind = exercise(b.exercise).kind
                require(b.sets.isNotEmpty() && (b.rest ?: 0) in 0..3600 && b.sets.all { !it.done || it.valid(kind) })
            }
        }
        require(history.all { it.checked > 0 && it.checked == it.total && it.started > 0 && it.runningSince == null })
        require(active == null || active.started > 0)
        require(measurements.distinctBy { it.id }.size == measurements.size)
        require(measurements.all { it.values.isNotEmpty() && it.values.all { (_,v) -> v.isFinite() && v > 0 } })
        return copy(history = history.sortedByDescending { it.started }, measurements = measurements.sortedByDescending { it.date },
            schedule = schedule.sortedBy { it.epochDay })
    }
}

fun List<Workout>.streak(today: LocalDate): Int {
    val weeks = map { it.trainingDay().monday() }.toSet()
    var week = today.monday()
    if (week !in weeks) week = week.minusWeeks(1)
    var count = 0
    while (week in weeks) { count++; week = week.minusWeeks(1) }
    return count
}

data class Best(val name: String, val value: Double, val unit: String) {
    fun text() = "${value.label()} $unit"
}
fun List<Entry>.bests(kind: Kind): List<Best> {
    if (isEmpty()) return emptyList()
    return when (kind) {
        Kind.LOAD -> listOf(
            Best("Ciężar", maxOf { it.load }, "kg"),
            Best("Szac. 1RM", maxOf { it.maxEstimate() }, "kg"),
            Best("Objętość serii", maxOf { it.volume(kind) }, "kg")
        )
        Kind.REPS -> listOf(Best("Powtórzenia", maxOf { it.amount }.toDouble(), "powt."))
        Kind.TIME -> listOf(Best("Czas", maxOf { it.amount }.toDouble(), "s"))
        Kind.CARDIO -> listOf(Best("Dystans", maxOf { it.load }, "km"),
            Best("Śr. prędkość", maxOf { it.load * 3600 / it.amount }, "km/h"))
    }
}
fun List<Workout>.entries(id: String, warmups: Boolean) = flatMap { w ->
    w.blocks.filter { it.exercise == id }.flatMap { it.completed(warmups) }
}
fun Logbook.records(w: Workout, only: String? = null): List<Pair<Exercise, Best>> {
    val past = history.filter { it.started < w.started && it.id != w.id }
    val ids = if (only != null) listOf(only) else w.blocks.map { it.exercise }.distinct()
    return ids.flatMap { id ->
        val ex = exercise(id)
        val old = past.entries(id, settings.warmups).bests(ex.kind)
        val current = listOf(w).entries(id, settings.warmups).bests(ex.kind)
        current.filterIndexed { i, best -> old.isNotEmpty() && best.value > old[i].value + 0.0001 }.map { ex to it }
    }
}

data class Plates(val counts: Map<Double, Int>, val remaining: Double)
fun splitPlates(target: Double, bar: Double): Plates {
    var grams = ((target - bar) * 1000).roundToInt().coerceAtLeast(0)
    val counts = linkedMapOf<Double, Int>()
    for (plate in listOf(25000, 20000, 15000, 10000, 5000, 2500, 1250)) {
        val n = grams / (2 * plate)
        if (n > 0) counts[plate / 1000.0] = n
        grams %= 2 * plate
    }
    return Plates(counts, grams / 1000.0)
}
