package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.*

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

@Composable
fun RecentResults(book: Logbook, ex: Exercise, block: Block, before: Long, occurrence: Int,
                  close: () -> Unit, apply: (Block) -> Unit) {
    val recent = remember(book.history, ex.id, before, occurrence) {
        book.history.asSequence().filter { it.started < before }.mapNotNull { session ->
            session.blocks.filter { it.exercise == ex.id }.getOrNull(occurrence)?.let { session to it }
        }.take(3).toList()
    }
    Popup("Ostatnie wyniki", close) {
        Label(ex.name, weight = FontWeight.Bold)
        if (block.sets.any { !it.done }) Hint("Przepiszesz ciężar i wynik tylko do niezaliczonych serii tego samego typu. Oceny RPE zostaną bez zmian.")
        recent.forEach { (workout, previous) ->
            val copy = block.withPrevious(previous, fillBlanksOnly = false)
            Column(Modifier.fillMaxWidth().background(Surface2, FieldShape).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label(workout.dateText(), size = 14, color = Lime, weight = FontWeight.SemiBold)
                if (previous.note.isNotEmpty()) Hint(previous.note)
                previous.sets.forEachIndexed { index, set ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Hint(if (set.type == SetType.NORMAL) "Seria ${index+1}" else set.type.title, Modifier.weight(1f))
                        Label(set.summary(ex.kind), size = 14, weight = FontWeight.Medium)
                    }
                }
                if (copy != block) Link("Przepisz wyniki", Icons.Rounded.ContentCopy) { apply(copy) }
            }
        }
    }
}

@Composable
fun DateLink(millis: Long, zone: ZoneId = ZoneId.systemDefault(), change: (Long) -> Unit) {
    val context = LocalContext.current
    val date = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)
    Link(date.toLocalDate().label("d MMM yyyy"), Icons.Rounded.CalendarMonth) {
        DatePickerDialog(context, { _, y, m, d ->
            change(date.with(LocalDate.of(y,m+1,d)).atZone(zone).toInstant().toEpochMilli())
        }, date.year, date.monthValue-1, date.dayOfMonth).apply {
            datePicker.minDate = 1L
            datePicker.maxDate = timestamp()
        }.show()
    }
}

@Composable
fun FinishPopup(vm: Journal, w: Workout, close: () -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(w.name) }
    var note by remember { mutableStateOf(w.note) }
    var date by remember { mutableLongStateOf(w.started) }
    val rawDuration = remember { w.elapsed(timestamp()) }
    var mins by remember { mutableStateOf((rawDuration / 60).toString()) }
    var seconds by remember { mutableStateOf((rawDuration % 60).toString()) }
    var plan by remember { mutableStateOf(false) }
    val duration = (mins.toIntOrNull() ?: -1) * 60 + (seconds.toIntOrNull() ?: 0)
    val existing = vm.data.plans.any { it.id == w.planId }
    val valid = name.isNotBlank() && date in 1..timestamp() && mins.toIntOrNull() in 0..99999 &&
        seconds.toIntOrNull() in 0..59
    Popup(if (vm.mode == Mode.LIVE) "Zakończ trening" else "Zapisz zmiany", close) {
        StatRow(*vm.data.workoutStats(w, rawDuration.clock(), rounded = true))
        if (w.checked < w.total) Label("Pominiemy niezaliczone serie (${w.total - w.checked}).", size = 14, color = Amber)
        Input(name, "Nazwa treningu") { name = it }
        Input(note, "Notatka do treningu", multi = true) { note = it }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
            DateLink(date, w.zone()) { date = it }
            val time = LocalDateTime.ofInstant(Instant.ofEpochMilli(date), w.zone())
            Link(time.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")), Icons.Rounded.Schedule) {
                TimePickerDialog(context, { _, h, m ->
                    date = time.withHour(h).withMinute(m).withSecond(0).atZone(w.zone()).toInstant().toEpochMilli()
                }, time.hour, time.minute, true).show()
            }
        }
        Tiny("Czas trwania")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
            Input(mins, "Minuty", Modifier.weight(1f), number = true) { if (it.all(Char::isDigit)) mins = it.take(5) }
            Hint("min")
            Input(seconds, "Sekundy", Modifier.weight(1f), number = true) { if (it.all(Char::isDigit)) seconds = it }
            Hint("s")
        }
        if (date > timestamp()) Hint("Początek treningu nie może przypadać w przyszłości.")
        if (date <= 0L) Hint("Wybierz późniejszą datę treningu.")
        if (vm.mode == Mode.LIVE) {
            Row(Modifier.clickable { plan = !plan }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(plan, { plan = it })
                Label(if (existing) "Zaktualizuj plan" else "Zapisz też jako plan")
            }
        }
        Action("Zapisz trening", Modifier.fillMaxWidth(), Icons.Rounded.Check, enabled = valid) {
            vm.finish(w.copy(name = name.trim(), note = note.trim(), started = date, seconds = duration,
                runningSince = null, planId = if (existing) w.planId else null), plan)
        }
    }
}

@Composable
fun RestSelector(rest: Int, close: () -> Unit, select: (Int) -> Unit) {
    var seconds by remember { mutableStateOf(rest.toString()) }
    Popup("Przerwa między seriami", close) {
        listOf(listOf(0, 30, 45), listOf(60, 90, 120), listOf(150, 180, 300)).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                group.forEach { n ->
                    Action(if (n == 0) "Wył." else n.clock(), modifier = Modifier.weight(1f), secondary = n != rest,
                        small = true) { select(n) }
                }
            }
        }
        Hint("Własny czas w sekundach (0–3600)")
        Input(seconds, "Sekundy", number = true) { if (it.all(Char::isDigit)) seconds = it }
        Action("Ustaw", modifier = Modifier.fillMaxWidth(), enabled = seconds.toIntOrNull() in 0..3600) { select(seconds.toInt()) }
    }
}

@Composable
fun PlateDialog(initial: String, close: () -> Unit) {
    var total by remember { mutableStateOf(initial) }
    var bar by remember { mutableStateOf("20") }
    val target = total.decimal()
    val base = bar.decimal()
    Popup("Kalkulator talerzy", close) {
        Hint("Łączny ciężar z gryfem (kg)")
        Input(total, "Ciężar", number = true) { total = it }
        Hint("Masa gryfu (kg)")
        Input(bar, "Gryf", number = true) { bar = it }
        if (base > 0 && target >= base && target <= 5000) {
            val result = splitPlates(target, base)
            Tiny("Na każdą stronę", color = Lime)
            if (result.counts.isEmpty()) Hint("Sam gryf")
            result.counts.forEach { (plate, n) -> Heading("$n × ${plate.label()} kg", size = 18) }
            if (result.remaining > 0) Label("Do celu brakuje ${result.remaining.label()} kg łącznie.", color = Amber)
        } else Hint("Podaj całkowity ciężar równy co najmniej masie gryfu.")
        Hint("Dostępne talerze w kg  ·  25 / 20 / 15 / 10 / 5 / 2,5 / 1,25")
    }
}

@Composable
fun Stopwatch(index: Int, close: () -> Unit, apply: (Int) -> Unit) {
    var started by rememberSaveable { mutableLongStateOf(0L) }
    var saved by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    val running = started != 0L
    LaunchedEffect(running) {
        while (running) {
            now = android.os.SystemClock.elapsedRealtime()
            kotlinx.coroutines.delay(100)
        }
    }
    val seconds = ((saved + if (running) now - started else 0L) / 1000).toInt()
    Popup("Stoper · Seria ${index + 1}", close) {
        Label(seconds.clock(), Modifier.fillMaxWidth(), 48, Lime, FontWeight.Bold, align = TextAlign.Center)
        Action(if (running) "Wstrzymaj" else if (saved > 0) "Wznów" else "Start",
            Modifier.fillMaxWidth(), if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) {
            now = android.os.SystemClock.elapsedRealtime()
            if (running) { saved += now - started; started = 0 } else started = now
        }
        Action("Wpisz czas do serii", Modifier.fillMaxWidth(), Icons.Rounded.Check, secondary = true,
            enabled = seconds > 0) { apply(seconds) }
        Link("Wyzeruj", Icons.Rounded.RestartAlt) { saved = 0; started = 0 }
    }
}

@Composable
fun WarmUpDialog(initial: String, close: () -> Unit, apply: (List<Entry>) -> Unit) {
    var target by remember { mutableStateOf(initial) }
    var step by remember { mutableStateOf("2,5") }
    val kg = target.decimal()
    val increment = step.decimal()
    val rows = listOf(40 to 8, 60 to 5, 80 to 3).mapNotNull { (percent, reps) ->
        val load = (kg * percent / 100 / increment).roundToInt() * increment
        if (load <= 0 || load >= kg) null else Entry(load.label(), reps.toString(), type = SetType.WARM)
    }.distinctBy { it.weight }
    Popup("Serie rozgrzewkowe", close) {
        Hint("Ciężar roboczy w kg")
        Input(target, "Ciężar", number = true) { target = it }
        Tiny("Zaokrąglenie w kg")
        Options(listOf("0,5", "1", "2,5", "5"), step) { step = it }
        Hint("40%, 60% i 80% ciężaru po zaokrągleniu. Możesz zmienić każdą serię przed wykonaniem.")
        rows.forEach { Label(it.summary(Kind.LOAD), weight = FontWeight.Bold) }
        Action("Dodaj rozgrzewkę", Modifier.fillMaxWidth(), Icons.Rounded.Add, enabled = rows.isNotEmpty()) { apply(rows) }
    }
}
