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
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import java.time.*



@Composable
fun Trend(points: List<Pair<String, Double>>, unit: String) {
    if (points.isEmpty()) return
    val low = points.minOf { it.second }
    val high = points.maxOf { it.second }
    val recent = points.last().second
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Label("${recent.label()} $unit", Modifier.weight(1f), 23, Lime, FontWeight.Bold)
        if (points.size > 1) Hint("Min. ${low.label()}  ·  Maks. ${high.label()}")
    }
    Canvas(Modifier.fillMaxWidth().height(116.dp).padding(5.dp, 12.dp)) {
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
        drawCircle(Lime, 5.dp.toPx(), coords.last())
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Hint(points.first().first)
        if (points.size > 1) Hint(points.last().first)
    }
}

@Composable
fun Statistics(vm: Journal) {
    val book = vm.data
    val today = LocalDate.now()
    val filters = listOf("7 dni", "30 dni", "90 dni", "Całość")
    var range by rememberSaveable { mutableIntStateOf(1) }
    val start = listOf(7L,30L,90L).getOrNull(range)?.let { today.minusDays(it-1) }
    val sessions = remember(book.history, start) { book.history.filter { start == null || it.started.day() >= start } }
    val sets = sessions.flatMap { it.blocks }.groupBy { it.exercise }.mapValues { (_, blocks) ->
        blocks.sumOf { it.completed(book.settings.warmups).size }
    }.filterValues { it > 0 }
    val muscles = sets.entries.groupBy { book.exercise(it.key).muscle }.mapValues { (_, items) -> items.sumOf { it.value } }
    Top("Postępy") { IconTap(Icons.Rounded.Settings, "Ustawienia") { vm.open(Page.Settings) } }
    LazyColumn(contentPadding = Outer, verticalArrangement = gap) {
        item { Options(filters, filters[range]) { range = filters.indexOf(it) } }
        item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Symbol(Icons.Rounded.LocalFireDepartment, color = Lime, size = 22)
                    val streak = book.history.streak(today)
                    Label("${streak.count("tydzień", "tygodnie", "tygodni")} z rzędu", weight = FontWeight.Bold)
                }
                Rule()
                StatRow("Treningi" to sessions.size.toString(),
                    "Serie" to sets.values.sum().toString(),
                    "Czas" to sessions.sumOf { it.seconds }.duration())
                Rule()
                Hint("Łączna objętość")
                Label("${sessions.sumOf { book.volume(it) }.label()} kg", size = 30, weight = FontWeight.Bold)
            }
        }
        item {
            Panel(pad = 10) {
                val last = book.measurements.firstNotNullOfOrNull { it.values[Measure.WEIGHT] }
                ItemRow(Icons.Rounded.Straighten, "Pomiary ciała",
                    last?.let { "Ostatnia masa ciała  ·  ${it.label()} kg" } ?: "Masa ciała, obwody i tkanka tłuszczowa") {
                    vm.open(Page.Measurements)
                }
            }
        }
        if (sessions.isEmpty()) item {
            Empty(Icons.Rounded.Insights, "Brak sesji w tym okresie", "Po treningu zobaczysz tu wykres objętości i liczbę serii na każdą partię.")
        } else {
            item {
                Panel {
                    Heading("Objętość na trening", size = 19)
                    Trend(sessions.asReversed().map { it.started.day().label("dd.MM") to book.volume(it) }, "kg")
                }
            }
            item {
                Panel {
                    Heading("Serie na partie mięśni", size = 19)
                    Hint("Liczymy główną partię każdego ćwiczenia.")
                    Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = gap) {
                        Anatomy(muscles.keys, Modifier.height(175.dp).weight(1f), full = true, rear = false)
                        Anatomy(muscles.keys, Modifier.height(175.dp).weight(1f), full = true, rear = true)
                    }
                    muscles.entries.sortedByDescending { it.value }.forEach { (m, count) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Label(m.title, size = 14)
                            Label(count.toString(), size = 14, weight = FontWeight.Bold)
                        }
                        Box(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 10.dp).height(5.dp).background(Line, CircleShape)) {
                            Box(Modifier.fillMaxWidth(count.toFloat()/muscles.values.max()).fillMaxHeight().background(Lime, CircleShape))
                        }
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
        val points = items.asReversed().mapNotNull { m -> m.values[metric]?.let { m.date.day().label("dd.MM") to it } }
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
