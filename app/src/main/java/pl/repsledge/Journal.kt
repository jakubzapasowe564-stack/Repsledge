package pl.repsledge

import android.app.Application
import android.util.AtomicFile
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.serialization.encodeToString
import java.io.File
import java.time.LocalDate

/** One serialized writer per process. A change supersedes any queued older snapshot. */
class JournalStore(dir: File) {
    private val file = AtomicFile(File(dir, "repsledge-v1.json"))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val pending = Channel<Logbook>(Channel.CONFLATED)
    var state by mutableStateOf<Logbook?>(null)
        private set
    var readError by mutableStateOf(false)
        private set
    var writeError by mutableStateOf(false)
        private set

    init {
        reload()
        scope.launch {
            for (snapshot in pending) {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = storageJson.encodeToString(snapshot).toByteArray()
                        val stream = file.startWrite()
                        try {
                            stream.write(bytes)
                            file.finishWrite(stream)
                        } catch (e: Exception) {
                            file.failWrite(stream)
                            throw e
                        }
                    }.isSuccess
                }
                writeError = !ok
            }
        }
    }

    fun reload() {
        readError = false
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    try {
                        storageJson.decodeFromString<Logbook>(file.readFully().decodeToString()).validate()
                    } catch (e: java.io.FileNotFoundException) {
                        if (file.baseFile.exists()) throw e
                        Logbook()
                    }
                }
            }
            result.onSuccess { state = it }.onFailure { readError = true }
        }
    }
    fun write(data: Logbook) {
        state = data
        pending.trySend(data)
    }
}

class RepsledgeApp : Application() {
    val journal by lazy { JournalStore(filesDir) }
}

enum class Tab(val title: String) {
    HOME("Trening"), HISTORY("Historia"), LIBRARY("Ćwiczenia"), STATS("Postępy")
}

sealed interface Page {
    data object Settings : Page
    data object Measurements : Page
    data object Wrapped : Page
    data object Editor : Page
    data class Pick(val replace: Int? = null) : Page
    data class ExerciseInfo(val id: String) : Page
    data class Plan(val id: String) : Page
    data class Session(val id: String, val saved: Boolean = false) : Page
}

enum class Mode { LIVE, PLAN, HISTORY }

class Journal(application: Application) : AndroidViewModel(application) {
    val store = getApplication<RepsledgeApp>().journal
    val data get() = checkNotNull(store.state)
    val navigation = mutableStateListOf<Page>()
    var tab by mutableStateOf(Tab.HOME)
    var mode by mutableStateOf(Mode.LIVE)
    var draft by mutableStateOf<Workout?>(null)
    var selectedDay by mutableStateOf<LocalDate?>(null)
    var askDiscard by mutableStateOf(false)
    var folder by mutableStateOf("")
    var editorPosition: Pair<Int, Int> = 0 to 0
    var livePosition: Pair<Int, Int> = 0 to 0
    val messages = Channel<String>(Channel.CONFLATED)
    val editing get() = if (mode == Mode.LIVE) data.active else draft

    fun toast(message: String) { messages.trySend(message) }
    fun change(f: (Logbook) -> Logbook) = store.write(f(data))
    fun open(page: Page) { navigation.add(page) }
    fun back() {
        if (navigation.lastOrNull() == Page.Editor && mode != Mode.LIVE) askDiscard = true
        else if (navigation.isNotEmpty()) navigation.removeAt(navigation.lastIndex)
        else tab = Tab.HOME
    }
    fun root(target: Tab) {
        navigation.clear()
        draft = null
        mode = Mode.LIVE
        tab = target
    }
    fun day(date: LocalDate?) {
        selectedDay = date
        root(Tab.HISTORY)
    }
    fun live() {
        root(Tab.HOME)
        open(Page.Editor)
    }
    fun begin(source: Workout? = null, repeat: Boolean = false) {
        if (data.active != null) {
            toast("Dokończ lub odrzuć bieżący trening.")
            return
        }
        livePosition = 0 to 0
        change { it.start(source, timestamp(), repeat) }
        live()
    }
    fun edit(workout: Workout, newMode: Mode) {
        if (draft != null) {
            toast("Dokończ najpierw bieżącą edycję.")
            return
        }
        editorPosition = 0 to 0
        draft = workout
        mode = newMode
        open(Page.Editor)
    }
    fun discardDraft() {
        askDiscard = false
        draft = null
        mode = Mode.LIVE
        back()
    }
    fun update(workout: Workout) {
        if (mode == Mode.LIVE) change { it.copy(active = workout) } else draft = workout
    }
    fun savePlan(workout: Workout) {
        val plan = workout.asPlan(workout.name, workout.id).copy(folder = workout.folder.trim())
        change { book ->
            val exists = book.plans.any { it.id == plan.id }
            book.copy(plans = if (exists) book.plans.map { if (it.id == plan.id) plan else it } else listOf(plan) + book.plans)
        }
        folder = ""
        root(Tab.HOME)
        toast("Plan zapisany")
    }
    fun finish(workout: Workout, asPlan: Boolean) {
        val isEdit = mode == Mode.HISTORY
        change { it.saved(workout, timestamp(), asPlan, isEdit) }
        day(null)
        open(Page.Session(workout.id, !isEdit))
    }
    fun addExercises(ids: List<String>, replace: Int?) {
        val workout = editing ?: return
        val additions = ids.map { id ->
            val last = if (mode == Mode.LIVE) data.previous(id) else null
            Block(id, last?.sets?.map { it.copy(done = false, rpe = "") } ?: listOf(Entry()), rest = last?.rest)
        }
        val blocks = if (replace == null) workout.blocks + additions else workout.blocks.replacing(replace,
            additions.first().copy(linkNext = workout.blocks[replace].linkNext))
        val position = ((replace ?: workout.blocks.size) + 1) to 0
        if (mode == Mode.LIVE) livePosition = position else editorPosition = position
        update(workout.copy(blocks = blocks))
        if (navigation.lastOrNull() is Page.Pick) back()
    }
}
