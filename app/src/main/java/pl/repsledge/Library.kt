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
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

@Composable
fun Library(vm: Journal, picker: Page.Pick?) {
    val book = vm.data
    val original = picker?.replace?.let { vm.editing?.blocks?.getOrNull(it)?.let { b -> book.exercise(b.exercise) } }
    var search by rememberSaveable { mutableStateOf("") }
    var muscle by rememberSaveable { mutableStateOf(original?.muscle) }
    var gear by rememberSaveable { mutableStateOf<Gear?>(null) }
    var mine by rememberSaveable { mutableStateOf(false) }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var popup by remember { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
    var preview by remember { mutableStateOf<Exercise?>(null) }
    var goalFor by rememberSaveable { mutableStateOf<String?>(null) }
    goalFor?.let { id ->
        GoalDialog(vm, book.exercise(id), { goalFor = null }, vm::back)
    }
    preview?.let { movement ->
        Popup(movement.name, { preview = null }) {
            Movement(movement)
            Hint(movement.tip)
            Action(if (picker?.replace != null) "Zamień ćwiczenie" else if (movement.id in selected) "Odznacz" else "Wybierz ćwiczenie",
                Modifier.fillMaxWidth()) {
                preview = null
                if (picker?.replace != null) vm.addExercises(listOf(movement.id), picker.replace)
                else selected = if (movement.id in selected) selected - movement.id else selected + movement.id
            }
        }
    }
    val all = remember(book.custom, book.history, book.favorites, original) { book.exerciseList(original) }
    val filtered = remember(all, search, muscle, gear, mine, favorites, book.favorites) {
        all.filter { ex ->
            (muscle == null || ex.muscle == muscle) && (gear == null || ex.gear == gear) &&
                (!mine || ex.id !in builtIns) && (!favorites || ex.id in book.favorites)
        }.searchExercises(search)
    }
    Top(when { picker == null -> "Ćwiczenia"; picker.goal -> "Wybierz ćwiczenie"
        picker.replace != null -> "Zamień ćwiczenie"; else -> "Dodaj ćwiczenia" },
        if (picker == null) null else vm::back) {
        Link("Własne", Icons.Rounded.Add) { popup = "create" }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 17.dp)) {
        Input(search, "Szukaj ćwiczenia", icon = Icons.Rounded.Search) { search = it }
        Row(Modifier.padding(vertical = 12.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            IconTap(if (favorites) Icons.Rounded.Star else Icons.Rounded.StarOutline, "Ulubione",
                if (favorites) Ink else Amber, if (favorites) Amber else Surface2, 38, 21) { favorites = !favorites }
            Chip(muscle?.title ?: "Partia ▾", muscle != null) { popup = "muscle" }
            Chip(gear?.title ?: "Sprzęt ▾", gear != null) { popup = "gear" }
            Chip("Moje", mine) { mine = !mine }
        }
        Tiny((if (favorites) "Ulubione · " else "") + filtered.size.exercises(), Modifier.padding(bottom = 5.dp))
        val scroll = rememberSaveable(search, muscle, gear, mine, favorites, saver = LazyListState.Saver) { LazyListState() }
        LazyColumn(Modifier.weight(1f), state = scroll, contentPadding = PaddingValues(bottom = 16.dp)) {
            if (filtered.isEmpty()) item {
                val noStars = favorites && book.favorites.isEmpty()
                Empty(if (noStars) Icons.Rounded.StarOutline else Icons.Rounded.SearchOff,
                    if (noStars) "Brak ulubionych" else "Brak wyników",
                    if (noStars) "Dotknij gwiazdki przy ćwiczeniu w bibliotece, aby przypiąć je na początku listy."
                    else "Zmień filtry lub utwórz własne ćwiczenie.") {
                    Link("Wyczyść filtry") { muscle = null; gear = null; mine = false; favorites = false; search = "" }
                }
            }
            items(filtered, key = { it.id }) { ex ->
                val position = selected.indexOf(ex.id)
                val trailing: @Composable () -> Unit = if (picker == null || picker.goal) ({ FavoriteButton(vm, ex) }) else ({
                    if (ex.id in builtIns) IconTap(Icons.Rounded.Visibility, "Podgląd ${ex.name}", Muted) { preview = ex }
                    Box(Modifier.size(30.dp).background(if (position < 0) Surface2 else Lime, CircleShape),
                        contentAlignment = Alignment.Center) {
                        if (position < 0) Symbol(Icons.Rounded.Add, color = Muted, size = 18)
                        else Label((position + 1).toString(), size = 14, color = Ink, weight = FontWeight.Bold)
                    }
                })
                ExerciseRow(ex, trailing = trailing) {
                    if (picker == null) vm.open(Page.ExerciseInfo(ex.id))
                    else if (picker.goal) goalFor = ex.id
                    else if (picker.replace != null) vm.addExercises(listOf(ex.id), picker.replace)
                    else selected = if (position >= 0) selected - ex.id else selected + ex.id
                }
                HorizontalDivider(color = Line, thickness = .6.dp)
            }
        }
        if (picker != null && picker.replace == null && !picker.goal) {
            Action("Dodaj wybrane (${selected.size})", Modifier.fillMaxWidth().padding(vertical = 10.dp),
                Icons.Rounded.Add, enabled = selected.isNotEmpty()) {
                vm.addExercises(selected, null)
            }
        }
    }
    when (popup) {
        "muscle" -> Popup("Partia mięśni", { popup = "" }) {
            (listOf(null) + Muscle.entries).forEach { m ->
                Chip(m?.title ?: "Wszystkie", m == muscle) { muscle = m; popup = "" }
            }
        }
        "gear" -> Popup("Sprzęt", { popup = "" }) {
            (listOf(null) + Gear.entries).forEach { g ->
                Chip(g?.title ?: "Dowolny", g == gear) { gear = g; popup = "" }
            }
        }
        "create" -> CustomDialog(search, book.custom + builtIns.values, { popup = "" }) { new ->
            vm.change { it.copy(custom = listOf(new) + it.custom) }
            popup = ""
            if (picker?.replace != null) vm.addExercises(listOf(new.id), picker.replace)
            else if (picker?.goal == true) goalFor = new.id
            else {
                if (picker != null) selected = selected + new.id
                muscle = null; gear = null; favorites = false; search = new.name
            }
        }
    }
}

@Composable
private fun FavoriteButton(vm: Journal, ex: Exercise) {
    val favorite = ex.id in vm.data.favorites
    IconTap(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
        if (favorite) "Usuń z ulubionych · ${ex.name}" else "Dodaj do ulubionych · ${ex.name}",
        if (favorite) Amber else Muted, iconSize = 21) { vm.change { it.toggleFavorite(ex.id) } }
}

@Composable
private fun CustomDialog(initial: String, all: List<Exercise>, close: () -> Unit, create: (Exercise) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    var muscle by remember { mutableStateOf(Muscle.CHEST) }
    var gear by remember { mutableStateOf(Gear.BAR) }
    var kind by remember { mutableStateOf(Kind.LOAD) }
    var note by remember { mutableStateOf("") }
    val duplicate = all.hasExerciseName(name)
    Popup("Własne ćwiczenie", close) {
        Input(name, "Nazwa ćwiczenia") { name = it }
        if (duplicate) Label("Ta nazwa jest już w bibliotece.", color = Danger)
        Tiny("Partia mięśni")
        Options(Muscle.entries.map { it.title }, muscle.title) { muscle = Muscle.entries.first { m -> m.title == it } }
        Tiny("Sprzęt")
        Options(Gear.entries.map { it.title }, gear.title) { gear = Gear.entries.first { g -> g.title == it } }
        Tiny("Rodzaj pomiaru")
        Kind.entries.forEach { k ->
            Row(Modifier.fillMaxWidth().clip(FieldShape).clickable { kind = k },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                RadioButton(kind == k, null)
                Label(k.title, Modifier.padding(vertical = 5.dp))
            }
        }
        Input(note, "Opis (opcjonalnie)", multi = true) { note = it }
        Action("Utwórz ćwiczenie", modifier = Modifier.fillMaxWidth(), enabled = name.searchKey().isNotBlank() && !duplicate) {
            create(Exercise(uid(), name.trim(), muscle, gear, kind, note))
        }
    }
}

@Composable
fun ExerciseInfo(vm: Journal, ex: Exercise) {
    val book = vm.data
    val history = book.history.filter { w -> w.blocks.any { it.exercise == ex.id } }
    val best = history.entries(ex.id, book.settings.warmups).bests(ex.kind)
    var metric by remember { mutableIntStateOf(0) }
    Top("Ćwiczenie", vm::back) { FavoriteButton(vm, ex) }
    LazyColumn(contentPadding = Outer, verticalArrangement = gap) {
        item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    Anatomy(setOf(ex.muscle), Modifier.size(82.dp, 120.dp), full = true)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Heading(ex.name, size = 20)
                        Hint("${ex.muscle.title}  ·  ${ex.gear.title}")
                        Label(ex.kind.title, size = 13, color = Lime)
                    }
                }
                if (ex.id in builtIns) { Rule(); Movement(ex) }
                if (ex.tip.isNotBlank()) { Rule(); Label(ex.tip, size = 14) }
                ExerciseTarget(vm, ex)
                if (vm.draft == null) {
                    Spacer(Modifier.height(12.dp))
                    Action(if (book.active == null) "Rozpocznij z ćwiczeniem" else "Dodaj do treningu",
                        Modifier.fillMaxWidth(), Icons.Rounded.Add) {
                        if (book.active == null) vm.begin() else vm.live()
                        vm.addExercises(listOf(ex.id), null)
                    }
                }
            }
        }
        if (best.isNotEmpty()) item {
            Panel {
                Heading("Rekordy", size = 19)
                best.forEach { b ->
                    Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label(b.name, Modifier.weight(1f), color = Muted)
                        Label(b.text(), color = Lime, weight = FontWeight.Bold)
                    }
                }
                if (ex.kind == Kind.LOAD) Hint("Szac. 1RM według wzoru Epleya.", Modifier.padding(top = 10.dp))
                Rule()
                Options(best.map { it.name }, best[metric].name) { name -> metric = best.indexOfFirst { it.name == name } }
                val data = history.asReversed().mapNotNull { w ->
                    listOf(w).entries(ex.id, book.settings.warmups).bests(ex.kind).getOrNull(metric)
                        ?.let { w.trainingDay().label("d MMM yyyy") to it.value }
                }
                Trend(data, best[metric].unit)
            }
        }
        item { Heading("Historia ćwiczenia", size = 19) }
        if (history.isEmpty()) item { Hint("Tutaj zobaczysz swoje wyniki po zapisaniu treningu.") }
        items(history, key = { it.id }) { w ->
            Panel(click = { vm.open(Page.Session(w.id)) }) {
                Hint(w.trainingDay().label("d MMMM yyyy"))
                Heading(w.name, size = 18)
                Rule()
                listOf(w).entries(ex.id, true).forEach { Label(it.summary(ex.kind)) }
            }
        }
    }
}
