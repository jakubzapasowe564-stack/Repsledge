package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

import android.os.Bundle
import android.media.AudioManager
import android.media.ToneGenerator
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Repsledge() }
    }
}

@Composable
fun Repsledge(vm: Journal = viewModel()) {
    val context = LocalContext.current
    LaunchedEffect(vm) {
        for (msg in vm.messages) Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }
    val book = vm.visibleBook
    MaterialTheme(colorScheme = palette) {
        Box(Modifier.fillMaxSize().background(Ink).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            if (book == null) {
                if (vm.store.readError) Empty(Icons.Rounded.ErrorOutline, "Nie udało się odczytać dziennika",
                    "Zachowaliśmy plik na urządzeniu. Spróbuj wczytać dane ponownie.") {
                    Action("Spróbuj ponownie") { vm.store.reload() }
                    if (vm.store.hasPrevious) {
                        val scope = rememberCoroutineScope()
                        var recover by remember { mutableStateOf(false) }
                        Link("Wczytaj kopię sprzed importu", Icons.Rounded.Restore) { recover = true }
                        if (recover) Confirm("Wczytać poprzedni dziennik?",
                            "Lokalna kopia sprzed importu zastąpi nieczytelny dziennik.",
                            "Przywróć kopię", { recover = false }) {
                            recover = false
                            scope.launch {
                                runCatching { vm.store.previous() }.onSuccess { vm.store.write(it) }
                                    .onFailure { vm.toast("Nie udało się odczytać kopii.") }
                            }
                        }
                    }
                } else CircularProgressIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            val page = vm.navigation.lastOrNull()
            val active = book.active
            val view = LocalView.current
            val keepAwake = active != null && page == Page.Editor && vm.mode == Mode.LIVE && book.settings.keepAwake
            DisposableEffect(keepAwake) {
                view.keepScreenOn = keepAwake
                onDispose { view.keepScreenOn = false }
            }
            val rest = active?.restUntil ?: 0L
            LaunchedEffect(rest) {
                if (rest > 0) {
                    val wait = rest - timestamp()
                    delay(wait.coerceAtLeast(0))
                    if (vm.data.active?.restUntil == rest) {
                        vm.change { it.copy(active = it.active?.copy(restUntil = 0)) }
                        if (wait > 0 && timestamp() - rest < 4000) {
                            vm.toast("Koniec przerwy")
                            if (vm.data.settings.sound) {
                                val tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 65) }.getOrNull()
                                try { tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 300); delay(400) }
                                finally { tone?.release() }
                            }
                        }
                    }
                }
            }
            BackHandler(page != null || vm.tab != Tab.HOME) { vm.back() }
            val savedTabs = key(vm.inDemo, vm.restored) { rememberSaveableStateHolder() }
            Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                if (vm.inDemo) DemoBanner(vm)
                if (vm.store.writeError && !vm.inDemo) {
                    Link("Błąd zapisu. Ponów próbę", Icons.Rounded.Warning, Danger) { vm.store.write(vm.data) }
                }
                Column(Modifier.weight(1f)) {
                    when (page) {
                        null -> savedTabs.SaveableStateProvider(vm.tab.name) {
                            when (vm.tab) {
                                Tab.HOME -> Home(vm)
                                Tab.HISTORY -> key(vm.historyStart) { History(vm) }
                                Tab.LIBRARY -> Library(vm, null)
                                Tab.STATS -> Statistics(vm)
                            }
                        }
                        Page.Editor -> Editor(vm)
                        Page.Settings -> Preferences(vm)
                        Page.Measurements -> Measurements(vm)
                        Page.Goals -> Goals(vm)
                        Page.Wrapped -> Wrapped(vm)
                        is Page.Week -> WeekPlanner(vm, page.date)
                        is Page.Pick -> Library(vm, page)
                        is Page.ExerciseInfo -> ExerciseInfo(vm, book.exercise(page.id))
                        is Page.Plan -> {
                            val plan = book.plans.firstOrNull { it.id == page.id }
                            if (plan != null) PlanInfo(vm, plan) else LaunchedEffect(page) { vm.back() }
                        }
                        is Page.Session -> {
                            val workout = book.history.firstOrNull { it.id == page.id }
                            if (workout != null) SessionInfo(vm, workout, page.saved) else LaunchedEffect(page) { vm.back() }
                        }
                        is Page.Share -> ShareWorkout(vm, book.history.first { it.id == page.id })
                    }
                }
                if (page == null) {
                    if (active != null && vm.tab != Tab.HOME) {
                        Row(Modifier.fillMaxWidth().background(Lime).clickable { vm.live() }
                            .padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Symbol(Icons.Rounded.PlayArrow, color = Ink)
                            Label("Wróć do treningu", Modifier.weight(1f), color = Ink, weight = FontWeight.Bold)
                            Label(active.elapsed(nowTick()).clock(), color = Ink)
                        }
                    }
                    BottomTabs(vm)
                }
            }
            if (vm.askDiscard) Confirm("Porzucić zmiany?", "Wprowadzone zmiany nie zostaną zapisane.",
                "Porzuć zmiany", { vm.askDiscard = false }, vm::discardDraft)
        }
    }
}

@Composable
private fun DemoBanner(vm: Journal) {
    var close by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().background(Amber.copy(.14f)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Label("DEMO  ·  Dane przykładowe", Modifier.weight(1f), size = 13, color = Amber, weight = FontWeight.Bold)
        Link("Wyjdź", Icons.Rounded.Close, Amber) { close = true }
    }
    if (close) Confirm("Wyjść z demo?", "Zmiany z trybu demo znikną. Wrócisz do swojego dziennika.",
        "Zakończ demo", { close = false }) { vm.toggleDemo() }
}

@Composable
fun nowTick(): Long {
    var now by remember { mutableLongStateOf(timestamp()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = timestamp() } }
    return now
}

@Composable
fun BottomTabs(vm: Journal) {
    HorizontalDivider(color = Line, thickness = .6.dp)
    Row(Modifier.fillMaxWidth().background(Color(0xFF131518)).heightIn(min = 70.dp),
        verticalAlignment = Alignment.CenterVertically) {
        val icons = listOf(Icons.Rounded.FitnessCenter, Icons.Rounded.CalendarMonth,
            Icons.Rounded.GridView, Icons.Rounded.BarChart)
        Tab.entries.forEach { tab ->
            val selected = vm.tab == tab
            val tint = if (selected) Lime else Muted
            Column(Modifier.weight(1f).semantics { this.selected = selected }
                .clickable(role = Role.Tab) {
                    if (tab == Tab.HISTORY) vm.selectedDay = null
                    vm.tab = tab
                }.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Symbol(icons[tab.ordinal], color = tint, size = 25)
                Label(tab.title, size = 12, color = tint, weight = FontWeight.SemiBold)
            }
        }
    }
}
