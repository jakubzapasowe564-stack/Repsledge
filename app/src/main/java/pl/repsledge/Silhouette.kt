package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

import androidx.core.graphics.PathParser
import pl.repsledge.Muscle.*

private fun shape(path: String) = PathParser.createPathFromPathData(path).asComposePath()
const val REPSLEDGE_MARK = "M7,1H27Q32,1 30,7L28,13Q27,16 22,16L27,26H18L12,12H20L22,7H5ZM4,11H11L6,26H0Z"
private val logo = shape(REPSLEDGE_MARK)

@Composable
fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Canvas(Modifier.size(33.dp, 29.dp)) { scale(size.width / 31f, size.height / 27f, Offset.Zero) { drawPath(logo, Lime) } }
        Text("REPSLEDGE", fontFamily = Display, fontSize = 26.sp, color = Paper, letterSpacing = .65.sp)
    }
}

// One half of the anatomy illustration. Mirror at the midline to keep muscle areas symmetric.
private val body = listOf(
    null to "M0 1 Q-9 1 -8 12 L-7 17 L-3 22 L0 23Z",
    null to "M0 25 L-5 21 L-6 28 L-15 33 L-1 35 Z",
    SHOULDERS to "M-16 33 Q-34 34 -30 53 L-23 49 L-20 40Z",
    CHEST to "M-1 37 L-14 35 Q-21 39 -21 51 Q-15 57 -2 54Z",
    BICEPS to "M-22 52 L-30 55 L-34 69 Q-25 68 -23 61 Z",
    FOREARMS to "M-35 71 Q-39 76 -41 93 L-36 94 L-26 69Z",
    null to "M-41 95 L-44 103 L-41 111 L-37 108 L-35 96Z",
    CORE to "M-20 54 L-11 58 L-9 76 L-16 83 L-15 70Z",
    CORE to "M-1 57 L-8 58 L-8 64 L-1 64 Z M-1 66 L-8 66 L-8 72 L-1 72 Z M-1 74 L-8 74 L-6 83 L-1 86Z",
    null to "M-1 89 L-8 85 L-14 86 L-4 98 L-1 99 Z",
    QUADS to "M-17 84 Q-24 110 -16 126 L-12 131 L-10 115 L-13 95Z",
    QUADS to "M-12 93 L-3 102 Q-1 112 -6 131 L-9 129 L-8 114Z",
    null to "M-15 132 L-6 134 L-8 141 L-14 140 Z",
    CALVES to "M-15 142 Q-21 148 -13 171 L-10 171 L-10 153Z",
    CALVES to "M-12 142 L-7 143 Q-3 151 -8 166 L-9 154Z",
    null to "M-13 172 L-9 173 L-8 181 L-19 181 L-18 178Z"
).map { (m, d) -> m to shape(d) }

private val back = body.filterNot { it.first in listOf(CHEST, CORE, QUADS, BICEPS, SHOULDERS) } + listOf(
    SHOULDERS to "M-17 33 Q-32 34 -31 51 L-22 47 Z",
    BACK to "M-1 25 L-6 28 L-16 33 L-1 48Z",
    BACK to "M-2 51 L-16 36 L-22 49 L-18 55 L-3 61Z",
    BACK to "M-2 64 L-19 56 L-15 73 L-5 82Z",
    TRICEPS to "M-22 51 L-31 54 L-34 68 L-26 65Z",
    GLUTES to "M-1 87 Q-8 78 -16 79 L-19 97 Q-10 102 -1 98Z",
    HAMSTRINGS to "M-19 99 L-10 102 L-14 128 Q-21 118 -19 99Z",
    HAMSTRINGS to "M-8 102 L-2 101 L-6 132 L-11 128 Z"
).map { (m, d) -> m to shape(d) }

@Composable
fun Anatomy(muscles: Set<Muscle>, modifier: Modifier = Modifier, full: Boolean = false, rear: Boolean? = null) {
    val behind = rear ?: (muscles.firstOrNull() in listOf(BACK, TRICEPS, HAMSTRINGS, GLUTES))
    val lower = muscles.firstOrNull() in listOf(QUADS, GLUTES, HAMSTRINGS, CALVES)
    Canvas(modifier.clip(RoundedCornerShape(14.dp)).background(
        Brush.linearGradient(listOf(Color(0xFF31343A), Color(0xFF202227))))) {
        val scale = if (full) size.height/197 else size.height/92
        translate(size.width / 2, if (full) size.height * .04f else if (lower) -scale*73 else -scale*10) {
            for (direction in listOf(1f, -1f)) {
                scale(scale * direction, scale, Offset.Zero) {
                    (if (behind) back else body).forEach { (m, path) ->
                        val active = m != null && (m in muscles || FULL in muscles || CARDIO in muscles)
                        drawPath(path, if (active) Lime else Color(0xFF80858D))
                    }
                }
            }
        }
    }
}

@Composable
fun ExerciseRow(ex: Exercise, description: String = "${ex.muscle.title}  ·  ${ex.gear.title}",
                trailing: (@Composable () -> Unit)? = null, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(FieldShape).clickable(onClick = click).padding(vertical = 9.dp),
        horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) {
        Anatomy(setOf(ex.muscle), Modifier.size(50.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Label(ex.name, size = 15, weight = FontWeight.SemiBold)
            Hint(description)
        }
        if (trailing != null) trailing() else Symbol(Icons.Rounded.ChevronRight, color = Muted, size = 20)
    }
}
