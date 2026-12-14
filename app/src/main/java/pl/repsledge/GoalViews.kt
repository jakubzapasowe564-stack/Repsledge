package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun GoalOverview(vm: Journal) {
    val book = vm.data
    val progress = remember(book.goals, book.history) { book.goals.map(book::progressFor) }
    val current = progress.firstOrNull { it.achieved == null }
    Panel(pad = 12, click = { vm.open(Page.Goals) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
            Symbol(Icons.Rounded.TrackChanges, color = Lime, size = 22)
            Column(Modifier.weight(1f)) {
                Label("Cele ćwiczeń", size = 17, weight = FontWeight.Bold)
                if (progress.isEmpty()) Hint("Ciężar, powtórzenia, czas lub dystans")
                else Hint("Osiągnięte  ${progress.count { it.achieved != null }} / ${progress.size}")
            }
            Symbol(Icons.Rounded.ChevronRight, color = Muted)
        }
        if (current != null) {
            Rule()
            Label(current.exercise.name, size = 14, lines = 2)
            GoalIndicator(current)
        }
    }
}

@Composable
private fun GoalIndicator(item: GoalProgress) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(item.title, Modifier.weight(1f), 19, Lime, FontWeight.Bold)
        if (item.achieved != null) Symbol(Icons.Rounded.CheckCircle, "Cel osiągnięty", Lime, 22)
    }
    if (item.fraction != null) {
        Box(Modifier.fillMaxWidth().padding(bottom = 7.dp).height(6.dp).clip(CircleShape).background(Line)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(item.fraction).background(Lime, CircleShape))
        }
    }
    Hint(item.detail)
}

@Composable
fun Goals(vm: Journal) {
    val book = vm.data
    val progress = remember(book.goals, book.history) { book.goals.map(book::progressFor).sortedBy { it.achieved != null } }
    var edit by rememberSaveable { mutableStateOf<String?>(null) }
    Top("Cele ćwiczeń", vm::back) {
        Link("Dodaj", Icons.Rounded.Add) { vm.open(Page.Pick(goal = true)) }
    }
    LazyColumn(contentPadding = Outer, verticalArrangement = gap) {
        if (progress.isEmpty()) item {
            Empty(Icons.Rounded.TrackChanges, "Co chcesz osiągnąć?",
                "Ustal cel dla wybranego ćwiczenia. Podczas treningu zobaczysz go przy seriach.") {
                Action("Wybierz ćwiczenie", icon = Icons.Rounded.Add) { vm.open(Page.Pick(goal = true)) }
            }
        } else item {
            Hint("Cel zaliczamy na podstawie jednej ukończonej serii z całej historii. Pomijamy rozgrzewkę.")
        }
        items(progress, key = { it.exercise.id }) { item ->
            val ex = item.exercise
            Panel {
                ExerciseRow(ex, trailing = {
                    IconTap(Icons.Rounded.Edit, "Edytuj cel · ${ex.name}", Muted, Surface2, 40, 19) { edit = ex.id }
                }) { vm.open(Page.ExerciseInfo(ex.id)) }
                GoalIndicator(item)
                if (item.best != null) {
                    Rule()
                    Hint(if (item.achieved == null) "Wynik z historii" else "Pierwsza zaliczona seria")
                    Label(item.best.summary(ex.kind, false), weight = FontWeight.Bold)
                }
                if (item.achieved != null) Link("Zobacz trening", Icons.Rounded.FitnessCenter) {
                    vm.open(Page.Session(item.achieved.id))
                }
            }
        }
    }
    edit?.let { id -> GoalDialog(vm, book.exercise(id), { edit = null }) }
}

@Composable
fun GoalDialog(vm: Journal, ex: Exercise, close: () -> Unit, saved: () -> Unit = {}) {
    val book = vm.data
    val original = book.goals.firstOrNull { it.exercise == ex.id }
    val kind = ex.kind
    val timed = kind == Kind.TIME || kind == Kind.CARDIO
    val dual = kind == Kind.LOAD || kind == Kind.CARDIO
    val initial = original?.amount?.takeIf { it > 0 }
    var weight by rememberSaveable { mutableStateOf(original?.load?.takeIf { it > 0 }?.label().orEmpty()) }
    var count by rememberSaveable { mutableStateOf(initial?.toString().orEmpty()) }
    var min by rememberSaveable { mutableStateOf(initial?.let { (it/60).toString() }.orEmpty()) }
    var sec by rememberSaveable { mutableStateOf(initial?.let { (it%60).toString() }.orEmpty()) }
    var remove by rememberSaveable { mutableStateOf(false) }
    val seconds = sec.toIntOrNull() ?: 0
    val amount = if (timed) (min.toIntOrNull() ?: 0)*60 + seconds else count.toIntOrNull() ?: 0
    val target = ExerciseGoal(ex.id, weight.decimal(), amount)
    val valid = target.valid(kind) && (!timed || seconds in 0..59) &&
        (kind != Kind.CARDIO || (min.isBlank() && sec.isBlank()) || amount > 0)
    val preview = remember(valid, target, book.history) { if (valid) book.progressFor(target) else null }
    if (remove) {
        Confirm("Usunąć cel?", "Wyniki ćwiczenia pozostaną w historii.", "Usuń cel", { remove = false }) {
            vm.change { it.copy(goals = it.goals.filterNot { g -> g.exercise == ex.id }) }
            close()
        }
        return
    }
    Popup(if (original == null) "Nowy cel" else "Edytuj cel", close) {
        Label(ex.name, weight = FontWeight.Bold)
        Hint(when (kind) {
            Kind.LOAD -> "Zalicz oba warunki w jednej serii roboczej. Większy ciężar lub więcej powtórzeń też się liczy."
            Kind.REPS -> "Minimalna liczba powtórzeń w jednej serii roboczej."
            Kind.TIME -> "Minimalny czas jednej serii roboczej."
            Kind.CARDIO -> "Minimalny dystans w jednej serii. Pozostaw czas pusty, jeśli liczy się tylko dystans."
        })
        if (dual) {
            val label = if (kind == Kind.LOAD) "Ciężar (kg)" else "Dystans (km)"
            Tiny(label)
            Input(weight, label, number = true) { weight = it }
        }
        if (timed) {
            Tiny(if (kind == Kind.TIME) "Czas" else "Limit czasu (opcjonalnie)")
            Row(horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) {
                Input(min, "Minuty", Modifier.weight(1f), number = true) { if (it.all(Char::isDigit)) min = it.take(5) }
                Hint("min")
                Input(sec, "Sekundy", Modifier.weight(1f), number = true) { if (it.all(Char::isDigit)) sec = it.take(2) }
                Hint("s")
            }
            if (seconds > 59) Label("Podaj liczbę sekund od 0 do 59.", size = 14, color = Amber)
        } else {
            Tiny("Powtórzenia")
            Input(count, "Liczba powtórzeń", number = true) { if (it.all(Char::isDigit)) count = it }
        }
        if (preview != null) {
            Label(preview.title, size = 18, color = Lime, weight = FontWeight.Bold)
            Hint(preview.detail)
        }
        Action("Zapisz cel", Modifier.fillMaxWidth(), Icons.Rounded.Check, enabled = valid) {
            vm.change { it.setGoal(target) }
            close()
            saved()
            vm.toast("Cel zapisany")
        }
        if (original != null) Link("Usuń cel", Icons.Rounded.DeleteOutline, Danger) { remove = true }
    }
}

@Composable
fun ExerciseTarget(vm: Journal, ex: Exercise, workout: Workout? = null) {
    val book = vm.data
    val goal = book.goals.firstOrNull { it.exercise == ex.id }
    var edit by remember { mutableStateOf(false) }
    if (goal != null) {
        val met = (workout != null && goal.achievedIn(workout, ex.kind)) ||
            remember(goal, book.history) { book.history.any { goal.achievedIn(it, ex.kind) } }
        Row(Modifier.fillMaxWidth().padding(top = 7.dp).clip(FieldShape).background(Lime.copy(.08f))
            .clickable { edit = true }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
            Symbol(if (met) Icons.Rounded.CheckCircle else Icons.Rounded.TrackChanges, color = Lime, size = 18)
            Label("${if (met) "Osiągnięty" else "Cel"} · ${goal.title(ex.kind)}", Modifier.weight(1f).padding(horizontal = 8.dp),
                size = 14, color = Lime, weight = FontWeight.SemiBold)
            Symbol(Icons.Rounded.Edit, "Edytuj cel", Muted, 16)
        }
    } else if (workout == null) Link("Ustaw cel", Icons.Rounded.TrackChanges) { edit = true }
    if (edit) GoalDialog(vm, ex, { edit = false })
}
