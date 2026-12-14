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
import androidx.compose.ui.res.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import java.time.*

import androidx.compose.ui.layout.ContentScale
import java.time.format.TextStyle as DateStyle

val days = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
fun LocalDate.monthName() = month.getDisplayName(DateStyle.FULL_STANDALONE, polish).replaceFirstChar { it.uppercase() } + " " + year
fun Logbook.groups(w: Workout) = w.blocks.map { exercise(it.exercise).muscle }.toSet()

@Composable
fun Home(vm: Journal) {
    val book = vm.data
    var choose by remember { mutableStateOf(false) }
    val folders = book.plans.map { it.folder }.distinct().filter { it.isNotBlank() }
    val current = vm.folder.takeIf { it in folders }.orEmpty()
    val shown = book.plans.filter { current.isEmpty() || it.folder == current }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = Outer, verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Wordmark()
                IconTap(Icons.Rounded.Settings, "Ustawienia", bg = Surface1, size = 41, iconSize = 21) { vm.open(Page.Settings) }
            }
            Week(vm)
            Spacer(Modifier.height(20.dp))
            StartCard(vm)
            Row(Modifier.fillMaxWidth().padding(top = 17.dp), verticalAlignment = Alignment.CenterVertically) {
                Heading(current.ifEmpty { "Plany treningowe" }, Modifier.weight(1f), 21)
                if (folders.isNotEmpty()) IconTap(if (current.isNotBlank()) Icons.Rounded.Folder else Icons.Rounded.FolderOpen,
                    "Filtruj foldery", if (current.isNotBlank()) Lime else Muted, iconSize = 21) { choose = true }
                Link("Nowy", Icons.Rounded.Add) { vm.edit(Workout("", folder = current), Mode.PLAN) }
            }
        }
        items(shown, key = { it.id }) { plan ->
            Panel(pad = 13, click = { vm.open(Page.Plan(plan.id)) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    Anatomy(book.groups(plan), Modifier.size(66.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Label(plan.name, size = 18, weight = FontWeight.Bold, lines = 2)
                        Hint("${plan.blocks.size.exercises()}  ·  ${plan.total.sets()}")
                    }
                    IconTap(Icons.Rounded.PlayArrow, "Rozpocznij ${plan.name}", Lime, Lime.copy(.11f), 44, 26) { vm.begin(plan) }
                }
            }
        }
        if (shown.isEmpty()) item {
            Empty(Icons.Rounded.FitnessCenter, "Ułóż własny plan", "Wybierz ćwiczenia i ustal cel każdej serii.") {
                Action("Utwórz plan", icon = Icons.Rounded.Add) { vm.edit(Workout(""), Mode.PLAN) }
            }
        }
    }
    if (choose) Popup("Foldery planów", { choose = false }) {
        (listOf("") + folders).forEach { folder ->
            ItemRow(Icons.Rounded.Folder, folder.ifBlank { "Wszystkie plany" }, color = if (folder == current) Lime else Paper) {
                vm.folder = folder
                choose = false
            }
        }
    }
}

@Composable
fun Week(vm: Journal) {
    val today = currentTrainingDate()
    val monday = today.monday()
    val dates = vm.data.history.map { it.trainingDay() }.filter { it in monday..today }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clip(FieldShape).clickable { vm.day(null) }.padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Label(today.monthName(), size = 16, weight = FontWeight.Bold)
            Symbol(Icons.Rounded.ExpandMore, "Kalendarz", color = Muted, size = 20)
        }
        Row(Modifier.clip(FieldShape).clickable { vm.open(Page.Settings) }.padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Symbol(Icons.Rounded.TrackChanges, "Cel tygodniowy", Lime, 17)
            Label("${dates.size} / ${vm.data.settings.goal}", size = 14, weight = FontWeight.Bold)
            Hint("w tygodniu")
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEachIndexed { index, label ->
            val day = monday.plusDays(index.toLong())
            val current = today == day
            Column(Modifier.width(39.dp).clip(CircleShape).clickable { vm.day(day) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Label(label, size = 12, color = if (current) Lime else Muted, weight = FontWeight.Medium)
                Box(Modifier.size(37.dp).background(when {
                    current -> Lime
                    day in dates -> Lime.copy(.17f)
                    else -> Surface1
                }, CircleShape), contentAlignment = Alignment.Center) {
                    Label(day.dayOfMonth.toString(), size = 15, weight = FontWeight.SemiBold,
                        color = if (current) Ink else if (day in dates) Lime else Paper)
                    if (day in dates) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(4.dp)
                        .background(if (current) Ink else Lime, CircleShape))
                }
            }
        }
    }
}

@Composable
fun StartCard(vm: Journal) {
    val active = vm.data.active
    Box(Modifier.fillMaxWidth().clip(CardShape).background(Surface1).border(1.dp, Line, CardShape)) {
        Image(painterResource(R.drawable.strength), null, Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to Color(0xFF131519), .40f to Color(0xBF111317), .82f to Color.Transparent)))
        Column(Modifier.padding(20.dp).heightIn(min = 150.dp), verticalArrangement = Arrangement.SpaceBetween) {
            if (active == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Symbol(Icons.Rounded.Bolt, color = Lime, size = 17)
                    Tiny("Szybki start", color = Lime)
                }
                Text("TRENING\nDOWOLNY", fontFamily = Display, fontSize = 35.sp, lineHeight = 32.sp, color = Paper)
                Spacer(Modifier.height(6.dp))
                Action("Rozpocznij", icon = Icons.Rounded.PlayArrow, small = true) { vm.begin() }
            } else {
                Tiny(if (active.runningSince != null) "Trening trwa" else "Wstrzymano", color = Lime)
                Label(active.name, Modifier.fillMaxWidth(.7f), 22, weight = FontWeight.Bold, lines = 2)
                Label("${active.elapsed(nowTick()).clock()}   ·   ${active.checked.sets()}", size = 15)
                Action("Wróć do treningu", icon = Icons.Rounded.PlayArrow, small = true) { vm.live() }
            }
        }
    }
}

@Composable
fun PlanInfo(vm: Journal, plan: Workout) {
    var delete by remember { mutableStateOf(false) }
    Top(plan.name, vm::back) {
        IconTap(Icons.Rounded.Edit, "Edytuj plan") { vm.edit(plan, Mode.PLAN) }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(Outer), gap) {
        Panel {
            if (plan.folder.isNotBlank()) Tiny(plan.folder, color = Lime)
            Heading("${plan.blocks.size.exercises()}  ·  ${plan.total.sets()}", Modifier.padding(vertical = 7.dp))
            if (plan.note.isNotBlank()) Label(plan.note, color = Muted)
            Spacer(Modifier.height(8.dp))
            Action("Rozpocznij trening", Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow) { vm.begin(plan) }
        }
        Panel {
            plan.blocks.forEach { block ->
                val ex = vm.data.exercise(block.exercise)
                val details = block.sets.map { it.summary(ex.kind) }.distinct()
                ExerciseRow(ex, "${block.sets.size.sets()}  ·  " + details.joinToString(", ")) { vm.open(Page.ExerciseInfo(ex.id)) }
                if (block.note.isNotBlank()) Hint(block.note)
                if (block.linkNext) Tiny("Superseria", color = Lime)
            }
        }
        Panel {
            ItemRow(Icons.Rounded.ContentCopy, "Powiel plan") { vm.edit(plan.asPlan(plan.name + " (kopia)"), Mode.PLAN) }
            ItemRow(Icons.Rounded.DeleteOutline, "Usuń plan", color = Danger) { delete = true }
        }
    }
    if (delete) Confirm("Usunąć plan?", "Historia wykonanych treningów pozostanie w dzienniku.", "Usuń plan", { delete = false }) {
        vm.back()
        vm.change { it.copy(plans = it.plans - plan) }
    }
}
