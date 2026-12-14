package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import java.time.*
import kotlin.math.roundToInt

fun nearestPoint(x: Float, width: Int, count: Int): Int {
    require(count > 0)
    if (count == 1 || width <= 0) return 0
    return ((x / width).coerceIn(0f, 1f) * (count - 1)).roundToInt()
}

@Composable
fun Trend(points: List<Pair<String, Double>>, unit: String) {
    if (points.isEmpty()) return
    val low = points.minOf { it.second }
    val high = points.maxOf { it.second }
    var selected by remember(points, unit) { mutableIntStateOf(points.lastIndex) }
    val (day, value) = points[selected]
    val result = "${value.label()} $unit"
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(result, size = 23, color = Lime, weight = FontWeight.Bold)
            if (points.size > 1) Hint(day)
        }
        if (points.size > 1) {
            IconTap(Icons.Rounded.ChevronLeft, "Poprzedni wynik", if (selected == 0) Muted else Paper, Surface2, 39) {
                selected = (selected - 1).coerceAtLeast(0)
            }
            Spacer(Modifier.width(7.dp))
            IconTap(Icons.Rounded.ChevronRight, "Następny wynik", if (selected == points.lastIndex) Muted else Paper, Surface2, 39) {
                selected = (selected + 1).coerceAtMost(points.lastIndex)
            }
        }
    }
    Canvas(Modifier.fillMaxWidth().height(116.dp).padding(6.dp, 12.dp)
        .semantics {
            contentDescription = "Wykres · $day · $result"
            if (points.size > 1) {
                progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..points.lastIndex.toFloat(), points.size-2)
                setProgress { at ->
                    selected = at.roundToInt().coerceIn(points.indices)
                    true
                }
            }
        }
        .pointerInput(points) { detectTapGestures { selected = nearestPoint(it.x, size.width, points.size) } }
        .pointerInput(points) {
            detectHorizontalDragGestures { change, _ ->
                selected = nearestPoint(change.position.x, size.width, points.size)
            }
        }) {
        repeat(4) { n ->
            val y = size.height * n / 3
            drawLine(Line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        val coords = points.mapIndexed { i, point ->
            val x = if (points.size == 1) size.width/2 else size.width * i / points.lastIndex
            val y = if (low == high) size.height/2 else (size.height * (high - point.second) / (high-low)).toFloat()
            Offset(x,y)
        }
        val line = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            coords.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(line, Lime, style = Stroke(2.4.dp.toPx(), join = StrokeJoin.Round))
        line.lineTo(size.width, size.height)
        line.lineTo(0f, size.height)
        line.close()
        if (points.size > 1) drawPath(line, Brush.verticalGradient(listOf(Lime.copy(.24f), Lime.copy(0f))))
        if (points.size <= 25) coords.forEach { drawCircle(Lime, 3.dp.toPx(), it) }
        val spot = coords[selected]
        if (points.size > 1) drawLine(Lime.copy(.55f), Offset(spot.x,0f), Offset(spot.x,size.height),
            1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
        drawCircle(Surface1, 7.dp.toPx(), spot)
        drawCircle(Lime, 5.dp.toPx(), spot)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        if (points.size == 1) Hint(day) else {
            Hint("Min. ${low.label()}")
            Hint("${selected+1} / ${points.size}")
            Hint("Maks. ${high.label()}")
        }
    }
}

@Composable
fun Statistics(vm: Journal) {
    val book = vm.data
    val today = currentTrainingDate()
    val filters = listOf("7 dni", "30 dni", "90 dni", "Całość")
    var range by rememberSaveable { mutableIntStateOf(1) }
    val start = listOf(7L,30L,90L).getOrNull(range)?.let { today.minusDays(it-1) }
    val sessions = remember(book.history, start, today) {
        book.history.filter {
            val date = it.trainingDay()
            date <= today && (start == null || date >= start)
        }
    }
    val sets = sessions.setCounts(book.settings.warmups)
    val monday = today.monday()
    val weeks = (7 downTo 0).map { monday.minusWeeks(it.toLong()) }
    val frequency = book.history.map { it.trainingDay() }.filter { it <= today }.groupingBy { it.monday() }.eachCount()
    val goal = book.settings.goal
    val current = frequency[monday] ?: 0
    val lastWeek = book.history.during(monday.minusWeeks(1),today.minusDays(6))
    fun byMuscle(workouts: List<Workout>) = workouts.setCounts(false).entries
        .filter { book.exercise(it.key).kind != Kind.CARDIO }
        .groupBy { book.exercise(it.key).muscle }.mapValues { (_, rows) -> rows.sumOf { it.value } }
    val muscles = byMuscle(book.history.during(monday,today.plusDays(1)))
    val older = byMuscle(lastWeek)
    val ids = sets.keys.toList()
    var choice by rememberSaveable { mutableStateOf("") }
    var choose by remember { mutableStateOf(false) }
    val selected = choice.takeIf { it in ids } ?: ids.firstOrNull()
    if (choose) Popup("Wybierz ćwiczenie", { choose = false }) {
        var query by remember { mutableStateOf("") }
        Input(query, "Szukaj w historii") { query = it }
        ids.map { book.exercise(it) }.searchExercises(query).forEach { ex ->
            ExerciseRow(ex) { choice = ex.id; choose = false }
        }
    }
    Top("Postępy") { IconTap(Icons.Rounded.Settings, "Ustawienia") { vm.open(Page.Settings) } }
    LazyColumn(contentPadding = Outer, verticalArrangement = gap) {
        item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tiny("Ten tydzień", Modifier.weight(1f), Lime)
                    Symbol(Icons.Rounded.LocalFireDepartment, color = Amber, size = 17)
                    val run = book.history.streak(today)
                    Hint(run.count("tydzień","tygodnie","tygodni") + " z rzędu")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("$current / $goal", Modifier.weight(1f), 32, weight = FontWeight.Bold)
                    Link(if (current >= goal) "Cel osiągnięty" else "Zmień cel", Icons.Rounded.TrackChanges) {
                        vm.open(Page.Settings)
                    }
                }
                val max = maxOf(goal, frequency.values.maxOrNull() ?: 0)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    weeks.forEach { week ->
                        val count = frequency[week] ?: 0
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Label(count.toString(), size = 12, color = if (week == monday) Lime else Paper)
                            Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(54.dp).background(Surface2, FieldShape),
                                contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.fillMaxWidth().fillMaxHeight(count.toFloat()/max)
                                    .background(if (week == monday) Lime else Color(0xFF849D6A), FieldShape))
                            }
                            Label(week.label("dd.MM"), size = 10, color = Muted)
                        }
                    }
                }
                Hint("Liczba treningów w tygodniu od poniedziałku", Modifier.padding(top = 8.dp))
            }
        }
        item { WrappedCard(vm, today) }
        item { GoalOverview(vm) }
        item {
            Panel(pad = 10) {
                val last = book.measurements.firstNotNullOfOrNull { it.values[Measure.WEIGHT] }
                ItemRow(Icons.Rounded.Straighten, "Pomiary ciała",
                    last?.let { "Ostatnia masa ciała  ·  ${it.label()} kg" } ?: "Masa ciała, obwody i tkanka tłuszczowa") {
                    vm.open(Page.Measurements)
                }
            }
        }
        if (muscles.isNotEmpty() || older.isNotEmpty()) item {
            Panel {
                Heading("Serie robocze w tym tygodniu", size = 19)
                Hint("Główna partia · od poniedziałku do dziś i te same dni tydzień temu")
                val all = (muscles.keys + older.keys).sortedByDescending { muscles[it] ?: 0 }
                val maximum = maxOf(muscles.values.maxOrNull() ?: 0, older.values.maxOrNull() ?: 0, 1)
                all.forEach { m ->
                    val n = muscles[m] ?: 0
                    val prev = older[m] ?: 0
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label(m.title, Modifier.weight(1f), 14)
                        Label("$n", weight = FontWeight.Bold)
                        Hint("   poprzednio $prev")
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp).background(Line,CircleShape)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(n.toFloat()/maximum).background(Lime,CircleShape))
                    }
                }
            }
        }
        item { Heading("Wyniki w czasie", size = 21) }
        item { Options(filters, filters[range]) { range = filters.indexOf(it) } }
        if (sessions.isEmpty()) item {
            Empty(Icons.Rounded.Insights, "Brak sesji w tym okresie", "Wybierz dłuższy okres lub zapisz pierwszy trening.")
        } else {
            if (selected != null) item {
                val exercise = book.exercise(selected)
                val history = remember(selected, sessions) { sessions.performances(selected) }
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tiny("Porównaj sesje", Modifier.weight(1f), Lime)
                        Link("Wybierz", Icons.Rounded.SwapHoriz) { choose = true }
                    }
                    ExerciseRow(exercise, "${history.size.sessions()} · serie robocze") { vm.open(Page.ExerciseInfo(selected)) }
                    if (history.size >= 2) {
                        val change = compareResults(exercise.kind,history[1].second,history[0].second)
                        if (change != null) {
                            Heading(change.change, size = 19)
                            Hint("${history[1].first.label("dd.MM")}   ${change.previous.summary(exercise.kind)}")
                            Hint("${history[0].first.label("dd.MM")}   ${change.latest.summary(exercise.kind)}")
                        } else Hint("Ostatnie dwie sesje mają różne parametry. Sprawdź szczegóły w historii ćwiczenia.")
                    } else Hint("Porównanie pojawi się po dwóch treningach z tym ćwiczeniem.")
                    if (history.isNotEmpty()) {
                        val metrics = history.first().second.bests(exercise.kind)
                        var metric by remember(selected) { mutableIntStateOf(0) }
                        Spacer(Modifier.height(12.dp))
                        Options(metrics.map { it.name }, metrics[metric].name) { name -> metric = metrics.indexOfFirst { it.name == name } }
                        Trend(history.asReversed().map { (date, rows) ->
                            date.label("d MMM yyyy") to rows.bests(exercise.kind)[metric].value
                        }, metrics[metric].unit)
                    }
                }
            }
            item {
                Panel {
                    StatRow("Treningi" to sessions.size.toString(),"Serie" to sets.values.sum().toString(),
                        "Czas" to sessions.sumOf { it.seconds.toLong() }.duration())
                    Rule()
                    Hint("Łączna objętość z obciążeniem")
                    Heading("${sessions.sumOf { book.volume(it) }.label()} kg")
                    if (sessions.any { book.volume(it) > 0 }) {
                        Heading("Objętość na trening", Modifier.padding(top = 14.dp), 19)
                        Trend(sessions.asReversed().map { it.trainingDay().label("d MMM yyyy") to book.volume(it) }, "kg")
                    }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = gap) {
                        val trained = byMuscle(sessions).keys
                        Anatomy(trained, Modifier.height(140.dp).weight(1f), full = true, rear = false)
                        Anatomy(trained, Modifier.height(140.dp).weight(1f), full = true, rear = true)
                    }
                }
            }
            item { Heading("Wyniki ćwiczeń", size = 20) }
            items(sets.entries.sortedByDescending { it.value }) { (id, count) ->
                ExerciseRow(book.exercise(id), count.sets()) { vm.open(Page.ExerciseInfo(id)) }
            }
        }
    }
}

@Composable
fun Measurements(vm: Journal) {
    var metric by rememberSaveable { mutableStateOf(Measure.WEIGHT) }
    var add by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf<Measurement?>(null) }
    val items = vm.data.measurements
    Top("Pomiary ciała", vm::back) { Link("Dodaj", Icons.Rounded.Add) { add = true } }
    LazyColumn(contentPadding = Outer, verticalArrangement = gap) {
        item {
            Options(Measure.entries.map { it.title }, metric.title) { name -> metric = Measure.entries.first { it.title == name } }
        }
        val points = items.asReversed().mapNotNull { m -> m.values[metric]?.let { m.date.day().label("d MMM yyyy") to it } }
        if (points.isNotEmpty()) item { Panel { Tiny(metric.title); Trend(points, metric.unit) } }
        else item { Hint("Brak pomiarów dla tej kategorii.") }
        if (items.isEmpty()) item {
            Empty(Icons.Rounded.Straighten, "Pierwszy pomiar", "Wybierz datę i zapisz dowolny zestaw pomiarów.") {
                Action("Dodaj pomiar") { add = true }
            }
        }
        items(items, key = { it.id }) { m ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading(m.date.day().label("d MMMM yyyy"), Modifier.weight(1f), 18)
                    IconTap(Icons.Rounded.DeleteOutline, "Usuń pomiar", Muted, iconSize = 19) { remove = m }
                }
                m.values.forEach { (key, value) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Label(key.title, color = Muted)
                        Label("${value.label()} ${key.unit}")
                    }
                }
            }
        }
    }
    if (add) {
        val fields = remember { mutableStateMapOf<Measure, String>() }
        var date by remember { mutableLongStateOf(timestamp()) }
        Popup("Nowy pomiar", { add = false }) {
            DateLink(date) { date = it }
            Measure.entries.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    Label(item.title, Modifier.weight(1f))
                    Input(fields[item].orEmpty(), item.unit, Modifier.width(110.dp), number = true) { fields[item] = it }
                }
            }
            val values = fields.filterValues { it.isNotBlank() }.mapValues { it.value.decimal() }
            val valid = values.all { (key, value) -> value > 0 && value <= if (key == Measure.FAT) 100 else 1000 }
            if (!valid) Hint("Wpisz wartości dodatnie. Procent tkanki tłuszczowej nie może przekraczać 100.")
            Action("Zapisz pomiar", modifier = Modifier.fillMaxWidth(), enabled = valid && values.isNotEmpty()) {
                vm.change { it.copy(measurements = (listOf(Measurement(date, values)) + it.measurements).sortedByDescending { m -> m.date }) }
                if (metric !in values) metric = values.keys.first()
                add = false
            }
        }
    }
    remove?.let { item ->
        Confirm("Usunąć pomiar?", "Usuniesz wszystkie wartości z tego wpisu.", "Usuń pomiar", { remove = null }) {
            vm.change { it.copy(measurements = it.measurements - item) }; remove = null
        }
    }
}
