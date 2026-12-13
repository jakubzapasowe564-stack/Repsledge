package pl.repsledge

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

val Ink = Color(0xFF0C0D0F)
val Surface1 = Color(0xFF191B1F)
val Surface2 = Color(0xFF25282D)
val Line = Color(0xFF303238)
val Lime = Color(0xFFC2FA58)
val Paper = Color(0xFFF5F6F7)
val Muted = Color(0xFFA3A8B1)
val Danger = Color(0xFFFF827D)
val Amber = Color(0xFFFFCA6C)
val Display = FontFamily(Font(R.font.barlow_bold_italic))
val CardShape = RoundedCornerShape(20.dp)
val FieldShape = RoundedCornerShape(12.dp)
val Outer = PaddingValues(start = 18.dp, end = 18.dp, bottom = 32.dp)
val gap = Arrangement.spacedBy(12.dp)
val palette = darkColorScheme(primary = Lime, onPrimary = Ink, background = Ink,
    surface = Surface1, surfaceContainer = Surface1, surfaceContainerHigh = Surface2,
    onSurface = Paper, onBackground = Paper, onSurfaceVariant = Muted, outline = Line, error = Danger)

@Composable
fun Label(text: String, modifier: Modifier = Modifier, size: Int = 15, color: Color = Paper,
          weight: FontWeight = FontWeight.Normal, lines: Int = Int.MAX_VALUE,
          align: TextAlign = TextAlign.Start, caps: Boolean = false) {
    Text(if (caps) text.uppercase(polish) else text, modifier, color,
        fontSize = size.sp, fontWeight = weight, textAlign = align,
        letterSpacing = (if (caps) 1.15 else if (size >= 19) -0.5 else 0.0).sp,
        lineHeight = (size * 1.27f).sp, maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, size: Int = 22) =
    Label(text, modifier, size, weight = FontWeight.Bold)

@Composable
fun Tiny(text: String, modifier: Modifier = Modifier, color: Color = Muted) =
    Label(text, modifier, 11, color, FontWeight.Bold, caps = true)

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) = Label(text, modifier, 13, Muted)

@Composable
fun Symbol(icon: ImageVector, desc: String? = null, color: Color = Paper, size: Int = 23) =
    Icon(icon, desc, Modifier.size(size.dp), tint = color)

@Composable
fun IconTap(icon: ImageVector, desc: String, color: Color = Paper, bg: Color = Color.Transparent,
            size: Int = 44, iconSize: Int = 23, click: () -> Unit) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg).clickable(role = Role.Button, onClick = click),
        contentAlignment = Alignment.Center) { Symbol(icon, desc, color, iconSize) }
}

@Composable
fun Action(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, secondary: Boolean = false,
           enabled: Boolean = true, danger: Boolean = false, small: Boolean = false, click: () -> Unit) {
    val fg = if (danger) Danger else if (secondary) Paper else Ink
    val bg = if (danger) Danger.copy(.12f) else if (secondary) Surface2 else Lime
    Row(modifier.alpha(if (enabled) 1f else .43f).heightIn(min = if (small) 40.dp else 51.dp)
        .clip(if (small) FieldShape else RoundedCornerShape(15.dp)).background(bg)
        .clickable(enabled, role = Role.Button, onClick = click)
        .padding(horizontal = if (small) 13.dp else 17.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Symbol(icon, color = fg, size = if (small) 18 else 21)
            Spacer(Modifier.width(6.dp))
        }
        Label(text, Modifier.weight(1f, fill = false), if (small) 14 else 16, fg, FontWeight.Bold, align = TextAlign.Center)
    }
}

@Composable
fun Link(text: String, icon: ImageVector? = null, color: Color = Lime, action: () -> Unit) {
    Row(Modifier.clip(FieldShape).clickable(role = Role.Button, onClick = action)
        .heightIn(min = 40.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Symbol(icon, color = color, size = 19)
        Label(text, Modifier.padding(start = 3.dp), 14, color, FontWeight.Bold)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, pad: Int = 16, click: (() -> Unit)? = null,
          content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(CardShape).background(Surface1)
        .then(if (click == null) Modifier else Modifier.clickable(onClick = click))
        .padding(pad.dp), content = content)
}

@Composable
fun Top(title: String, back: (() -> Unit)? = null, end: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(start = if (back == null) 19.dp else 6.dp, end = 11.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconTap(Icons.AutoMirrored.Rounded.ArrowBack, "Wróć", click = back)
        Label(title, Modifier.weight(1f), if (back == null) 28 else 20, weight = FontWeight.Bold, lines = 2)
        end()
    }
}

@Composable
fun Input(value: String, placeholder: String, modifier: Modifier = Modifier,
          number: Boolean = false, multi: Boolean = false, icon: ImageVector? = null,
          change: (String) -> Unit) {
    Row(modifier.fillMaxWidth().clip(FieldShape).background(Surface2).padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Symbol(icon, color = Muted, size = 20)
            Spacer(Modifier.width(9.dp))
        }
        BasicTextField(value, { v ->
            if (number) {
                if (v.matches(Regex("[0-9]{0,6}([.,][0-9]{0,2})?"))) change(v.replace('.', ','))
            } else change(v.take(if (multi) 1000 else 90))
        }, Modifier.weight(1f).semantics { contentDescription = placeholder }.padding(vertical = 14.dp),
            singleLine = !multi, textStyle = TextStyle(color = Paper, fontSize = 16.sp),
            cursorBrush = SolidColor(Lime),
            keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
            decorationBox = { inner ->
                Box { if (value.isEmpty()) Label(placeholder, size = 15, color = Muted, lines = 1); inner() }
            })
    }
}

@Composable
fun Chip(text: String, active: Boolean, click: () -> Unit) {
    Box(Modifier.clip(CircleShape).background(if (active) Lime else Surface2)
        .clickable(role = Role.Button, onClick = click).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Label(text, size = 13, color = if (active) Ink else Paper, weight = FontWeight.SemiBold)
    }
}

@Composable
fun Options(values: List<String>, current: String, action: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        values.forEach { v -> Chip(v, v == current) { action(v) } }
    }
}

@Composable
fun Popup(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.widthIn(max = 470.dp).fillMaxWidth().padding(16.dp).imePadding()
            .clip(CardShape).background(Surface1).verticalScroll(rememberScrollState()).padding(18.dp), gap) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading(title, Modifier.weight(1f), 21)
                IconTap(Icons.Rounded.Close, "Zamknij", size = 38, click = close)
            }
            content()
        }
    }
}

@Composable
fun Confirm(title: String, body: String, label: String, close: () -> Unit, accept: () -> Unit) {
    Popup(title, close) {
        Label(body, color = Muted)
        Action(label, modifier = Modifier.fillMaxWidth(), danger = true, click = accept)
        Action("Anuluj", modifier = Modifier.fillMaxWidth(), secondary = true, click = close)
    }
}

@Composable
fun Empty(icon: ImageVector, title: String, subtitle: String, content: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(20.dp, 26.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = gap) {
        Box(Modifier.size(64.dp).background(Lime.copy(.1f), CircleShape), contentAlignment = Alignment.Center) {
            Symbol(icon, color = Lime, size = 30)
        }
        Label(title, size = 20, weight = FontWeight.Bold, align = TextAlign.Center)
        Label(subtitle, size = 14, color = Muted, align = TextAlign.Center)
        content()
    }
}

@Composable
fun ItemRow(icon: ImageVector, text: String, subtitle: String = "", color: Color = Paper,
            trailing: (@Composable () -> Unit)? = null, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(FieldShape).clickable(onClick = click)
        .heightIn(min = 50.dp).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
        Symbol(icon, color = color, size = 21)
        Column(Modifier.weight(1f)) {
            Label(text, color = color, weight = FontWeight.Medium)
            if (subtitle.isNotBlank()) Hint(subtitle)
        }
        if (trailing == null) Symbol(Icons.Rounded.ChevronRight, color = Muted, size = 20) else trailing()
    }
}

@Composable
fun StatRow(vararg pairs: Pair<String, String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        pairs.forEach { (name, value) ->
            Column(Modifier.weight(1f)) {
                Label(name, size = 12, color = Muted)
                Label(value, size = if (value.length > 9) 15 else 18, weight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun Rule() = HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Line)
