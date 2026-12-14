package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.*
import java.time.*

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import kotlinx.serialization.encodeToString

@Composable
fun Preferences(vm: Journal) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val book = vm.data
    val settings = book.settings
    var popup by remember { mutableStateOf("") }
    var restore by remember { mutableStateOf<Logbook?>(null) }
    fun set(next: Settings) = vm.change { it.copy(settings = next) }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = storageJson.encodeToString(book).toByteArray()
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }
            }
            vm.toast(if (result.isSuccess) "Zapisano kopię dziennika" else "Nie udało się zapisać kopii.")
        }
    }
    val load = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = checkNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use {
                        val buffer = CharArray(8192)
                        buildString {
                            while (true) {
                                val count = it.read(buffer)
                                if (count < 0) break
                                require(length + count <= 32 * 1024 * 1024)
                                append(buffer, 0, count)
                            }
                        }
                    }
                    decodeBackup(json)
                }
            }
            result.onSuccess { restore = it }.onFailure { vm.toast("Nieprawidłowa kopia Repsledge lub plik większy niż 32 MB.") }
        }
    }
    Top("Ustawienia", vm::back)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(Outer), gap) {
        Tiny("Trening")
        Panel(pad = 10) {
            ItemRow(Icons.Rounded.TrackChanges, "Cel tygodniowy", settings.goal.sessions()) { popup = "goal" }
            ItemRow(Icons.Rounded.Timer, "Domyślna przerwa", if (settings.rest == 0) "Wyłączona" else settings.rest.clock()) { popup = "rest" }
            Setting(Icons.AutoMirrored.Rounded.VolumeUp, "Dźwięk po przerwie", settings.sound, "Gdy aplikacja jest aktywna") { set(settings.copy(sound = !settings.sound)) }
            Setting(Icons.Rounded.BrightnessHigh, "Nie wygaszaj ekranu", settings.keepAwake, "Podczas treningu") { set(settings.copy(keepAwake = !settings.keepAwake)) }
            Setting(Icons.Rounded.Speed, "Ocena wysiłku RPE", settings.rpe) { set(settings.copy(rpe = !settings.rpe)) }
            Setting(Icons.Rounded.Whatshot, "Rozgrzewka w statystykach", settings.warmups, "Objętość, rekordy i serie w postępach") {
                set(settings.copy(warmups = !settings.warmups))
            }
            ItemRow(Icons.Rounded.Calculate, "Kalkulator talerzy") { popup = "plates" }
        }
        Tiny("Dane na urządzeniu")
        if (vm.inDemo) {
            Hint("W trybie demo zmiany są tymczasowe. Wróć do swojego dziennika, aby zapisać lub przywrócić kopię.")
        } else {
            if (BuildConfig.APPLICATION_ID.endsWith(".experimental")) {
                Hint("Experimental ma osobny dziennik. Aby skopiować treningi, zapisz kopię w stabilnej aplikacji i przywróć ją tutaj.")
            }
            Panel(pad = 10) {
                ItemRow(Icons.Rounded.SaveAlt, "Zapisz kopię dziennika", "Plik zawiera również pomiary ciała") {
                    export.launch("Repsledge-${BuildConfig.VERSION_NAME}-${LocalDate.now()}.json")
                }
                ItemRow(Icons.Rounded.Restore, "Przywróć z kopii") { load.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                if (vm.store.hasPrevious) {
                    Rule()
                    ItemRow(Icons.Rounded.History, "Wróć do dziennika sprzed importu", "Jedna lokalna kopia na tym urządzeniu") {
                        scope.launch {
                            runCatching { vm.store.previous() }.onSuccess { restore = it }
                                .onFailure { vm.toast("Nie udało się odczytać poprzedniego dziennika.") }
                        }
                    }
                    ItemRow(Icons.Rounded.DeleteOutline, "Usuń kopię sprzed importu", color = Danger) { popup = "deleteCopy" }
                }
            }
            Hint("Repsledge działa offline. Przed odinstalowaniem aplikacji wykonaj kopię i zachowaj ją w bezpiecznym miejscu.")
        }
        Tiny("Aplikacja")
        Panel(pad = 10) {
            if (!vm.inDemo) ItemRow(Icons.Rounded.Preview, "Wypróbuj na przykładzie",
                "Sprawdź funkcje na danych demonstracyjnych bez zmiany swojego dziennika.") { vm.toggleDemo() }
            ItemRow(Icons.Rounded.SystemUpdate, "Sprawdź aktualizacje", "Repsledge ${BuildConfig.VERSION_NAME}  ·  GitHub") {
                popup = "updates"
            }
        }
        Hint("Zdjęcia ćwiczeń · Free Exercise DB (yuhonas, domena publiczna)")
    }
    when (popup) {
        "deleteCopy" -> Confirm("Usunąć kopię sprzed importu?",
            "Bieżący dziennik i samodzielnie zapisane pliki pozostaną bez zmian.", "Usuń kopię", { popup = "" }) {
            popup = ""
            scope.launch {
                vm.store.forgetPrevious()
                vm.toast(if (vm.store.hasPrevious) "Nie udało się usunąć kopii." else "Kopia usunięta")
            }
        }
        "updates" -> UpdatesDialog { popup = "" }
        "goal" -> Popup("Treningi w tygodniu", { popup = "" }) {
            (1..7).forEach { n -> Chip(n.sessions(), n == settings.goal) { set(settings.copy(goal = n)); popup = "" } }
        }
        "rest" -> RestSelector(settings.rest, { popup = "" }) { set(settings.copy(rest = it)); popup = "" }
        "plates" -> PlateDialog("", { popup = "" })
    }
    if (vm.store.restoring) Popup("Zapisywanie zmian", {}) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else restore?.let { backup ->
        Confirm("Zastąpić dziennik?", "Kopia zawiera ${backup.history.size.sessions()} i ${backup.plans.size.count("plan", "plany", "planów")}. Zastąpi bieżące dane, w tym trwający trening. Zachowamy jedną kopię obecnego dziennika na tym urządzeniu do następnego importu.",
            "Zastąp dane", { restore = null }) {
            restore = null
            scope.launch {
                try {
                    vm.restore(backup)
                    vm.toast("Przywrócono dziennik")
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { vm.toast("Nie udało się zachować poprzedniego dziennika. Dane pozostały bez zmian.") }
            }
        }
    }
}

@Composable
fun Setting(icon: ImageVector, text: String, on: Boolean, hint: String = "", toggle: () -> Unit) {
    ItemRow(icon, text, hint, trailing = { Switch(on, null) }, click = toggle)
}

fun decodeBackup(text: String): Logbook {
    val root = storageJson.parseToJsonElement(text) as kotlinx.serialization.json.JsonObject
    require(root.keys.containsAll(listOf("version", "history", "plans", "custom", "settings", "measurements", "active")))
    return storageJson.decodeFromString<Logbook>(text).validate()
}
