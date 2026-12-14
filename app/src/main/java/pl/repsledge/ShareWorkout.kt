package pl.repsledge

import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File

/**
 * Render only after the user chooses export. Cache entries have distinct, opaque names so
 * another app can't reread new results through a previously granted URI.
 */
suspend fun Context.writeShareImage(uri: Uri?, render: () -> Bitmap): Uri = withContext(Dispatchers.IO) {
    val cache = File(cacheDir, "wrapped")
    val file = if (uri == null) {
        cache.mkdirs()
        cache.listFiles()?.filter { it.isFile && it.extension == "png" && it.lastModified() < timestamp() - 86400000L }
            ?.forEach { it.delete() }
        File(cache, "Repsledge-${uid()}.png")
    } else null
    val bitmap = render()
    try {
        val stream = file?.outputStream() ?: checkNotNull(contentResolver.openOutputStream(checkNotNull(uri), "wt"))
        stream.use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        uri ?: FileProvider.getUriForFile(this@writeShareImage, "$packageName.wrapped", checkNotNull(file))
    } finally { bitmap.recycle() }
}

fun imageShareIntent(uri: Uri): Intent = Intent(Intent.ACTION_SEND).apply {
    type = "image/png"
    putExtra(Intent.EXTRA_STREAM, uri)
    clipData = ClipData.newRawUri("Repsledge", uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

fun Context.shareImage(uri: Uri, label: String) = startActivity(Intent.createChooser(imageShareIntent(uri), label))

@Composable
fun ShareWorkout(vm: Journal, workout: Workout) {
    val book = vm.data
    var style by rememberSaveable { mutableStateOf(ShareStyle.NIGHT) }
    var name by rememberSaveable { mutableStateOf(true) }
    var details by rememberSaveable { mutableStateOf(true) }
    var showText by rememberSaveable { mutableStateOf(false) }
    val card = remember(workout, name, details, style, book.settings.warmups) {
        book.workoutCard(workout, name, details && style != ShareStyle.STICKER).copy(demo = vm.inDemo)
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun export(uri: Uri?) {
        if (busy) return
        busy = true
        val theme = style
        scope.launch {
            try {
                val target = context.writeShareImage(uri) { WorkoutArt(context, card, theme).render() }
                if (uri == null) context.shareImage(target, "Udostępnij kartę treningu") else vm.toast("Karta zapisana")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { vm.toast("Nie udało się wyeksportować karty.") }
            finally { busy = false }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) export(uri)
    }

    Top("Karta treningu", vm::back) {
        Link("Tekst", Icons.AutoMirrored.Rounded.Subject) { showText = true }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Options(ShareStyle.entries.map { it.title }, style.title) { label ->
            if (!busy) style = ShareStyle.entries.first { it.title == label }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            key(card, style) {
                val preview by produceState<Bitmap?>(null) {
                    val selected = style
                    value = withContext(Dispatchers.Default) { WorkoutArt(context, card, selected).render(720) }
                }
                val image = preview
                if (image == null) CircularProgressIndicator()
                else Image(image.asImageBitmap(), "Podgląd · ${style.title} · ${card.title}",
                    Modifier.aspectRatio(360f/style.height, matchHeightConstraintsFirst = true).clip(FieldShape))
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Label("Nazwa i data", Modifier.weight(1f), size = 14)
            Switch(name, { name = it }, Modifier.semantics { contentDescription = "Pokaż nazwę i datę" }, enabled = !busy)
            if (style != ShareStyle.STICKER) {
                Spacer(Modifier.width(20.dp))
                Label("Ćwiczenia", Modifier.weight(1f), size = 14)
                Switch(details, { details = it }, Modifier.semantics { contentDescription = "Pokaż ćwiczenia" }, enabled = !busy)
            }
        }
        Hint(if (style == ShareStyle.STICKER) "Naklejka PNG bez listy ćwiczeń."
            else "Na karcie zmieszczą się maksymalnie cztery ćwiczenia.")
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Action("Udostępnij", Modifier.weight(1.2f), Icons.Rounded.Share, enabled = !busy, small = true) { export(null) }
            Action("Zapisz", Modifier.weight(1f), Icons.Rounded.Download, secondary = true,
                enabled = !busy, small = true) { save.launch("Repsledge-trening.png") }
        }
    }
    if (showText) {
        val text = (if (vm.inDemo) "DEMO · Dane przykładowe\n" else "") + book.shareText(workout, name, details && style != ShareStyle.STICKER)
        Popup("Udostępnij tekst", { showText = false }) {
            Hint("Tekst pomija prywatne notatki.")
            Label(text, size = 14)
            Action("Udostępnij tekst", Modifier.fillMaxWidth(), Icons.Rounded.Share) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                runCatching { context.startActivity(Intent.createChooser(send, "Udostępnij trening")) }
                    .onFailure { vm.toast("Nie udało się udostępnić tekstu.") }
            }
        }
    }
}
