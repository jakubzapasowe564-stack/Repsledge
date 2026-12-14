package pl.repsledge

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File

@Composable
fun StoryPlayer(story:Story,vm:Journal,close:()->Unit) {
    val context=LocalContext.current
    val art=remember(story) { StoryArt(context,story) }
    val view=LocalView.current
    val focused=LocalWindowInfo.current.isWindowFocused
    val scenes=story.scenes
    var index by rememberSaveable { mutableIntStateOf(0) }
    var elapsed by rememberSaveable { mutableFloatStateOf(0f) }
    var paused by rememberSaveable { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    if (scenes.isEmpty()) return
    val scene=scenes[index.coerceIn(scenes.indices)]
    val finished=index==scenes.lastIndex && elapsed>=scene.millis
    fun go(i:Int) {
        index=i.coerceIn(scenes.indices)
        elapsed=0f
        paused=false
    }
    fun next() {
        when {
            finished -> go(0)
            index<scenes.lastIndex -> go(index+1)
            else -> elapsed=scene.millis.toFloat()
        }
    }
    val running=focused && !paused && !held && !finished
    var sound by rememberSaveable { mutableStateOf(false) }
    val player=remember(sound) {
        if(sound) runCatching { android.media.MediaPlayer.create(context,R.raw.wrapped_score) }.getOrNull() else null
    }
    DisposableEffect(player) { onDispose { player?.release() } }
    LaunchedEffect(player,scene,running) {
        if(player!=null) {
            if(running) {
                val offset=Scene.entries.take(scene.ordinal).sumOf { it.millis }
                player.seekTo(offset+elapsed.toInt())
                player.start()
            } else if(player.isPlaying) player.pause()
        }
    }
    DisposableEffect(view,running) {
        val old=view.keepScreenOn
        if(running) view.keepScreenOn=true
        onDispose { view.keepScreenOn=old }
    }
    LaunchedEffect(index,running) {
        if(!running) return@LaunchedEffect
        var prev=withFrameNanos { it }
        while(elapsed<scene.millis) {
            val now=withFrameNanos { it }
            elapsed=(elapsed+((now-prev)/1_000_000f).coerceIn(0f,100f)).coerceAtMost(scene.millis.toFloat())
            prev=now
        }
        if(index<scenes.lastIndex) go(index+1)
    }
    val scope=rememberCoroutineScope()
    fun export(uri:Uri?) {
        if(busy) return
        busy=true
        paused=true
        scope.launch {
            try {
                val target=withContext(Dispatchers.IO) {
                    val bitmap=StoryArt(context,story).poster(scene)
                    val file=File(File(context.cacheDir,"wrapped").apply { mkdirs() },
                        "Repsledge-${story.start}-${story.period}-${story.demo}-${scene.name}.png")
                    val stream=if(uri==null) file.outputStream() else checkNotNull(context.contentResolver.openOutputStream(uri))
                    try { stream.use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) } }
                    finally { bitmap.recycle() }
                    uri ?: FileProvider.getUriForFile(context,"${context.packageName}.wrapped",file)
                }
                if(uri==null) {
                    val send=Intent(Intent.ACTION_SEND).setType("image/png")
                        .putExtra(Intent.EXTRA_STREAM,target).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(Intent.createChooser(send,"Udostępnij planszę"))
                } else vm.toast("Plansza zapisana")
            } catch(e:CancellationException) { throw e }
            catch(e:Exception) { vm.toast("Nie udało się wyeksportować planszy.") }
            finally { busy=false }
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if(uri!=null) export(uri)
    }
    Column(Modifier.fillMaxSize().background(Ink).padding(horizontal=10.dp,vertical=6.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            scenes.forEachIndexed { i,_ ->
                Canvas(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Line)) {
                    val fraction=when {
                        i<index -> 1f
                        i>index -> 0f
                        else -> elapsed/scene.millis
                    }
                    drawRect(Lime,size=size.copy(width=size.width*fraction))
                }
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start=6.dp)) {
                Label("REPSLEDGE WRAPPED  /  ${index+1}·${scenes.size}",size=12,color=Lime)
                Label(story.label,size=11,color=Paper)
            }
            IconTap(if(sound) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                if(sound)"Wycisz" else "Włącz dźwięk") { sound=!sound }
            if(finished) IconTap(Icons.Rounded.Replay,"Odtwórz ponownie") { go(0) }
            else IconTap(if(paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,if(paused)"Wznów" else "Pauza") { paused=!paused }
            IconTap(Icons.Rounded.Close,"Zamknij relację",click=close)
        }
        Canvas(Modifier.fillMaxWidth().weight(1f).semantics {
            testTag="wrappedScene"
            contentDescription=story.description(scene)
            onClick("Dalej") { next(); true }
            customActions=listOf(CustomAccessibilityAction("Wstecz") { go(index-1); true })
        }.pointerInput(index,finished) {
            detectTapGestures(
                onPress={ held=true; try { tryAwaitRelease() } finally { held=false } },
                onLongPress={},
                onTap={ if(it.x<size.width*.33f) go(index-1) else next() }
            )
        }) {
            art.draw(drawContext.canvas.nativeCanvas,size.width,size.height,scene,elapsed/scene.millis)
        }
        if(finished) Action("Obejrzyj ponownie",Modifier.fillMaxWidth(),Icons.Rounded.Replay,small=true) { go(0) }
        else Label(if(index==0)"Dotknij boku, aby przewinąć · przytrzymaj, aby zatrzymać" else story.caption(scene),
            Modifier.align(Alignment.CenterHorizontally).padding(vertical=6.dp),11,Muted)
        Row(Modifier.padding(top=6.dp),horizontalArrangement=gap) {
            Action("Udostępnij",Modifier.weight(1f),Icons.Rounded.Share,secondary=true,enabled=!busy,small=true) { export(null) }
            Action("Zapisz",Modifier.weight(1f),Icons.Rounded.Download,secondary=true,enabled=!busy,small=true) {
                paused=true
                save.launch("Repsledge-${story.start}-${scene.name}.png")
            }
        }
    }
}
