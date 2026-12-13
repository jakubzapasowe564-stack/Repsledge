package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.time.*

import android.content.Intent
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

@Composable
fun History(vm: Journal) {
    val book = vm.data
    val date = vm.selectedDay
    var month by remember(date) { mutableStateOf((date ?: LocalDate.now()).withDayOfMonth(1)) }
    val sessions = book.history.filter { date == null || it.started.day() == date }
    Top("Historia") {
        if (date != null) Link("Pokaż wszystkie") { vm.selectedDay = null }
    }
    LazyColumn(contentPadding = Outer, verticalArrangement = gap) {
        item {
            Panel(pad = 12) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTap(Icons.Rounded.ChevronLeft, "Poprzedni miesiąc") {
                        month = month.minusMonths(1)
                    }
                    Label(month.monthName(), Modifier.weight(1f), 18, weight = FontWeight.Bold, align = TextAlign.Center)
                    IconTap(Icons.Rounded.ChevronRight, "Następny miesiąc") { month = month.plusMonths(1) }
                }
                Row(Modifier.padding(vertical = 7.dp)) { days.forEach {
                    Label(it, Modifier.weight(1f), 12, Muted, align = TextAlign.Center)
                } }
                val offset = month.dayOfWeek.value - 1
                val logged = book.history.map { it.started.day() }.toSet()
                repeat((month.lengthOfMonth() + offset + 6) / 7) { row ->
                    Row {
                        repeat(7) { weekday ->
                            val current = month.plusDays((row * 7 + weekday - offset).toLong())
                            Box(Modifier.weight(1f).height(41.dp), contentAlignment = Alignment.Center) {
                                if (current.month == month.month) {
                                    val training = current in logged
                                    val selected = current == date
                                    Box(Modifier.size(37.dp).clip(CircleShape)
                                        .background(if (training) Lime else if (selected) Surface2 else Color.Transparent)
                                        .then(if (selected) Modifier.border(2.dp, Paper, CircleShape) else Modifier)
                                        .clickable { vm.selectedDay = if (selected) null else current },
                                        contentAlignment = Alignment.Center) {
                                        Label(current.dayOfMonth.toString(), size = 14, weight = FontWeight.Medium,
                                            color = if (training) Ink else if (current == LocalDate.now()) Lime else Paper)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Heading(date?.label("d MMMM yyyy") ?: "Wszystkie treningi", size = 20) }
        if (sessions.isEmpty()) item {
            Empty(Icons.AutoMirrored.Rounded.EventNote, if (date == null) "Brak treningów" else "Dzień bez treningu",
                "Zapisane sesje pojawią się w kalendarzu.") {
                if (date == null) Link("Przejdź do treningu") { vm.root(Tab.HOME) }
                else Link("Pokaż wszystkie treningi") { vm.selectedDay = null }
            }
        }
        items(sessions, key = { it.id }) { w ->
            Panel(click = { vm.open(Page.Session(w.id)) }) {
                Hint(w.dateText())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading(w.name, Modifier.weight(1f).padding(vertical = 6.dp), 19)
                    Symbol(Icons.Rounded.ChevronRight, color = Muted)
                }
                StatRow("Czas" to w.seconds.duration(), "Objętość" to "${book.volume(w).roundToInt()} kg",
                    "Serie" to w.checked.toString())
                Rule()
                Hint(w.blocks.joinToString { book.exercise(it.exercise).name })
            }
        }
    }
}

fun Workout.dateText() = started.localTime().format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy · HH:mm", polish))

fun Logbook.shareText(w: Workout) = buildString {
    appendLine("${w.name}  ·  ${w.dateText()}")
    appendLine("${w.seconds.duration()}  ·  ${volume(w).label()} kg  ·  ${w.checked.sets()}")
    if (w.note.isNotBlank()) appendLine(w.note)
    w.blocks.forEach { block ->
        val ex = exercise(block.exercise)
        appendLine("\n${ex.name}")
        block.sets.forEach { set ->
            appendLine(set.summary(ex.kind) + if (set.type == SetType.NORMAL) "" else " (${set.type.title})")
        }
    }
    appendLine("\nRepsledge")
}

@Composable
fun SessionInfo(vm: Journal, w: Workout, saved: Boolean) {
    val book = vm.data
    val context = LocalContext.current
    var delete by remember { mutableStateOf(false) }
    val records = remember(w, book.history, book.settings.warmups) { book.records(w) }
    Top(if (saved) "Trening zapisany" else "Szczegóły treningu", vm::back) {
        IconTap(Icons.Rounded.Share, "Udostępnij") {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, book.shareText(w))
            context.startActivity(Intent.createChooser(send, "Udostępnij trening"))
        }
        if (saved) IconTap(Icons.Rounded.Check, "Gotowe", Lime) { vm.root(Tab.HOME) }
    }
    LazyColumn(contentPadding = Outer, verticalArrangement = gap) {
        item {
            Panel {
                if (saved) {
                    Symbol(Icons.Rounded.CheckCircle, color = Lime, size = 40)
                    Spacer(Modifier.height(10.dp))
                }
                Hint(w.dateText())
                Heading(w.name, Modifier.padding(vertical = 6.dp), 23)
                if (w.note.isNotBlank()) Label(w.note, size = 14, color = Muted)
                Rule()
                StatRow("Czas" to w.seconds.duration(), "Objętość" to "${book.volume(w).label()} kg",
                    "Serie" to w.checked.toString())
            }
        }
        if (records.isNotEmpty()) item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    Symbol(Icons.Rounded.EmojiEvents, color = Amber)
                    Heading("Nowe rekordy", size = 19)
                }
                records.forEach { (ex, record) ->
                    Spacer(Modifier.height(10.dp))
                    Label(ex.name, weight = FontWeight.Bold)
                    Label("${record.name}  ·  ${record.text()}", color = Amber)
                }
            }
        }
        items(w.blocks, key = { it.key }) { b ->
            val ex = book.exercise(b.exercise)
            Panel {
                ExerciseRow(ex) { vm.open(Page.ExerciseInfo(ex.id)) }
                if (b.note.isNotBlank()) Hint(b.note)
                b.sets.forEachIndexed { index, s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Hint(if (s.type == SetType.NORMAL) "Seria ${index+1}" else s.type.title)
                        Label(s.summary(ex.kind), weight = FontWeight.Medium)
                    }
                }
                if (b.linkNext) Tiny("Superseria ↓", color = Lime)
            }
        }
        item {
            Panel {
                ItemRow(Icons.Rounded.Replay, "Powtórz trening") { vm.begin(w, repeat = true) }
                ItemRow(Icons.Rounded.BookmarkAdd, "Utwórz plan z treningu") { vm.edit(w.asPlan(), Mode.PLAN) }
                ItemRow(Icons.Rounded.Edit, "Edytuj trening") { vm.edit(w, Mode.HISTORY) }
                ItemRow(Icons.Rounded.DeleteOutline, "Usuń trening", color = Danger) { delete = true }
            }
        }
    }
    if (delete) Confirm("Usunąć trening?", "Tej operacji nie można cofnąć.", "Usuń trening", { delete = false }) {
        vm.day(null)
        vm.change { it.copy(history = it.history - w) }
    }
}
