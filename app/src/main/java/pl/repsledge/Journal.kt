package pl.repsledge

import android.app.Application
import android.util.AtomicFile
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.serialization.encodeToString
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate

/** One serialized writer per process. A change supersedes any queued older snapshot. */
class JournalStore(dir: File) {
    private val file = AtomicFile(File(dir, "repsledge-v1.json"))
    private val beforeImport = AtomicFile(File(dir, "repsledge-before-import.json"))
    var hasPrevious by mutableStateOf(false)
        private set
    var restoring by mutableStateOf(false)
        private set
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
                    runCatching { file.save(snapshot) }.isSuccess
                }
                writeError = !ok
            }
        }
    }

    // Keep AtomicFile for migrating old .bak files on read. Unlike finishWrite(), the
    // atomic move reports a failed replacement to the caller, even on a full disk.
    private fun AtomicFile.save(snapshot: Logbook) {
        val bytes = storageJson.encodeToString(snapshot).toByteArray()
        val staging = File(baseFile.parentFile, baseFile.name + ".pending")
        try {
            staging.outputStream().use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            Files.move(staging.toPath(), baseFile.toPath(), StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING)
        } finally {
            if (staging.exists()) staging.delete()
        }
    }

    suspend fun previous(): Logbook = withContext(Dispatchers.IO) {
        decodeBackup(beforeImport.readFully().decodeToString())
    }

    // Keep the checkpoint separate from the conflated autosave queue. Never replace
    // the user's journal unless the snapshot was written and read back successfully.
    suspend fun replaceWith(imported: Logbook) {
        check(!restoring)
        val current = checkNotNull(state)
        restoring = true
        try {
            val validated = withContext(Dispatchers.IO) { imported.validate() }
            if (current == validated) return
            withContext(Dispatchers.IO) {
                beforeImport.save(current)
                check(previous() == current)
            }
            hasPrevious = true
            check(current === state)
            write(validated)
        } finally { restoring = false }
    }

    suspend fun forgetPrevious() {
        if (restoring) return
        restoring = true
        try {
            hasPrevious = withContext(Dispatchers.IO) {
                runCatching { beforeImport.delete() }
                beforeImport.baseFile.exists()
            }
        } finally { restoring = false }
    }

    fun reload() {
        readError = false
        scope.launch {
            hasPrevious = withContext(Dispatchers.IO) { beforeImport.baseFile.exists() }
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
        readError = false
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
    data object Goals : Page
    data object Wrapped : Page
    data class Week(val date: LocalDate) : Page
    data object Editor : Page
    data class Pick(val replace: Int? = null, val goal: Boolean = false) : Page
    data class ExerciseInfo(val id: String) : Page
    data class Plan(val id: String) : Page
    data class Session(val id: String, val saved: Boolean = false) : Page
    data class Share(val id: String) : Page
}

enum class Mode { LIVE, PLAN, HISTORY }

class Journal(application: Application) : AndroidViewModel(application) {
    val store = getApplication<RepsledgeApp>().journal
    private var sample by mutableStateOf<Logbook?>(null)
    val inDemo get() = sample != null
    val visibleBook get() = sample ?: store.state
    val data get() = checkNotNull(visibleBook)
    val navigation = mutableStateListOf<Page>()
    var tab by mutableStateOf(Tab.HOME)
    var mode by mutableStateOf(Mode.LIVE)
    var draft by mutableStateOf<Workout?>(null)
    var selectedDay by mutableStateOf<LocalDate?>(null)
    var historyStart by mutableIntStateOf(0)
        private set
    var askDiscard by mutableStateOf(false)
    var folder by mutableStateOf("")
    var restored by mutableIntStateOf(0)
        private set
    var editorPosition: Pair<Int, Int> = 0 to 0
    var livePosition: Pair<Int, Int> = 0 to 0
    val messages = Channel<String>(Channel.CONFLATED)
    val editing get() = if (mode == Mode.LIVE) data.active else draft

    fun toast(message: String) { messages.trySend(message) }
    fun change(f: (Logbook) -> Logbook) {
        val next = f(data)
        if (inDemo) sample = next else store.write(next)
    }
    fun toggleDemo() {
        if (!inDemo && (data.active != null || draft != null)) {
            toast("Dokończ najpierw bieżący trening lub edycję.")
            return
        }
        val next = if (inDemo) null else demoJournal(LocalDate.now())
        root(Tab.HOME)
        askDiscard = false
        folder = ""
        selectedDay = null
        livePosition = 0 to 0
        sample = next
    }
    suspend fun restore(imported: Logbook) {
        check(!inDemo)
        store.replaceWith(imported)
        restored++
        root(Tab.HOME)
        folder = ""
        selectedDay = null
        livePosition = 0 to 0
    }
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
        historyStart++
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
        val next = if (replace != null) data.substitute(workout, replace, ids.single(), mode)
            else workout.copy(blocks = workout.blocks + ids.map { id ->
                val last = if (mode == Mode.LIVE) data.previous(id, workout.started) else null
                Block(id, last?.sets?.map { it.copy(done = false, rpe = "") } ?: listOf(Entry()), rest = last?.rest)
            })
        val target = if (replace == null) workout.blocks.size else replace + next.blocks.size - workout.blocks.size
        val position = (target + 1) to 0
        if (mode == Mode.LIVE) livePosition = position else editorPosition = position
        update(next)
        if (navigation.lastOrNull() is Page.Pick) back()
    }
}
