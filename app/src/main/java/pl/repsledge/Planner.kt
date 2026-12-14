package pl.repsledge

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.*

@Composable
fun WeekPlanner(vm: Journal, initial: LocalDate) {
    val book = vm.data
    val today = currentTrainingDate()
    val monday = initial.monday()
    fun show(day: LocalDate) {
        if (vm.navigation.lastOrNull() is Page.Week) vm.navigation[vm.navigation.lastIndex] = Page.Week(day)
    }
    val sunday = monday.plusDays(6)
    var add by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val pending = remember(book.schedule, book.history, monday) { book.pendingAppointments(monday, sunday) }
    val completed = remember(book.history, monday) { book.history.during(monday, sunday.plusDays(1)) }
    val week = (0L..6L).map { monday.plusDays(it) }
    Top("Plan tygodnia", vm::back) {
        if (today !in week) Link("Dzisiaj") { show(today) }
        IconTap(Icons.Rounded.Add, "Zaplanuj trening", Lime, Lime.copy(.11f)) { add = maxOf(today, monday) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconTap(Icons.Rounded.ChevronLeft, "Poprzedni tydzień") { show(monday.minusWeeks(1)) }
            val from = monday.label(if (monday.month == sunday.month) "d" else "d MMM")
            Label("$from – ${sunday.label("d MMM yyyy")}", Modifier.weight(1f), size = 18,
                align = TextAlign.Center, weight = FontWeight.Bold)
            IconTap(Icons.Rounded.ChevronRight, "Następny tydzień") { show(monday.plusWeeks(1)) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp), horizontalArrangement = Arrangement.Center) {
            Label("Wykonane  ${completed.size}", size = 13, color = Lime, weight = FontWeight.SemiBold)
            Hint("   ·   Do zrobienia  ${pending.count { it.day >= today }}")
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp),
            contentPadding = PaddingValues(bottom = 26.dp)) {
            items(week) { day ->
                val isToday = today == day
                val slots = pending.filter { it.day == day }
                val logs = completed.filter { it.trainingDay() == day }
                val empty = slots.isEmpty() && logs.isEmpty()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(46.dp).clip(FieldShape).clickable { vm.day(day) }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Label(days[day.dayOfWeek.value-1], size = 12, color = if (isToday) Lime else Muted)
                        Label(day.dayOfMonth.toString(), size = 22, color = if (isToday) Lime else Paper, weight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Panel(Modifier.weight(1f).then(if (isToday) Modifier.border(1.dp, Lime.copy(.65f), CardShape) else Modifier),
                        pad = 9, click = if (empty && day >= today) ({ add = day }) else null) {
                        if (empty) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 45.dp).padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Hint(if (day < today) "Brak treningu" else if (isToday) "Zaplanuj na dziś" else "Wolny dzień", Modifier.weight(1f))
                                if (day >= today) Symbol(Icons.Rounded.Add, "Dodaj na ${day.label()}", Muted, 21)
                            }
                        } else {
                            logs.forEach { workout ->
                                ItemRow(Icons.Rounded.CheckCircle, workout.name, "Wykonano · ${workout.checked.sets()}", Lime) {
                                    vm.open(Page.Session(workout.id))
                                }
                            }
                            slots.forEach { item -> key(item) { ScheduledRow(vm, item, today, ::show) } }
                            if (day >= today) {
                                HorizontalDivider(color = Line)
                                Link("Dodaj trening", Icons.Rounded.Add, Muted) { add = day }
                            }
                        }
                    }
                }
            }
        }
    }
    add?.let { date ->
        PlanDateDialog(vm, date, close = { add = null }, onScheduled = ::show)
    }
}

@Composable
fun ScheduledRow(vm: Journal, item: Appointment, today: LocalDate, onMoved: (LocalDate) -> Unit) {
    val book = vm.data
    val plan = book.plans.firstOrNull { it.id == item.planId } ?: return
    var options by remember { mutableStateOf(false) }
    val active = book.active?.let { it.planId == plan.id && it.trainingDay() == item.day } == true
    val canBegin = item.day == today && book.active == null
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clip(FieldShape).clickable { vm.open(Page.Plan(plan.id)) }.padding(6.dp)) {
            Label(plan.name, size = 16, lines = 2, weight = FontWeight.Bold)
            when {
                active -> Label("W trakcie", size = 13, color = Lime)
                item.day < today -> Label("Do przełożenia", size = 13, color = Amber)
                else -> Hint("${plan.blocks.size.exercises()} · ${plan.total.sets()}")
            }
        }
        if (active || canBegin) IconTap(Icons.Rounded.PlayArrow, if (active) "Wróć do treningu" else "Zacznij ${plan.name}",
            Lime, Lime.copy(.12f), size = 40) { if (active) vm.live() else vm.begin(plan) }
        IconTap(Icons.Rounded.MoreHoriz, "Termin ${plan.name} · ${item.day.label()}", Muted, size = 40) { options = true }
    }
    if (options) AppointmentDialog(vm, plan, item, today, onMoved) { options = false }
}

@Composable
private fun AppointmentDialog(vm: Journal, plan: Workout, item: Appointment, today: LocalDate,
                              onMoved: (LocalDate) -> Unit, close: () -> Unit) {
    val book = vm.data
    val rest = book.seriesFrom(item).size
    var remove by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(item.day) }
    val valid = selected >= today && selected != item.day && book.remainingDates(plan.id, listOf(selected)).isNotEmpty()
    if (remove) {
        Popup("Usunąć termin?", close) {
            Label("${plan.name} · ${item.day.label("d MMM yyyy")}")
            Hint("Plan i historia wykonanych treningów pozostaną bez zmian.")
            fun cancel(all: Boolean) {
                vm.change { it.cancelAppointment(item, all) }
                close()
            }
            Action("Tylko ten termin", Modifier.fillMaxWidth(), danger = true) { cancel(false) }
            if (rest > 1) Action("Ten i kolejne z cyklu ($rest)", Modifier.fillMaxWidth(), danger = true) { cancel(true) }
            Action("Anuluj", Modifier.fillMaxWidth(), secondary = true) { remove = false }
        }
    } else Popup(plan.name, close) {
        Hint("Zaplanowano na ${item.day.label("EEEE, d MMM yyyy")}")
        Tiny("Przenieś na")
        UpcomingDate(selected, today) { selected = it }
        if (selected != item.day && !valid) Label("Tego dnia masz już ten plan w kalendarzu.", size = 14, color = Amber)
        Action("Przenieś trening", Modifier.fillMaxWidth(), Icons.Rounded.Event, enabled = valid) {
            vm.change { it.moveAppointment(item, selected) }
            vm.toast("Przeniesiono na ${selected.label()}")
            close()
            onMoved(selected)
        }
        Link("Usuń z kalendarza", Icons.Rounded.DeleteOutline, Danger) { remove = true }
    }
}

@Composable
private fun UpcomingDate(date: LocalDate, today: LocalDate, select: (LocalDate) -> Unit) {
    val context = LocalContext.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Dziś", date == today) { select(today) }
        Chip("Jutro", date == today.plusDays(1)) { select(today.plusDays(1)) }
        Link(if (date < today) "Wybierz datę" else date.label("d MMM yyyy"), Icons.Rounded.CalendarMonth) {
            val initial = maxOf(today, date)
            DatePickerDialog(context, { _, y, m, d -> select(LocalDate.of(y,m+1,d)) },
                initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                datePicker.minDate = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.show()
        }
    }
}

@Composable
fun PlanDateDialog(vm: Journal, initial: LocalDate, initialPlan: Workout? = null,
                   close: () -> Unit, onScheduled: (LocalDate) -> Unit = {}) {
    val book = vm.data
    val today = currentTrainingDate()
    var id by rememberSaveable { mutableStateOf(initialPlan?.id) }
    var date by rememberSaveable { mutableStateOf(maxOf(initial, today)) }
    var weeks by rememberSaveable { mutableIntStateOf(0) }
    var weekdays by rememberSaveable { mutableStateOf(listOf(date.dayOfWeek)) }
    val plan = book.plans.firstOrNull { it.id == id }
    if (plan == null) {
        Popup("Wybierz plan", close) {
            Hint(date.label("EEEE, d MMMM yyyy").replaceFirstChar { it.uppercase() })
            book.plans.forEach { candidate ->
                ItemRow(Icons.Rounded.FitnessCenter, candidate.name,
                    listOf(candidate.folder, candidate.blocks.size.exercises()).filter { it.isNotBlank() }.joinToString(" · ")) {
                    id = candidate.id
                }
            }
            if (book.plans.isEmpty()) {
                Hint("Najpierw utwórz plan z ćwiczeniami.")
                Action("Nowy plan", Modifier.fillMaxWidth(), Icons.Rounded.Add) {
                    close()
                    vm.edit(Workout(""), Mode.PLAN)
                }
            }
        }
        return
    }
    Popup("Zaplanuj trening", close) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading(plan.name, Modifier.weight(1f), 19)
            if (initialPlan == null) Link("Zmień", Icons.Rounded.SwapHoriz) { id = null }
        }
        Tiny(if (weeks == 0) "Data" else "Początek cyklu")
        UpcomingDate(date, today) { new ->
            if (weekdays == listOf(date.dayOfWeek) || weeks == 0) weekdays = listOf(new.dayOfWeek)
            date = new
        }
        Tiny("Powtarzanie")
        val durations = listOf(0, 2, 4, 6, 8, 12)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            durations.forEach { n -> Chip(if (n == 0) "Raz" else "$n tyg.", weeks == n) { weeks = n } }
        }
        if (weeks > 0) {
            Tiny("Dni treningowe")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                DayOfWeek.values().forEach { day ->
                    val chosen = day in weekdays
                    Box(Modifier.weight(1f).heightIn(min = 42.dp).clip(CircleShape)
                        .background(if (chosen) Lime else Surface2).clickable {
                            weekdays = if (chosen) weekdays - day else weekdays + day
                        }.semantics { selected = chosen }, contentAlignment = Alignment.Center) {
                        Label(days[day.value-1], size = 13, color = if (chosen) Ink else Paper, weight = FontWeight.Bold)
                    }
                }
            }
        }
        val dates = datesForPlan(date, weeks, weekdays.toSet())
        val open = book.remainingDates(plan.id, dates)
        if (open.isNotEmpty()) {
            val range = if (open.size == 1) open.first().label("EEEE, d MMM yyyy")
                else "${open.first().label("d MMM")} – ${open.last().label("d MMM yyyy")}"
            Label(range.replaceFirstChar { it.uppercase() }, size = 14, color = Lime)
        }
        if (dates.isEmpty()) Hint("Wybierz co najmniej jeden dzień tygodnia.")
        if (open.size != dates.size) Hint("Pominięte terminy (${dates.size - open.size}) są już w kalendarzu dla tego planu.")
        Action(if (open.size > 1) "Dodaj ${open.size.count("termin", "terminy", "terminów")}" else "Dodaj do kalendarza",
            Modifier.fillMaxWidth(), Icons.Rounded.EventAvailable, enabled = open.isNotEmpty() && date >= today) {
            vm.change { it.schedulePlan(plan.id, open) }
            vm.toast("Dodano ${open.size.count("termin", "terminy", "terminów")}")
            close()
            onScheduled(open.first())
        }
    }
}
