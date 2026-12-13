package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.*

import android.content.Intent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext

@Composable
fun WrappedCard(vm: Journal, today: LocalDate) {
    val latest = vm.data.history.firstOrNull { it.started.day() < today.withDayOfMonth(1) }
    Box(Modifier.fillMaxWidth().clip(CardShape).background(Lime).clickable { vm.open(Page.Wrapped) }) {
        Canvas(Modifier.matchParentSize()) {
            repeat(5) { n ->
                val x = size.width * .66f + n * size.width * .09f
                drawLine(Ink.copy(.14f), Offset(x, size.height), Offset(x + 54.dp.toPx(), 0f), 13.dp.toPx())
            }
        }
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("REPSLEDGE WRAPPED", fontFamily = Display, fontSize = 25.sp, color = Ink)
                Label(latest?.let { "Ostatni raport  ·  ${it.started.day().monthName()}" }
                    ?: "Miesiąc, półrocze i rok", size = 13, color = Ink)
            }
            IconTap(Icons.AutoMirrored.Rounded.ArrowForward, "Otwórz Wrapped", Lime, Ink, 38) { vm.open(Page.Wrapped) }
        }
    }
}

@Composable
fun Wrapped(vm: Journal) {
    val book = vm.data
    val today = LocalDate.now()
    var length by rememberSaveable { mutableStateOf(PeriodLength.MONTH) }
    val periods = remember(length, book.history, today) { length.periods(book.history,today) }
    var selected by rememberSaveable(length) { mutableIntStateOf(if (periods.size > 1) 1 else 0) }
    val start = periods[selected.coerceIn(periods.indices)]
    val title = length.titleFor(start)
    val current = start == length.beginning(today)
    val end = if (current) today.plusDays(1) else start.plusMonths(length.months)
    val sessions = remember(book.history, start, end) { book.history.during(start,end) }
    val prior = book.history.during(start.minusMonths(length.months), start)
    val records = remember(book, sessions, start) { book.periodRecords(sessions,start) }
    val counts = sessions.setCounts(book.settings.warmups)
    val popular = sessions.flatMap { w -> w.blocks.map { it.exercise }.distinct() }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3)
    val activeDays = sessions.map { it.started.day() }.distinct().size
    val seconds = sessions.sumOf { it.seconds }
    val volume = sessions.sumOf { book.volume(it) }.label()
    val context = LocalContext.current
    Top("Repsledge Wrapped", vm::back) {
        if (sessions.isNotEmpty()) IconTap(Icons.Rounded.Share, "Udostępnij raport") {
            val text = buildString {
                appendLine("Repsledge Wrapped · $title" + if (current) " (w trakcie)" else "")
                appendLine("${sessions.size.sessions()} · ${seconds.duration()} · ${counts.values.sum().sets()}")
                appendLine("Aktywne dni · $activeDays")
                appendLine("Najczęściej · ${book.exercise(popular.first().key).name}")
                records.take(3).forEach { appendLine("${it.exercise.name} · ${it.best.name} · ${it.best.text()}") }
            }
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text), "Udostępnij Wrapped"))
        }
    }
    Column(Modifier.padding(Outer)) {
        Options(PeriodLength.entries.map { it.title }, length.title) { label ->
            length = PeriodLength.entries.first { it.title == label }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected < periods.lastIndex) IconTap(Icons.Rounded.ChevronLeft, "Starszy raport") { selected++ }
            Label(title, Modifier.weight(1f), 17, weight = FontWeight.Bold, align = TextAlign.Center)
            if (selected > 0) IconTap(Icons.Rounded.ChevronRight, "Nowszy raport") { selected-- }
        }
        key(start,length) {
            LazyColumn(verticalArrangement = gap) {
                if (sessions.isEmpty()) item {
                    Empty(Icons.Rounded.AutoAwesome, "Twój raport czeka na trening",
                        "Po pierwszej sesji zobaczysz podgląd. Raport zamknie się ${start.plusMonths(length.months).label("d MMMM yyyy")}.")
                } else {
                    item {
                        Box(Modifier.fillMaxWidth().clip(CardShape)) {
                            Image(painterResource(R.drawable.strength),null,Modifier.matchParentSize(),contentScale = ContentScale.Crop,
                                alignment = Alignment.CenterEnd)
                            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Ink.copy(.25f),Ink.copy(.96f)))))
                            Column(Modifier.padding(20.dp)) {
                                Tiny(if (current) "Podgląd · okres trwa" else "Podsumowanie", color = Lime)
                                Spacer(Modifier.height(30.dp))
                                Text(sessions.size.toString(), fontFamily = Display, fontSize = 86.sp, lineHeight = 86.sp, color = Lime)
                                Heading(sessions.size.sessions().substringAfter(" "), size = 23)
                                Spacer(Modifier.height(16.dp))
                                StatRow("Aktywne dni" to activeDays.toString(),"Czas" to seconds.duration(),"Serie" to counts.values.sum().toString())
                            }
                        }
                    }
                    item {
                        Panel {
                            Tiny("Najczęściej na treningu", color = Lime)
                            popular.forEach { (id,n) ->
                                ExerciseRow(book.exercise(id), n.sessions()) { vm.open(Page.ExerciseInfo(id)) }
                            }
                        }
                    }
                    if (records.isNotEmpty()) item {
                        Panel {
                            Heading("Pobite rekordy")
                            Hint("Porównanie z wcześniejszym rekordem lub pierwszą sesją nowego ćwiczenia.")
                            records.forEach { record ->
                                ExerciseRow(record.exercise, "${record.best.name} · ${record.best.text()}") {
                                    vm.open(Page.ExerciseInfo(record.exercise.id))
                                }
                            }
                        }
                    }
                    item {
                        Panel {
                            Heading("Bilans okresu")
                            Rule()
                            StatRow("Ćwiczenia" to counts.size.toString(),"Objętość" to "$volume kg",
                                "Najdłuższy trening" to sessions.maxOf { it.seconds }.duration())
                            if (!current && prior.isNotEmpty()) {
                                Rule()
                                Hint("Zmiana względem poprzedniego okresu")
                                StatRow("Treningi" to (sessions.size - prior.size).delta(),
                                    "Serie" to (counts.values.sum()-prior.setCounts(book.settings.warmups).values.sum()).delta())
                            }
                            if (current) Hint("Pełny raport od ${start.plusMonths(length.months).label("d MMMM yyyy")}.",
                                Modifier.padding(top = 12.dp))
                        }
                    }
                }
            }
        }
    }
}
