package pl.repsledge

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

enum class Scene(val caption: String, val millis: Int) {
    OPEN("Prolog", 3800), CARDS("Pierwszy i ostatni trening", 6500),
    DAYS("Regularność", 5500), CLOCK("Godzina treningu", 5100),
    RADAR("Serie według partii", 5800), LOAD("Łączny ciężar", 5600),
    BEST("Rekordy", 5400), FINAL("Finał", 7600)
}

fun Long.spaced() = toString().reversed().chunked(3).joinToString(" ").reversed()

// An isolated fixture, never persisted or combined with the user's logbook.
fun sampleStory(period: PeriodLength = PeriodLength.HALF): Story {
    val first = LocalDate.of(2026,1,1)
    val movements = listOf(
        listOf("bench","incline","ohp","pushdown"),
        listOf("row","lat","curl","hammer"),
        listOf("squat","rdl","press","calf"),
        listOf("bench","row","lateral","squat")
    )
    val sessions = List(if (period == PeriodLength.HALF) 78 else 156) { i ->
        val day = first.plusMonths(if (i < 78) 0L else 6L).plusDays((i%78) * 181L / 78 + (i*37%5)/3)
        val time = day.atTime(listOf(18,19,17,18,8,18,20)[i%7],(i*17)%60)
        val blocks = movements[i%4].mapIndexed { j, id ->
            val weight = listOf(55,35,25,15)[j] + i/12 * 2.5
            Block(id,List(if (j==0 && i%5==0) 4 else 3) { Entry(weight.label(),(8 + (i+it)%4).toString(),done=true) })
        }
        Workout(listOf("Push","Pull","Nogi","Góra i dół")[i%4], blocks=blocks,
            started=time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),seconds=2460+(i*137)%2100)
    }
    return Story(Logbook(history=sessions.reversed()),first,period,first.plusMonths(period.months),true)
}

class Story(val book: Logbook, val start: LocalDate, val period: PeriodLength, today: LocalDate, val demo: Boolean=false) {
    val until = start.plusMonths(period.months)
    val complete = today >= until
    // Include all of today in a preview. The final day is still a preview until midnight.
    private val end = if (complete) until else today.plusDays(1)
    val title = period.titleFor(start)
    val label = when {
        demo -> "DEMO   /   $title"
        !complete -> "PODGLĄD   /   $title"
        else -> title
    }
    val sessions = book.history.during(start,end).sortedBy { it.started }
    private val previous = if (complete) book.history.during(start.minusMonths(period.months),start) else emptyList()
    val change = if (previous.isEmpty() || sessions.isEmpty()) null
        else (sessions.size - previous.size).delta()
    val days = sessions.map { ChronoUnit.DAYS.between(start,it.trainingDay()).toInt() }.toSet()
    val span = ChronoUnit.DAYS.between(start,until).toInt()
    val hourCounts = sessions.groupingBy { it.localStart().hour }.eachCount()
    val peakCount = hourCounts.values.maxOrNull() ?: 0
    val peaks = hourCounts.filterValues { it == peakCount }.keys.sorted()
    val peak = peaks.firstOrNull() ?: 0
    val sets = sessions.setCounts(book.settings.warmups).values.sum()
    val seconds = sessions.sumOf { it.seconds.toLong() }
    val kg = sessions.sumOf { book.volume(it) }
    val records = book.periodRecords(sessions,start)
    private val muscleCounts = sessions.setCounts(false).entries.filter { book.exercise(it.key).kind != Kind.CARDIO }
        .groupBy { book.exercise(it.key).muscle }
        .mapValues { (_, rows) -> rows.sumOf { it.value } }.entries.sortedByDescending { it.value }
    val groups = muscleCounts.take(6)
    val leaders = muscleCounts.takeWhile { it.value == muscleCounts.first().value }
    val popular = sessions.flatMap { w ->
        w.blocks.filter { it.completed(book.settings.warmups).isNotEmpty() }.map { it.exercise }.distinct()
    }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3)
    val most = popular.firstOrNull()?.let { book.exercise(it.key).name }
    val scenes = if (sessions.isEmpty()) emptyList() else Scene.entries.filter {
        when (it) {
            Scene.RADAR -> groups.isNotEmpty()
            Scene.BEST -> popular.isNotEmpty()
            else -> true
        }
    }
    fun caption(scene: Scene) = when {
        scene == Scene.LOAD && kg == 0.0 -> "Czas treningów"
        scene == Scene.BEST && records.isEmpty() -> "Najczęstsze ćwiczenie"
        scene == Scene.CARDS && sessions.size == 1 -> "Pierwszy trening"
        else -> scene.caption
    }
    fun result(w: Workout) = book.volume(w).let { if (it > 0) it.kilos() + " kg" else w.seconds.duration() }
    fun description(scene: Scene) = when (scene) {
        Scene.OPEN -> "Repsledge Wrapped · $label"
        Scene.CARDS -> listOfNotNull(sessions.size.sessions(),sessions.firstOrNull()?.name,
            sessions.lastOrNull()?.takeIf { sessions.size > 1 }?.name).joinToString(" · ")
        Scene.DAYS -> days.size.count("dzień treningowy","dni treningowe","dni treningowych")
        Scene.CLOCK -> "Najczęstsze godziny rozpoczęcia · " + peaks.joinToString { "$it:00" }
        Scene.RADAR -> groups.joinToString { "${it.key.title} · ${it.value.sets()}" }
        Scene.LOAD -> if (kg > 0) "${kg.kilos()} kg" else seconds.duration()
        Scene.BEST -> if (records.isEmpty()) most.orEmpty() else "Pobite rekordy · ${records.size.exercises()}"
        Scene.FINAL -> "${sessions.size.sessions()} · ${sets.sets()} · ${seconds.duration()}"
    }
}

fun Double.kilos(): String {
    val hundredths = (this * 100).roundToLong()
    val whole = (hundredths / 100).spaced()
    val fraction = (hundredths % 100).toString().padStart(2, '0').trimEnd('0')
    return if (fraction.isEmpty()) whole else "$whole,$fraction"
}
fun Long.duration(): String = if (this <= Int.MAX_VALUE) toInt().duration() else "${this/3600} godz. ${this/60%60} min"
fun Long.storyClock(): String = if (this <= Int.MAX_VALUE) toInt().clock() else
    String.format(java.util.Locale.ROOT,"%d:%02d:%02d",this/3600,this/60%60,this%60)
