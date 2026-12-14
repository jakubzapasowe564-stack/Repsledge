package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.time.*

import androidx.compose.material.icons.automirrored.rounded.EventNote

class HistoryIndex(book: Logbook) {
    private val fields = buildMap {
        val descriptions = mutableMapOf<String, String>()
        for (session in book.history) {
            val text = listOf(session.name, session.note, session.folder, session.trainingDay().label("EEEE d MMMM yyyy"))
                .joinToString(" ").searchKey()
            val movements = session.blocks.map { block ->
                val exercise = descriptions.getOrPut(block.exercise) {
                    val ex = book.exercise(block.exercise)
                    "${ex.name} ${ex.aliases} ${ex.gear.title} ${ex.muscle.title}".searchKey()
                }
                if (block.note.isBlank()) exercise else "$exercise ${block.note.searchKey()}"
            }
            put(session.id, listOf(text) + movements)
        }
    }

    fun matches(session: Workout, query: List<String>) =
        query.all { word -> fields.getValue(session.id).any { word in it } }
}

@Composable
fun History(vm: Journal) {
    val book = vm.data
    val date = vm.selectedDay
    val today = currentTrainingDate()
    var month by rememberSaveable { mutableStateOf((date ?: today).withDayOfMonth(1)) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    fun stopSearch() { query = ""; searching = false }
    BackHandler(searching) { stopSearch() }
    fun moveMonth(offset: Long) {
        vm.selectedDay = null
        month = month.plusMonths(offset)
    }
    var adding by remember { mutableStateOf(false) }
    val scheduled = remember(book.schedule, book.history, month) {
        book.pendingAppointments(month, month.plusMonths(1).minusDays(1)).groupBy { it.day }
    }
    val index = if (searching) remember(book.history, book.custom) { HistoryIndex(book) } else null
    val sessions = remember(book.history, index, query, date) {
        val words = query.searchKey().split(' ').filter(String::isNotBlank)
        if (index != null) book.history.filter { index.matches(it, words) }
        else book.history.filter { date == null || it.trainingDay() == date }
    }
    Top("Historia") {
        if (searching) Link("Zamknij", Icons.Rounded.Close) { stopSearch() }
        else {
            if (date != null) Link("Wszystkie") { vm.selectedDay = null }
            if (book.history.isNotEmpty()) IconTap(Icons.Rounded.Search, "Szukaj treningu") { searching = true }
            IconTap(Icons.Rounded.CalendarMonth, "Plan tygodnia") { vm.open(Page.Week(date ?: today)) }
        }
    }
    if (adding) PlanDateDialog(vm, date ?: today, close = { adding = false }) {
        month = it.withDayOfMonth(1)
        vm.selectedDay = it
    }
    if (searching) {
        Input(query, "Trening, ćwiczenie lub notatka", Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
            .focusRequester(focus), icon = Icons.Rounded.Search) { query = it }
        LaunchedEffect(Unit) { if (query.isBlank()) focus.requestFocus() }
    }
    val scroll = rememberSaveable(searching, query, saver = LazyListState.Saver) { LazyListState() }
    LazyColumn(contentPadding = Outer, verticalArrangement = gap, state = scroll) {
        if (!searching) item {
            Panel(pad = 12) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTap(Icons.Rounded.ChevronLeft, "Poprzedni miesiąc") {
                        moveMonth(-1)
                    }
                    Label(month.monthName(), Modifier.weight(1f), 18, weight = FontWeight.Bold, align = TextAlign.Center)
                    IconTap(Icons.Rounded.ChevronRight, "Następny miesiąc") { moveMonth(1) }
                }
                Row(Modifier.padding(vertical = 7.dp)) { days.forEach {
                    Label(it, Modifier.weight(1f), 12, Muted, align = TextAlign.Center)
                } }
                val offset = month.dayOfWeek.value - 1
                val logged = book.history.map { it.trainingDay() }.toSet()
                repeat((month.lengthOfMonth() + offset + 6) / 7) { row ->
                    Row {
                        repeat(7) { weekday ->
                            val current = month.plusDays((row * 7 + weekday - offset).toLong())
                            Box(Modifier.weight(1f).height(41.dp), contentAlignment = Alignment.Center) {
                                if (current.month == month.month) {
                                    val training = current in logged
                                    val selected = current == date
                                    val planned = current in scheduled
                                    Box(Modifier.size(37.dp).clip(CircleShape)
                                        .background(if (training) Lime else if (selected) Surface2 else Color.Transparent)
                                        .then(when {
                                            selected -> Modifier.border(2.dp, Paper, CircleShape)
                                            planned -> Modifier.border(1.dp, if (current < today) Muted else Lime, CircleShape)
                                            else -> Modifier
                                        })
                                        .semantics { contentDescription = current.label("d MMMM") +
                                            if (planned) ", zaplanowano trening" else "" }
                                        .clickable { vm.selectedDay = if (selected) null else current },
                                        contentAlignment = Alignment.Center) {
                                        Label(current.dayOfMonth.toString(), size = 14, weight = FontWeight.Medium,
                                            color = if (training) Ink else if (current == today) Lime else Paper)
                                        if (planned && training) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                                            .size(4.dp).background(Ink, CircleShape))
                                    }
                                }
                            }
                        }
                    }
                }
                if (scheduled.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(11.dp).background(Lime, CircleShape))
                    Hint("  Wykonane     ")
                    Box(Modifier.size(11.dp).border(1.dp, Lime, CircleShape))
                    Hint("  Zaplanowane")
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (searching) Tiny("Cała historia · ${sessions.size.sessions()}", Modifier.padding(top = 8.dp))
                else {
                    Heading(date?.label("d MMMM yyyy") ?: "Wszystkie treningi", Modifier.weight(1f), 20)
                    if (date != null && date >= today) Link("Zaplanuj", Icons.Rounded.Add) { adding = true }
                }
            }
        }
        val appointments = if (searching) emptyList() else scheduled[date].orEmpty()
        items(appointments) { item ->
            key(item) {
                Panel(pad = 10) {
                    ScheduledRow(vm, item, today) { newDate ->
                        month = newDate.withDayOfMonth(1)
                        vm.selectedDay = newDate
                    }
                }
            }
        }
        if (sessions.isEmpty() && searching) item {
            Empty(Icons.Rounded.SearchOff, "Brak wyników", "Spróbuj innej nazwy lub fragmentu notatki.") {
                Link("Wyczyść wyszukiwanie") { query = "" }
            }
        } else if (sessions.isEmpty() && appointments.isEmpty()) item {
            Empty(Icons.AutoMirrored.Rounded.EventNote, if (date == null) "Brak treningów" else "Dzień bez treningu",
                if (date != null && date >= today) "Możesz zaplanować trening na ten dzień."
                else "Zapisane sesje pojawią się w kalendarzu.") {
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
                StatRow(*book.workoutStats(w, rounded = true))
                Rule()
                Hint(w.blocks.joinToString { book.exercise(it.exercise).name })
            }
        }
    }
}

fun Workout.dateText() = localStart().format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy · HH:mm", polish))

@Composable
fun SessionInfo(vm: Journal, w: Workout, saved: Boolean) {
    val book = vm.data
    var delete by remember { mutableStateOf(false) }
    val records = remember(w, book.history, book.settings.warmups) { book.records(w) }
    val achieved = remember(w, book.history, book.goals) {
        book.goals.filter { goal -> goal.achievedIn(w, book.exercise(goal.exercise).kind) }
            .map(book::progressFor).filter { it.achieved?.id == w.id }
    }
    Top(if (saved) "Trening zapisany" else "Szczegóły treningu", vm::back) {
        IconTap(Icons.Rounded.Share, "Udostępnij") { vm.open(Page.Share(w.id)) }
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
                StatRow(*book.workoutStats(w))
                if (saved) {
                    Spacer(Modifier.height(12.dp))
                    Action("Karta treningu", Modifier.fillMaxWidth(), Icons.Rounded.Share, secondary = true,
                        small = true) { vm.open(Page.Share(w.id)) }
                }
            }
        }
        if (achieved.isNotEmpty()) item {
            Panel(click = { vm.open(Page.Goals) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    Symbol(Icons.Rounded.TrackChanges, color = Lime)
                    Heading(if (achieved.size == 1) "Cel osiągnięty" else "Osiągnięte cele", size = 19)
                }
                achieved.forEach { goal ->
                    Spacer(Modifier.height(9.dp))
                    Label(goal.exercise.name)
                    Label(goal.title, color = Lime, weight = FontWeight.Bold)
                }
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
