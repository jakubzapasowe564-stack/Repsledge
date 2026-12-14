package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.*
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext

@Composable
fun WrappedCard(vm: Journal, today: LocalDate) {
    val latest = remember(vm.data.history, today) {
        PeriodLength.HALF.periods(vm.data.history, today).getOrNull(1)
    }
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
                Label(latest?.let { PeriodLength.HALF.titleFor(it) }
                    ?: "Półrocze, rok i demo", size = 13, color = Ink)
            }
            IconTap(Icons.AutoMirrored.Rounded.ArrowForward, "Otwórz Wrapped", Lime, Ink, 38) { vm.open(Page.Wrapped) }
        }
    }
}

// Recheck immediately after returning to the app and at the next local midnight.
@Composable
fun currentTrainingDate(): LocalDate {
    val focused=LocalWindowInfo.current.isWindowFocused
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(focused) {
        while (focused) {
            val now=ZonedDateTime.now()
            today=now.toLocalDate()
            val midnight=today.plusDays(1).atStartOfDay(now.zone)
            delay(Duration.between(now,midnight).toMillis().coerceIn(1L,60_000L))
        }
    }
    return today
}

@Composable
fun Wrapped(vm: Journal) {
    val context=LocalContext.current
    val book=vm.data
    val today=currentTrainingDate()
    var length by rememberSaveable { mutableStateOf(PeriodLength.HALF) }
    val periods=remember(length,book.history,today) { length.periods(book.history,today) }
    var chosen by rememberSaveable(length) { mutableStateOf((periods.getOrNull(1) ?: periods.first()).toEpochDay()) }
    val selected=periods.indexOf(LocalDate.ofEpochDay(chosen)).coerceAtLeast(0)
    val start=periods[selected]
    val story=remember(book,start,length,today,vm.inDemo) { Story(book,start,length,today,demo=vm.inDemo) }
    val until=story.until
    var playing by rememberSaveable { mutableStateOf<String?>(null) }
    if(playing!=null && (playing=="demo" || story.sessions.isNotEmpty())) {
        val active=if(playing=="demo") remember(length) { sampleStory(length) } else story
        androidx.activity.compose.BackHandler { playing=null }
        key(active.demo,active.start,active.period,active.scenes) {
            StoryPlayer(active,vm) { playing=null }
        }
        return
    }
    Top("Repsledge Wrapped",vm::back)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Outer),verticalArrangement=gap) {
        Options(PeriodLength.entries.map { it.title },length.title) { label ->
            length=PeriodLength.entries.first { it.title==label }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            if(selected<periods.lastIndex) IconTap(Icons.Rounded.ChevronLeft,"Starsza relacja") { chosen=periods[selected+1].toEpochDay() }
            Label(story.title,Modifier.weight(1f),17,weight=FontWeight.Bold,align=TextAlign.Center)
            if(selected>0) IconTap(Icons.Rounded.ChevronRight,"Nowsza relacja") { chosen=periods[selected-1].toEpochDay() }
        }
        Box(Modifier.fillMaxWidth().clip(CardShape)) {
            Image(painterResource(R.drawable.strength),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Ink.copy(.22f),Ink.copy(.96f)))))
            Column(Modifier.padding(20.dp)) {
                Tiny(if(today<until)"Podgląd  /  finał ${until.label("d MMMM yyyy")}" else "Twoja relacja",color=Lime)
                Spacer(Modifier.height(62.dp))
                Text("REPSLEDGE",fontFamily=Display,fontSize=36.sp,lineHeight=36.sp,color=Paper)
                Text("WRAPPED",fontFamily=Display,fontSize=56.sp,lineHeight=56.sp,color=Lime)
                Spacer(Modifier.height(16.dp))
                if(story.sessions.isNotEmpty()) {
                    Action(if(today<until)"Obejrzyj podgląd" else "Odtwórz relację",Modifier.fillMaxWidth(),Icons.Rounded.PlayArrow) { playing="real" }
                } else Hint("Zapisz pierwszy trening, aby zobaczyć swoją relację. Demo możesz obejrzeć już teraz.")
            }
        }
        Action("Obejrzyj demo",Modifier.fillMaxWidth(),Icons.Rounded.Movie,secondary=story.sessions.isNotEmpty()) { playing="demo" }
        Hint(if(length==PeriodLength.YEAR) "Demo pokazuje przykładowy rok. Nie zmienia Twojego dziennika."
            else "Demo pokazuje przykładowe półrocze. Nie zmienia Twojego dziennika.")
        Hint("Relacje powstają z zapisanych treningów według daty rozpoczęcia. Półrocza zamykają się 1 lipca i 1 stycznia, a rok 1 stycznia.")
        var details by remember(start,length) { mutableStateOf(false) }
        if(story.sessions.isNotEmpty()) Link(if(details)"Ukryj wyniki" else "Pokaż wyniki bez relacji",
            if(details) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore) { details=!details }
        if(story.sessions.isNotEmpty() && details) {
            Panel {
                Heading("W liczbach",size=19)
                StatRow("Treningi" to story.sessions.size.toString(),"Serie" to story.sets.toString(),"Czas" to story.seconds.duration())
                Rule()
                StatRow("Aktywne dni" to story.days.size.toString(),"Objętość" to "${story.kg.label()} kg","Najdłuższy" to story.sessions.maxOf { it.seconds }.duration())
                story.change?.let { Hint("Treningi względem poprzedniego okresu  $it") }
                Rule()
                story.popular.forEach { (id,count) ->
                    ExerciseRow(book.exercise(id),count.sessions()) { vm.open(Page.ExerciseInfo(id)) }
                }
                Link("Udostępnij podsumowanie",Icons.Rounded.Share) {
                    val summary="Repsledge Wrapped · ${story.label}\n${story.description(Scene.FINAL)}\n${story.description(Scene.DAYS)}\n${story.description(Scene.BEST)}"
                    val send=android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT,summary)
                    context.startActivity(android.content.Intent.createChooser(send,"Udostępnij"))
                }
            }
            if(story.records.isNotEmpty()) Panel {
                Heading("Pobite rekordy",size=19)
                story.records.forEach { row ->
                    ExerciseRow(row.exercise,"${row.best.name} · ${row.best.text()}") { vm.open(Page.ExerciseInfo(row.exercise.id)) }
                }
            }
        }
    }
}
