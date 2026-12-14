package pl.repsledge

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val REPO = "jakubzapasowe564-stack/Repsledge"
private const val RELEASES = "https://github.com/$REPO/releases"
private val stableVersion = Regex("""v?([0-9]+)\.([0-9]+)\.([0-9]+)""")
private const val EXPERIMENTAL = "-experimental"

private fun versionParts(version: String) =
    requireNotNull(stableVersion.matchEntire(version.removeSuffix(EXPERIMENTAL))).groupValues.drop(1).map { it.toInt() }

data class PublicRelease(val version: String, val page: String, val apk: String?) {
    fun newerThan(installed: String): Boolean {
        val current = versionParts(installed.removeSuffix("-preview"))
        val latest = versionParts(version)
        val index = latest.indices.firstOrNull { latest[it] != current[it] } ?: return false
        return latest[index] > current[index]
    }
}

fun readRelease(json: String): PublicRelease = parseRelease(Json.parseToJsonElement(json).jsonObject, false)

fun readExperimentalReleases(json: String): PublicRelease? {
    val releases = Json.parseToJsonElement(json).jsonArray
    return releases.mapNotNull { item -> runCatching { parseRelease(item.jsonObject, true) }.getOrNull() }
        .reduceOrNull { best, next -> if (next.newerThan(best.version)) next else best }
}

private fun parseRelease(data: JsonObject, experimental: Boolean): PublicRelease {
    require(!data.getValue("draft").jsonPrimitive.boolean && data.getValue("prerelease").jsonPrimitive.boolean == experimental)
    val tag = data.getValue("tag_name").jsonPrimitive.content
    require(tag.endsWith(EXPERIMENTAL) == experimental)
    versionParts(tag)
    val version = tag.removePrefix("v")
    val expected = "$RELEASES/download/$tag/Repsledge-$version.apk"
    val available = data.getValue("assets").jsonArray.any {
        val asset = it.jsonObject
        asset["browser_download_url"]?.jsonPrimitive?.content == expected &&
            asset["state"]?.jsonPrimitive?.content == "uploaded" &&
            (asset["size"]?.jsonPrimitive?.longOrNull ?: 0) > 0
    }
    return PublicRelease(version, "$RELEASES/tag/$tag", expected.takeIf { available })
}

// The check is manual. No journal contents or identifiers are sent.
fun latestRelease(): PublicRelease = readRelease(fetchReleases("/latest"))
fun latestExperiment(): PublicRelease? = readExperimentalReleases(fetchReleases("?per_page=30"))

private fun fetchReleases(path: String): String {
    val connection = URL("https://api.github.com/repos/$REPO/releases$path").openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 7000
        connection.readTimeout = 8000
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "Repsledge-Android")
        if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
        return connection.inputStream.bufferedReader().use { reader ->
            val json = StringBuilder()
            val buffer = CharArray(4096)
            while (true) {
                val n = reader.read(buffer)
                if (n < 0) break
                require(json.length + n <= 1024 * 1024)
                json.append(buffer, 0, n)
            }
            json.toString()
        }
    } finally { connection.disconnect() }
}

@Composable
fun UpdatesDialog(close: () -> Unit) {
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var release by remember { mutableStateOf<PublicRelease?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    val experimental = BuildConfig.APPLICATION_ID.endsWith(".experimental")
    var noBrowser by remember { mutableStateOf(false) }
    fun open(url: String) {
        noBrowser = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }.isFailure
    }
    LaunchedEffect(attempt) {
        loading = true
        val result = withContext(Dispatchers.IO) {
            runCatching { if (experimental) latestExperiment() else latestRelease() }
        }
        failed = result.isFailure
        release = result.getOrNull()
        loading = false
    }
    Popup("Aktualizacje", close) {
        val preview = BuildConfig.APPLICATION_ID.endsWith(".preview")
        val current = BuildConfig.VERSION_NAME
        val latest = release
        Hint("Na telefonie · Repsledge $current")
        if (experimental) Hint("Sprawdzamy tylko wersje Experimental. Stabilny Repsledge ma osobny dziennik.")
        when {
            loading -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Hint("Sprawdzam najnowsze wydanie na GitHubie…")
            }
            failed -> {
                Label("Nie udało się sprawdzić aktualizacji.")
                Hint("Sprawdź połączenie z internetem lub spróbuj później. Dziennik działa offline.")
                Action("Spróbuj ponownie", Modifier.fillMaxWidth(), Icons.Rounded.Refresh) { attempt++ }
            }
            latest == null -> Label("Na GitHubie nie ma jeszcze wydania Experimental.")
            preview -> {
                Label(if (latest.newerThan(current)) "Nowsze wydanie publiczne · ${latest.version}"
                      else "Wersja publiczna · ${latest.version}")
                Hint("Korzystasz z Repsledge Preview. Wydanie publiczne instaluje się osobno i nie przejmuje dziennika z Preview.")
            }
            latest.newerThan(current) -> {
                Label("Dostępna wersja ${latest.version}", color = Lime)
                if (latest.apk != null) {
                    Hint("Zapisz kopię dziennika. Po pobraniu otwórz plik i wybierz aktualizację bez odinstalowywania aplikacji.")
                    Action("Pobierz APK", Modifier.fillMaxWidth(), Icons.Rounded.Download) { open(latest.apk) }
                } else Hint("Sprawdź dostępne pliki na stronie wydania.")
            }
            else -> Label("Brak nowszej wersji. Najnowsze wydanie na GitHubie to ${latest.version}.")
        }
        if (!loading) Link("Otwórz wydania na GitHubie", Icons.AutoMirrored.Rounded.OpenInNew) { open(latest?.page ?: RELEASES) }
        if (noBrowser) Hint("Nie udało się otworzyć przeglądarki. $RELEASES")
    }
}
