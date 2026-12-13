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

fun Workout.nextInSuperset(current: Int): Int? {
    var first = current
    var last = current
    while (first > 0 && blocks[first-1].linkNext) first--
    while (last < blocks.lastIndex && blocks[last].linkNext) last++
    if (first == last) return null
    return ((current+1..last) + (first until current)).firstOrNull { pos ->
        blocks[pos].sets.any { !it.done }
    }
}

fun Block.adjustSeries(count: Int, weight: String, result: String): Block {
    val pending = sets.filter { !it.done && it.type == SetType.NORMAL }
    val adjusted = pending.take(count).map { s ->
        s.copy(weight = weight.ifBlank { s.weight }, reps = result.ifBlank { s.reps })
    }
    var index = 0
    val kept = sets.mapNotNull { s ->
        if (s.done || s.type != SetType.NORMAL) s else adjusted.getOrNull(index++)
    }
    val template = adjusted.lastOrNull() ?: Entry(weight, result)
    return copy(sets = kept + List(count - adjusted.size) { template.copy(rpe = "") })
}

@Composable
fun BatchSets(block: Block, kind: Kind, close: () -> Unit, apply: (Block) -> Unit) {
    val pending = block.sets.count { !it.done && it.type == SetType.NORMAL }
    var count by remember { mutableIntStateOf(pending.coerceAtLeast(1)) }
    var load by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    val timed = kind == Kind.TIME || kind == Kind.CARDIO
    val dual = kind == Kind.LOAD || kind == Kind.CARDIO
    Popup("Zaplanuj serie", close) {
        Hint("Ustaw liczbę pozostałych zwykłych serii. Puste pola zachowują wpisane wyniki.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            IconTap(Icons.Rounded.Remove, "Mniej serii", bg = Surface2) { count = (count-1).coerceAtLeast(1) }
            Heading(count.sets())
            IconTap(Icons.Rounded.Add, "Więcej serii", bg = Surface2) { if (count < 100) count++ }
        }
        Row(horizontalArrangement = gap) {
            if (dual) Input(load, if (timed) "Dystans (km)" else "Ciężar (kg)", Modifier.weight(1f), number = true) { load = it }
            Input(result, if (timed) "Sekundy" else "Powtórzenia", Modifier.weight(1f), number = true) {
                if (it.all(Char::isDigit)) result = it
            }
        }
        if (count < pending) Label("Usuniesz ${(pending-count).sets()} z końca listy zwykłych serii.", color = Amber)
        Action("Zastosuj", Modifier.fillMaxWidth(), enabled = (result.isBlank() || result.toIntOrNull() in 1..604800)
            && (load.isBlank() || load.decimal() in 0.01..99999.99)) {
            apply(block.adjustSeries(count,load,result))
        }
    }
}
