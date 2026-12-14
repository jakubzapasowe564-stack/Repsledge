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

import android.graphics.BitmapFactory
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.ZipInputStream

// Each asset bundle contains two photographs per movement from Free Exercise DB.
val photoPacks = listOf(
    "bench dbbench incline incbar decline fly crossover pec",
    "chestpress pushup widepush dead pullup chin wpull lat",
    "vlat row dbrow seated mrow tbar pullover shrug",
    "extension ohp shoulder arnold lateral cablelat front face",
    "reverse rear bandpull curl dbcurl hammer ez preacher",
    "inclcurl ccurl rope pushdown skull over close dip",
    "diamond wrist revcur squat fsquat goblet hack",
    "smith press legs bulgarian lunge airsquat rdl dbrdl",
    "legcurl sittingcurl gm hip bridge abduct kick sumo",
    "step bandwalk calf calfseat plank side crunch ccrunch",
    "raise lying twist wheel bug climb farmer clean",
    "run tread bike bikein erg elliptic jump",
    "stairs ex224 ex227 ex278 ex344 ex199 ex204 ex349",
    "ex708 ex715 ex273 ex834 ex583 ex85 ex229",
    "ex358 ex36 ex848 ex518 ex656 ex60 ex501 ex709",
    "ex764 ex628 ex466 ex660 ex631 ex125 ex413 ex295",
    "ex182 ex115 ex561 ex885 ex347 ex639 ex71 ex209",
    "ex127 ex835 ex449 ex840 ex537 ex641 ex248 ex55",
    "ex241 ex96 ex102 ex284 ex690 ex884 ex777 ex381",
    "ex35 ex49 ex694 ex566 ex137 ex763 ex533 ex595",
    "ex7 ex397 ex2 ex505 ex226 ex68 ex100 ex585",
    "ex858",
    "ex200 ex341 ex435 ex425 ex467 ex123 ex599 ex711"
).flatMapIndexed { pack, ids -> ids.split(' ').map { it to pack } }.toMap()

@Composable
fun Movement(ex: Exercise) {
    val context = LocalContext.current
    val pack = photoPacks[ex.id]
    val poses = diagrams[ex.id]
    if (pack == null && poses == null) return
    val frames by key(ex.id) { produceState<List<ImageBitmap>?>(null, ex.id) {
        if (pack != null) value = withContext(Dispatchers.IO) {
            val result = mutableListOf<ImageBitmap>()
            try {
                ZipInputStream(context.assets.open("moves/$pack.zip")).use { zip ->
                    while (result.size < 2) {
                        val entry = zip.nextEntry ?: break
                        if (entry.name == "${ex.id}-${result.size}.jpg") {
                            BitmapFactory.decodeStream(zip)?.let { result.add(it.asImageBitmap()) }
                        }
                    }
                }
            } catch (_: java.io.IOException) { result.clear() }
            if (ex.id == "pec") result.reversed() else result
        }
    } }
    if (frames != null && frames?.size != 2) {
        Hint("Nie udało się otworzyć zdjęć. Wskazówki znajdziesz poniżej.")
        return
    }
    var both by rememberSaveable(ex.id) { mutableStateOf(false) }
    var end by rememberSaveable(ex.id) { mutableStateOf(false) }
    var playing by remember(ex.id) { mutableStateOf(false) }
    LaunchedEffect(playing) {
        while (playing) {
            kotlinx.coroutines.delay(1250)
            end = !end
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth().clip(FieldShape).background(if (poses == null) Color.White else Ink)
            .clickable { playing = false; both = false; end = !end }) {
            for (i in if (both) listOf(0,1) else listOf(if (end) 1 else 0)) {
                val area = Modifier.weight(1f).aspectRatio(1.5f)
                val frame = frames?.getOrNull(i)
                when {
                    poses != null -> Pose(poses[i], area, ex.id)
                    frame != null -> Image(frame, "${ex.name} · ${i+1}", area)
                    else -> Box(area, contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Ink) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Chip("Start", !both && !end) { playing = false; both = false; end = false }
            Chip("Ruch", !both && end) { playing = false; both = false; end = true }
            IconTap(Icons.Rounded.ViewColumn, "Obie pozycje", if (both) Lime else Muted) { playing = false; both = true }
            IconTap(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Pokaz ruchu", Ink, Lime) {
                both = false
                playing = !playing
            }
        }
        if (ex.id in setOf("twist", "diamond", "run")) {
            Hint("Zdjęcia pokazują przykładowy wariant ruchu.")
        }
    }
}

// Shoulder, elbow, hand, hip, knee, ankle, then optional opposite limbs.
private val upright = listOf(74,26,74,43,75,60,74,54,74,73,74,93)
private val plankPose = listOf(37,43,37,62,37,82,75,56,100,66,125,80)
private val swim = listOf(42,43,25,40,5,39,80,48,105,47,135,49,60,50,78,52,105,55,132,60)
val diagrams = mapOf(
    "wdip" to listOf(
        listOf(76,20,74,35,72,50,73,46,74,66,56,70),
        listOf(82,34,65,35,72,50,72,59,74,79,56,83)),
    "walk" to listOf(
        listOf(76,26,68,42,59,54,74,54,83,73,94,91,85,40,98,47,63,72,54,91),
        listOf(76,26,85,40,98,47,74,54,63,72,54,91,68,42,59,54,83,73,94,91)),
    "ex598" to listOf(
        listOf(90,35,90,51,90,67,61,55,78,72,72,93),
        listOf(90,35,73,31,76,48,61,55,78,72,72,93)),
    "kneepush" to listOf(
        listOf(40,40,40,60,40,82,78,62,105,82,130,62),
        listOf(40,65,58,65,40,82,80,75,105,82,130,62)),
    "bandrow" to listOf(
        listOf(56,25,74,30,95,34,52,54,65,73,62,92),
        listOf(56,25,42,45,68,46,52,54,65,73,62,92)),
    "pike" to listOf(listOf(47,45,35,64,22,82,79,16,101,49,121,82),
        listOf(36,64,54,62,22,82,76,25,101,51,121,82)),
    "hang" to List(2) { listOf(75,34,66,20,60,5,75,58,75,75,75,93,84,20,90,5) },
    "reverseleg" to listOf(upright, listOf(75,26,73,43,75,59,75,56,102,57,102,89,80,43,81,58,55,84,29,89)),
    "wall" to List(2) { listOf(46,27,60,45,80,55,46,57,85,57,85,90) },
    "calfbw" to listOf(upright, upright.mapIndexed { i,v -> if (i%2 == 1) v-7 else v }),
    "swing" to listOf(listOf(85,39,73,56,58,71,55,56,77,71,68,92),
        listOf(71,26,91,26,112,26,71,54,71,73,71,93)),
    "thruster" to listOf(listOf(75,38,92,48,76,33,57,65,92,61,83,92),
        listOf(75,38,75,22,75,6,75,61,75,77,75,94)),
    "burpee" to listOf(plankPose, listOf(75,30,60,18,53,4,75,51,75,67,75,83,90,18,97,4)),
    "ex373" to listOf(upright, listOf(75,26,53,15,34,4,75,54,57,73,40,93,97,15,116,4,93,73,110,93)),
    "ex269" to listOf(listOf(68,25,86,26,105,30,54,55,83,53,87,69,76,42,90,47,68,74,72,91),
        listOf(68,25,75,43,89,49,54,55,67,74,72,91,85,25,105,30,83,53,87,69)),
    "swim" to listOf(swim, listOf(42,43,54,65,75,57,80,48,104,55,132,59,24,34,5,39,107,43,135,47)),
    "ex821" to listOf(swim, listOf(42,43,42,25,42,6,80,48,104,55,132,59,60,54,80,52,107,43,135,47)),
    "ex822" to listOf(swim.take(12), listOf(46,35,57,52,36,49,83,49,103,63,121,40))
)

@Composable
private fun Pose(points: List<Int>, modifier: Modifier, id: String) {
    Canvas(modifier) {
        scale(size.width / 150, size.height / 100, Offset.Zero) {
            fun point(i: Int) = Offset(points[i*2].toFloat(),points[i*2+1].toFloat())
            fun line(a: Offset,b: Offset,c: Color = Paper,width: Float = 4f) =
                drawLine(c,a,b,width,StrokeCap.Round)
            if (id in setOf("swim","ex821","ex822")) line(Offset(0f,40f),Offset(150f,40f),Color.Cyan,1f)
            if (id == "wall") line(Offset(41f,5f),Offset(41f,91f),Muted)
            if (id == "hang") line(Offset(35f,4f),Offset(115f,4f),Muted)
            if (id == "wdip") {
                line(Offset(45f,50f),Offset(100f,50f),Muted)
                line(Offset(100f,50f),Offset(100f,95f),Muted)
                val plate = point(3) + Offset(10f,19f)
                line(point(3),plate,Amber,2f)
                drawCircle(Amber,7f,plate,style=Stroke(3f))
            }
            if (id == "walk") {
                line(Offset(25f,96f),Offset(126f,96f),Muted,1f)
                line(point(5),point(5)+Offset(8f,2f),Paper,3f)
                line(point(9),point(9)+Offset(8f,2f),Muted,3f)
            }
            if (id == "bandrow") line(point(2),Offset(146f,35f),Lime,1f)
            if (id == "ex269") {
                drawCircle(Muted,18f,Offset(113f,73f),style=Stroke(2f))
                line(point(2),Offset(113f,73f),Muted,2f)
                line(Offset(41f,58f),Offset(62f,58f),Muted)
            }
            if (points.size >= 16) { line(point(0),point(6),Muted); line(point(6),point(7),Muted) }
            if (points.size >= 20) { line(point(3),point(8),Muted); line(point(8),point(9),Muted) }
            val axis = point(0)-point(3)
            drawCircle(Paper,7f,point(0)+axis*(11f/axis.getDistance()))
            line(point(0),point(3),Paper,7f)
            line(point(3),point(4)); line(point(4),point(5))
            line(point(0),point(1),Lime); line(point(1),point(2),Lime)
            if (id == "ex598") {
                drawCircle(Amber,9f,point(2),style=Stroke(3f))
                drawCircle(Amber,3f,point(2))
            }
            if (id in setOf("swing","thruster")) drawCircle(Amber,6f,point(2))
            if (id == "calfbw") line(point(5),Offset(88f,94f),Lime)
        }
    }
}
