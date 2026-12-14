package pl.repsledge

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import kotlin.math.min

enum class ShareStyle(val title: String, val height: Int) {
    NIGHT("Noc", 640), LIME("Limonka", 640), STICKER("Naklejka", 240)
}

/** The preview and PNG are rendered from the same privacy-filtered data. */
class WorkoutArt(context: Context, private val card: WorkoutCard, private val style: ShareStyle) {
    private val face = context.resources.getFont(R.font.barlow_bold_italic)
    private val bold = Typeface.create("sans-serif", Typeface.BOLD)
    private val pen = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ink = Color.rgb(12, 13, 15)
    private val white = Color.rgb(246, 247, 245)
    private val lime = Color.rgb(194, 250, 88)
    private val grey = Color.rgb(178, 184, 192)
    private val dark = style == ShareStyle.NIGHT
    private val main = if (dark) white else ink
    private val accent = if (dark) lime else ink
    private val photo = if (dark) BitmapFactory.decodeResource(context.resources, R.drawable.strength) else null
    private lateinit var canvas: Canvas

    private fun fill(color: Int): Paint {
        pen.color = color
        pen.style = Paint.Style.FILL
        return pen
    }
    private fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = 0f) {
        canvas.drawRoundRect(x, y, x + w, y + h, r, r, fill(color))
    }
    private fun text(value: String, x: Float, y: Float, size: Float, color: Int, width: Float,
                     font: Typeface = face, align: Paint.Align = Paint.Align.LEFT, minimum: Float = 10f) {
        pen.typeface = font
        pen.textSize = size
        pen.textSize = (size * min(1f, width / pen.measureText(value).coerceAtLeast(1f))).coerceAtLeast(minimum)
        pen.textAlign = align
        val label = if (pen.measureText(value) <= width) value else {
            val fit = pen.breakText(value, true, (width - pen.measureText("…")).coerceAtLeast(0f), null)
            value.take(fit).trimEnd { it.isWhitespace() || it.isHighSurrogate() } + "…"
        }
        val left = if (align == Paint.Align.RIGHT) x - width else x
        canvas.withClip(left - 1f, 0f, left + width + 2f, style.height.toFloat()) {
            drawText(label, x, y, fill(color))
        }
    }
    private fun logo(x: Float, y: Float, color: Int, letters: Int) {
        canvas.withTranslation(x,y) {
            scale(.73f, .73f)
            drawPath(PathParser.createPathFromPathData(REPSLEDGE_MARK), fill(color))
        }
        text("REPSLEDGE", x + 28f, y + 17f, 20f, letters, 115f)
    }
    private fun slashes(x: Float, y: Float, h: Float, color: Int, n: Int, width: Float) {
        canvas.withTranslation(x,y) {
            skew(-.36f,0f)
            repeat(n) { i -> rect(i * width * 1.65f, 0f, width, h, color) }
        }
    }

    private fun backdrop() {
        canvas.drawColor(if (dark) ink else lime)
        if (photo != null) {
            val h = 352f
            val w = photo.width * h / photo.height
            val left = (360f-w) * .81f
            canvas.drawBitmap(photo, null, RectF(left, 0f, left+w, h), fill(white))
            pen.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(0xB80C0D0F.toInt(),0x350C0D0F, ink),
                floatArrayOf(0f,.35f,1f), Shader.TileMode.CLAMP)
            rect(0f, 0f, 360f, h, ink)
            pen.shader = null
            pen.shader = LinearGradient(0f,0f,275f,0f,0x990C0D0F.toInt(), Color.TRANSPARENT,Shader.TileMode.CLAMP)
            rect(0f, 0f, 360f, h, ink)
            pen.shader = null
        } else {
            slashes(256f,-5f,350f,0x20161D10, 5,22f)
            slashes(53f,518f,128f,0x17161D10, 12,22f)
        }
    }

    private fun stats(y: Float, foreground: Int, muted: Int) {
        val fields = listOf("CZAS" to card.duration, "SERIE" to card.sets.toString(), "ĆWICZENIA" to card.exercises.toString())
        fields.forEachIndexed { index, (label, value) ->
            val x = listOf(25f, 157f, 245f)[index]
            text(label, x, y, 10.5f, muted, 92f, bold)
            text(value, x, y+34f, 33f, foreground, if (index == 0) 115f else 84f)
        }
    }

    private fun sticker() {
        rect(6f,6f,348f,228f,ink,20f)
        rect(6f,6f,348f,55f,lime,20f)
        rect(6f,36f,348f,25f,lime)
        logo(24f,23f,ink,ink)
        text(if (card.demo) "DEMO" else card.date?.uppercase(polish) ?: "TRENING", 333f,40f,12f,ink,139f,bold,Paint.Align.RIGHT)
        text(card.title.uppercase(polish),25f,100f,32f,white,310f,minimum = 19f)
        text(card.metric.title.uppercase(polish),25f,124f,11f,grey,118f,bold)
        text(card.metric.value,333f,148f,48f,lime,188f,align = Paint.Align.RIGHT)
        slashes(32f,134f,14f,lime,6,6f)
        rect(25f,161f,308f,1f,0xFF353839.toInt())
        stats(183f, white, grey)
    }

    private fun story() {
        backdrop()
        logo(23f,47f,accent,main)
        if (card.date == null) slashes(296f,48f,17f,accent,4,7f)
        else text(card.date.uppercase(polish),337f,63f,12f,main,151f,bold,Paint.Align.RIGHT)
        val rows = card.highlights.take(4)
        val y = if (rows.isEmpty()) 218f else 144f
        text(card.title.uppercase(polish),22f,y,54f,main,312f,minimum = 25f)
        text(card.metric.title.uppercase(polish),25f,y+44f,12f,main,300f,bold)
        text(card.metric.value,20f,y+122f,94f,accent,315f)
        rect(24f,y+145f,312f,1f,if (dark) 0x5EFFFFFF else 0x5E0C0D0F)
        stats(y+173f, main, if (dark) grey else ink)
        if (rows.isNotEmpty()) {
            val height = 50f + rows.size * 39f
            val top = 369f + (206f-height)/2
            rect(15f,top,330f,height, if (dark) 0xFF1F2226.toInt() else ink,14f)
            text("WYBRANE SERIE",29f,top+26f,11f,lime,195f,bold)
            val remaining = card.highlights.size - rows.size
            if (remaining > 0) text("+ ${remaining.exercises()}",330f,top+26f,11f,grey,105f,bold,Paint.Align.RIGHT)
            rows.forEachIndexed { i, row ->
                val baseline = top + 55f + i*39f
                if (i > 0) rect(29f,baseline-24f,301f,.65f,0xFF3B3E41.toInt())
                text(row.name,29f,baseline-3f,13.2f,white,191f,bold,minimum=11.5f)
                text(row.setCount.sets(),29f,baseline+10f,10f,grey,155f,bold)
                text(row.result,330f,baseline+2f,18f,white,98f,align = Paint.Align.RIGHT)
            }
        }
        slashes(30f,590f,14f,accent,5,6f)
        text(if (card.demo) "DEMO  /  DANE PRZYKŁADOWE" else "TRENING ZAPISANY",337f,602f,12f,main,227f,bold,Paint.Align.RIGHT)
    }

    fun render(width: Int = 1080): Bitmap {
        val image = createBitmap(width, width * style.height / 360)
        canvas = Canvas(image)
        canvas.scale(width / 360f, width / 360f)
        if (style == ShareStyle.STICKER) sticker() else story()
        return image
    }
}
