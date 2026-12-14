package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch

@Composable
fun Editor(vm: Journal) {
    val workout = vm.editing ?: return
    val plan = vm.mode == Mode.PLAN
    val live = vm.mode == Mode.LIVE
    val focus = LocalFocusManager.current
    val position = if (live) vm.livePosition else vm.editorPosition
    val scroll = rememberLazyListState(position.first, position.second)
    DisposableEffect(scroll) {
        onDispose {
            val current = scroll.firstVisibleItemIndex to scroll.firstVisibleItemScrollOffset
            if (live) vm.livePosition = current else vm.editorPosition = current
        }
    }
    val scope = rememberCoroutineScope()
    fun jump(index: Int) { scope.launch { scroll.animateScrollToItem(index + 1) } }
    var outline by remember { mutableStateOf(false) }
    var finish by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    val title = when (vm.mode) {
        Mode.LIVE -> "Trening"
        Mode.PLAN -> if (vm.data.plans.any { it.id == workout.id }) "Edytuj plan" else "Nowy plan"
        Mode.HISTORY -> "Edytuj trening"
    }
    Row(Modifier.fillMaxWidth().padding(6.dp, 9.dp, 14.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTap(if (live) Icons.Rounded.ExpandMore else Icons.AutoMirrored.Rounded.ArrowBack,
            if (live) "Zminimalizuj" else "Wróć", click = vm::back)
        Heading(title, Modifier.weight(1f), 20)
        if (workout.blocks.isNotEmpty()) IconTap(Icons.AutoMirrored.Rounded.FormatListBulleted, "Lista ćwiczeń") { outline = true }
        Action(if (live) "Zakończ" else "Zapisz", small = true) {
            focus.clearFocus()
            when {
                plan && workout.name.isBlank() -> vm.toast("Nadaj nazwę planowi.")
                plan && workout.blocks.isEmpty() -> vm.toast("Dodaj przynajmniej jedno ćwiczenie.")
                plan -> vm.savePlan(workout)
                workout.checked == 0 -> vm.toast("Zaznacz przynajmniej jedną ukończoną serię.")
                else -> finish = true
            }
        }
    }
    if (outline) Popup("Lista ćwiczeń", { outline = false }) {
        workout.blocks.forEachIndexed { index, block ->
            ExerciseRow(vm.data.exercise(block.exercise), if (plan) block.sets.size.sets()
                else "${block.completed().size} / ${block.sets.size} serii") {
                outline = false
                jump(index)
            }
        }
        Action("Dodaj ćwiczenia", Modifier.fillMaxWidth(), Icons.Rounded.Add) {
            outline = false
            vm.open(Page.Pick())
        }
    }
    if (live) LiveHeader(vm, workout)
    LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 44.dp),
        verticalArrangement = gap) {
        if (plan) item {
            Panel {
                Input(workout.name, "Nazwa planu") { vm.update(workout.copy(name = it)) }
                Spacer(Modifier.height(9.dp))
                Input(workout.folder, "Folder (opcjonalnie)", icon = Icons.Rounded.FolderOpen) { vm.update(workout.copy(folder = it)) }
                Spacer(Modifier.height(9.dp))
                Input(workout.note, "Notatka do planu", multi = true) { vm.update(workout.copy(note = it)) }
            }
        } else item {
            Column(Modifier.padding(horizontal = 6.dp)) {
                Heading(workout.name.ifBlank { "Trening dowolny" }, size = 21)
                if (workout.note.isNotBlank()) Hint(workout.note)
            }
        }
        if (workout.blocks.isEmpty()) item {
            Empty(Icons.Rounded.FitnessCenter, "Wybierz ćwiczenia",
                if (plan) "Dodaj serie i wpisz cele. Ciężar możesz uzupełnić podczas treningu."
                else "Dodaj ćwiczenie, uzupełnij wynik i zaznacz wykonaną serię.")
        }
        itemsIndexed(workout.blocks, key = { _, b -> b.key }) { index, block ->
            BlockCard(vm, workout, index, block, ::jump)
        }
        item {
            Action("Dodaj ćwiczenia", Modifier.fillMaxWidth(), Icons.Rounded.Add, secondary = workout.blocks.isNotEmpty()) {
                vm.open(Page.Pick())
            }
            if (live) Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                Link("Odrzuć trening", Icons.Rounded.DeleteOutline, Danger) { discard = true }
            }
        }
    }
    if (finish) FinishPopup(vm, workout) { finish = false }
    if (discard) Confirm("Odrzucić trening?", "Wykonane serie i notatki z tej sesji zostaną usunięte.",
        "Odrzuć trening", { discard = false }) {
        vm.root(Tab.HOME)
        vm.change { it.copy(active = null) }
    }
}

@Composable
private fun LiveHeader(vm: Journal, w: Workout) {
    val now = nowTick()
    val paused = w.runningSince == null
    Column(Modifier.fillMaxWidth().background(Surface1).padding(14.dp, 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTap(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                if (paused) "Wznów" else "Wstrzymaj", Lime, Lime.copy(.11f), 39, 21) {
                vm.update(w.togglePause(timestamp()))
            }
            Spacer(Modifier.width(10.dp))
            val metric = remember(w, vm.data.settings.warmups) { vm.data.workoutMetric(w, rounded = true) }
            StatRow((if (paused) "Pauza" else "Czas") to w.elapsed(now).clock(),
                metric.title to metric.value, "Serie" to "${w.checked} / ${w.total}")
        }
        if (w.total > 0) LinearProgressIndicator(progress = { w.checked.toFloat() / w.total },
            modifier = Modifier.fillMaxWidth().padding(top = 9.dp), trackColor = Line)
        if (w.restUntil > 0) {
            val left = ((w.restUntil - maxOf(timestamp(), now) + 999) / 1000).toInt().coerceAtLeast(0)
            HorizontalDivider(Modifier.padding(top = 8.dp), color = Line)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Symbol(Icons.Rounded.Timer, "Przerwa", Lime, 19)
                Label(left.clock(), Modifier.weight(1f).padding(start = 5.dp), 19, Lime, FontWeight.Bold)
                Link("−15 s", color = Paper) { vm.update(w.copy(restUntil = w.restUntil - 15000)) }
                Link("+15 s", color = Paper) { vm.update(w.copy(restUntil = w.restUntil + 15000)) }
                Link("Pomiń") { vm.update(w.copy(restUntil = 0)) }
            }
        }
    }
}

@Composable
private fun BlockCard(vm: Journal, w: Workout, i: Int, block: Block, jump: (Int) -> Unit) {
    val book = vm.data
    val ex = book.exercise(block.exercise)
    val kind = ex.kind
    val live = vm.mode == Mode.LIVE
    val plan = vm.mode == Mode.PLAN
    val before = if (plan) Long.MAX_VALUE else w.started
    val occurrence = w.blocks.take(i).count { it.exercise == ex.id }
    val pastBlock = remember(book.history, before, ex.id, occurrence) {
        book.previous(ex.id, before, occurrence)
    }
    val previous = block.alignedWith(pastBlock)
    var popup by remember { mutableStateOf("") }
    var index by remember { mutableIntStateOf(0) }
    val rest = block.rest ?: book.settings.rest
    fun modify(new: Block) = vm.update(w.update(i, new))
    fun set(j: Int, value: Entry) = modify(block.copy(sets = block.sets.replacing(j, value)))
    val focus = LocalFocusManager.current
    fun toggle(j: Int, s: Entry) {
        focus.clearFocus()
        if (!s.valid(kind)) {
            vm.toast(when (kind) {
                Kind.LOAD -> "Wpisz ciężar i liczbę powtórzeń."
                Kind.REPS -> "Wpisz liczbę powtórzeń."
                Kind.TIME -> "Wpisz czas w sekundach."
                Kind.CARDIO -> "Wpisz dystans w kilometrach i czas w sekundach."
            })
            return
        }
        val completed = !s.done
        val changed = w.toggleSet(i, j, kind, rest, timestamp(), live)
        vm.update(changed)
        if (live && completed) {
            changed.nextInSuperset(i)?.let(jump)
            val old = book.records(w, ex.id)
            if (book.records(changed, ex.id).any { it !in old }) vm.toast("Nowy rekord!  ·  ${ex.name}")
        }
    }
    Panel(pad = 11) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clickable { popup = "demo" }.semantics { contentDescription = "Pokaż ćwiczenie" }) {
                Anatomy(setOf(ex.muscle), Modifier.size(43.dp))
            }
            Column(Modifier.weight(1f).clickable { vm.open(Page.ExerciseInfo(ex.id)) }.padding(horizontal = 9.dp)) {
                Label(ex.name, size = 16, weight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Hint(ex.gear.title)
                    if (block.sets.all { it.done }) Symbol(Icons.Rounded.CheckCircle, "Ukończono", Lime, 16)
                }
            }
            if (pastBlock != null) IconTap(Icons.Rounded.History, "Ostatnie wyniki · ${ex.name}", Muted, size = 39, iconSize = 21) {
                popup = "recent"
            }
            IconTap(Icons.Rounded.MoreHoriz, "Opcje ćwiczenia", size = 39) { popup = "options" }
        }
        if (block.note.isNotBlank()) Hint(block.note, Modifier.padding(top = 8.dp))
        if (live) ExerciseTarget(vm, ex, w)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Link(if (rest == 0) "Bez przerwy" else rest.clock(), Icons.Rounded.Timer) { popup = "rest" }
            Spacer(Modifier.weight(1f))
            if (kind == Kind.LOAD || kind == Kind.REPS || plan) {
                Link("Serie", Icons.Rounded.Tune, Paper) { popup = "batch" }
            }
            if (live && (kind == Kind.TIME || kind == Kind.CARDIO) && block.sets.any { !it.done }) {
                Link("Stoper", Icons.Rounded.PlayArrow) { index = block.sets.indexOfFirst { !it.done }; popup = "timer" }
            }
            if (ex.gear == Gear.BAR) IconTap(Icons.Rounded.Calculate, "Kalkulator talerzy", Muted, size = 38, iconSize = 21) { popup = "plates" }
            IconTap(Icons.Rounded.EditNote, "Notatka", Muted, size = 38) { popup = "note" }
        }
        val dual = kind == Kind.LOAD || kind == Kind.CARDIO
        val rpe = !plan && book.settings.rpe
        Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            TableLabel("Seria", Modifier.width(37.dp))
            if (!plan) TableLabel("Ostatnio", Modifier.weight(1.25f))
            if (dual) TableLabel(if (kind == Kind.LOAD) "kg" else "km", Modifier.weight(1f))
            TableLabel(if (kind in listOf(Kind.TIME, Kind.CARDIO)) "Sek." else "Powt.", Modifier.weight(1f))
            if (rpe) TableLabel("RPE", Modifier.width(36.dp))
            if (!plan) Box(Modifier.width(39.dp), contentAlignment = Alignment.Center) { Symbol(Icons.Rounded.Check, color = Muted, size = 17) }
        }
        block.sets.forEachIndexed { j, s ->
            val past = previous.getOrNull(j)
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
                .background(if (s.done) Lime.copy(.12f) else Color.Transparent),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(37.dp, 43.dp).clickable { index = j; popup = "set" }
                    .semantics { contentDescription = "Opcje serii ${j+1}" }, contentAlignment = Alignment.Center) {
                    Label(s.type.tag.ifEmpty { (j + 1).toString() }, size = 15,
                        color = if (s.type == SetType.NORMAL) Paper else Amber, weight = FontWeight.Bold)
                }
                if (!plan) Box(Modifier.weight(1.25f).heightIn(min = 40.dp).clickable(past != null && !s.done) {
                    if (past != null) set(j, s.copy(weight = past.weight, reps = past.reps))
                }, contentAlignment = Alignment.Center) {
                    Label(past?.summary(kind, false)?.replace(" kg","") ?: "–", size = 11, color = Muted, align = TextAlign.Center)
                }
                if (dual) NumberCell(s.weight, "Obciążenie ${j+1}", true, s.done, Modifier.weight(1f)) {
                    set(j, s.copy(weight = it))
                }
                NumberCell(s.reps, "Wynik ${j+1}", false, s.done, Modifier.weight(1f)) { set(j, s.copy(reps = it)) }
                if (rpe) Box(Modifier.size(36.dp, 40.dp).clip(FieldShape).clickable { index = j; popup = "rpe" }
                    .semantics { contentDescription = "RPE serii ${j+1}" }, contentAlignment = Alignment.Center) {
                    Label(s.rpe.ifEmpty { "–" }, size = 14, color = Muted)
                }
                if (!plan) Box(Modifier.size(39.dp, 42.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (s.done) Lime else Line).clickable { toggle(j, s) }, contentAlignment = Alignment.Center) {
                    Symbol(Icons.Rounded.Check, if (s.done) "Cofnij serię ${j+1}" else "Zalicz serię ${j+1}",
                        if (s.done) Ink else Muted, 20)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 7.dp).background(Surface2, FieldShape).clip(FieldShape)
            .clickable {
                val fresh = block.sets.last().copy(done = false, type = SetType.NORMAL, rpe = "")
                modify(block.copy(sets = block.sets + fresh))
            }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Label("+  Dodaj serię", size = 14, weight = FontWeight.SemiBold)
        }
        if (block.linkNext) Label("↓  Superseria", Modifier.padding(top = 10.dp), 13, Lime, FontWeight.Bold)
    }
    fun close() { popup = "" }
    when (popup) {
        "recent" -> RecentResults(book, ex, block, before, occurrence, ::close) {
            modify(it)
            close()
        }
        "demo" -> Popup(ex.name, ::close) {
            Movement(ex)
            Label(ex.tip.ifBlank { ex.kind.title })
        }
        "batch" -> BatchSets(block, kind, ::close) { modify(it); close() }
        "options" -> Popup(ex.name, ::close) {
            if (ex.id in builtIns) ItemRow(Icons.Rounded.Visibility, "Pokaż ćwiczenie") { popup = "demo" }
            ItemRow(Icons.Rounded.TrackChanges, if (book.goals.any { it.exercise == ex.id }) "Edytuj cel" else "Ustaw cel") { popup = "goal" }
            ItemRow(Icons.Rounded.Tune, "Ustaw serie") { popup = "batch" }
            if (i < w.blocks.lastIndex) ItemRow(Icons.Rounded.Link, if (block.linkNext) "Rozłącz superserię" else "Połącz z następnym ćwiczeniem",
                "Superseria bez przerwy między ćwiczeniami") { modify(block.copy(linkNext = !block.linkNext)); close() }
            fun move(to: Int) {
                vm.update(w.moved(i, to))
                close()
            }
            if (kind == Kind.LOAD) ItemRow(Icons.Rounded.Whatshot, "Dodaj serie rozgrzewkowe") { popup = "warmup" }
            if (i > 0) ItemRow(Icons.Rounded.ArrowUpward, "Przesuń wyżej") { move(i - 1) }
            if (i < w.blocks.lastIndex) ItemRow(Icons.Rounded.ArrowDownward, "Przesuń niżej") { move(i + 1) }
            ItemRow(Icons.Rounded.SwapHoriz, "Zamień ćwiczenie") {
                if (block.completed().isNotEmpty()) popup = "replace" else { close(); vm.open(Page.Pick(i)) }
            }
            ItemRow(Icons.Rounded.DeleteOutline, "Usuń ćwiczenie", color = Danger) { popup = "remove" }
        }
        "goal" -> GoalDialog(vm, ex, ::close)
        "remove", "replace" -> Confirm(if (popup == "remove") "Usunąć ćwiczenie?" else "Zamienić ćwiczenie?",
            if (popup == "replace" && live) "Zaliczone serie zostaną przy tym ćwiczeniu. Pozostałe przeniesiemy do zamiennika bez kopiowania ciężaru."
            else "Wszystkie serie tego ćwiczenia zostaną usunięte po zatwierdzeniu.",
            if (popup == "remove") "Usuń" else "Wybierz zamiennik", ::close) {
            if (popup == "replace") vm.open(Page.Pick(i))
            else vm.update(w.copy(blocks = w.blocks.mapIndexedNotNull { pos, b -> when (pos) {
                i -> null
                i - 1 -> b.copy(linkNext = false)
                else -> b
            } }))
            close()
        }
        "set" -> Popup("Seria ${index + 1}", ::close) {
            val current = block.sets[index]
            SetType.entries.forEach { type ->
                ItemRow(Icons.Rounded.Layers, type.title, color = if (current.type == type) Lime else Paper) {
                    set(index, current.copy(type = type)); close()
                }
            }
            if (block.sets.size > 1) ItemRow(Icons.Rounded.DeleteOutline, "Usuń serię", color = Danger) {
                modify(block.copy(sets = block.sets.filterIndexed { pos, _ -> pos != index })); close()
            }
        }
        "note" -> {
            var text by remember { mutableStateOf(block.note) }
            Popup("Notatka", ::close) {
                Input(text, "Wpisz notatkę do ćwiczenia", multi = true) { text = it }
                Action("Zapisz", modifier = Modifier.fillMaxWidth()) { modify(block.copy(note = text)); close() }
            }
        }
        "timer" -> Stopwatch(index, ::close) { seconds ->
            set(index, block.sets[index].copy(reps = seconds.toString()))
            close()
        }
        "warmup" -> WarmUpDialog(block.sets.firstOrNull { it.type == SetType.NORMAL }?.weight.orEmpty(), ::close) { warm ->
            modify(block.copy(sets = warm + block.sets))
            close()
        }
        "rest" -> RestSelector(rest, ::close) { modify(block.copy(rest = it)); close() }
        "plates" -> PlateDialog(block.sets.firstOrNull { !it.done }?.weight.orEmpty(), ::close)
        "rpe" -> Popup("RPE · Seria ${index + 1}", ::close) {
            Hint("Oceń trudność serii. 8 oznacza zapas około 2 powtórzeń, a 10 oznacza maksymalny wysiłek.")
            fun select(v: String) { set(index, block.sets[index].copy(rpe = v)); close() }
            listOf(listOf("6", "6,5", "7"), listOf("7,5", "8", "8,5"), listOf("9", "9,5", "10")).forEach { group ->
                Row(horizontalArrangement = gap) { group.forEach { v ->
                    Action(v, modifier = Modifier.weight(1f), secondary = block.sets[index].rpe != v) { select(v) }
                } }
            }
            Link("Usuń ocenę") { select("") }
        }
    }
}

@Composable
private fun TableLabel(text: String, modifier: Modifier) =
    Label(text, modifier, 11, Muted, FontWeight.Medium, align = TextAlign.Center)

@Composable
private fun NumberCell(value: String, title: String, decimal: Boolean, done: Boolean, modifier: Modifier, change: (String) -> Unit) {
    BasicTextField(value, { v ->
        val pattern = if (decimal) "[0-9]{0,5}([.,][0-9]{0,2})?" else "[0-9]{0,6}"
        if (v.matches(Regex(pattern))) change(v.replace('.', ','))
    }, modifier.height(40.dp).clip(RoundedCornerShape(9.dp)).background(if (done) Color.Transparent else Surface2)
        .semantics { contentDescription = title },
        enabled = !done, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        textStyle = TextStyle(color = Paper, fontSize = (if (value.length > 4) 13 else 16).sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(Lime), decorationBox = { field ->
            Box(contentAlignment = Alignment.Center) {
                if (value.isBlank()) Label("–", color = Muted)
                field()
            }
        })
}
