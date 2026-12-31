package com.atelier.cards.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import com.atelier.cards.domain.DeckColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Artwork in print coordinates. Cache one plate per ink, independent of the clock and sleeve motion. */
internal object TuckPrint {
    private val red by lazy { engrave(true) }
    private val blue by lazy { engrave(false) }

    operator fun get(color: DeckColor) = if (color == DeckColor.RED) red else blue

    private fun engrave(red: Boolean): ImageBitmap {
        val bitmap = createBitmap(900, 990)
        val c = Canvas(bitmap)
        c.scale(1.5f, 1.5f)
        val colors = if (red) intArrayOf(0xFF4F101C.toInt(), 0xFF982F3C.toInt(), 0xFF701526.toInt(), 0xFF3E0917.toInt())
            else intArrayOf(0xFF08182C.toInt(), 0xFF244570.toInt(), 0xFF112C4D.toInt(), 0xFF06172A.toInt())
        val enamel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 460f, 730f, colors, floatArrayOf(0f,.32f,.69f,1f), Shader.TileMode.CLAMP)
        }
        val foil = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(45f, 50f, 570f, 420f, intArrayOf(
                0xFFC58A40.toInt(), 0xFFFFE9AC.toInt(), 0xFFBB8438.toInt(),
                0xFFFFE3A2.toInt(), 0xFFD59B4E.toInt()), null, Shader.TileMode.MIRROR)
        }
        val cream = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFF1CB.toInt() }
        val line = Paint(foil).apply { style = Paint.Style.STROKE }
        val fine = Paint(line).apply { strokeWidth = 1.25f; alpha = 185 }
        val relief = Paint(cream).apply { color = 0x650A0000 }
        c.drawPaint(enamel)
        // The rule below the thumb notch follows its curve.
        for ((inset, weight) in listOf(12f to 2f, 19f to 4f, 27f to 1f)) {
            line.strokeWidth = weight
            c.drawPath(Path().apply {
                moveTo(inset, inset)
                lineTo(230f, inset)
                cubicTo(259f, inset+33f, 341f, inset+33f, 370f, inset)
                lineTo(600f-inset, inset)
                lineTo(600f-inset, 660f-inset)
                lineTo(inset, 660f-inset)
                close()
            }, line)
        }
        // Engraved corner fans and mirrored vines.
        for (sx in listOf(1f,-1f)) for (sy in listOf(1f,-1f)) c.withSave {
            scale(sx,sy,300f,330f)
            translate(28f,28f)
            repeat(15) { i ->
                val a = i * PI / 28
                drawLine(0f, 0f, 64f*cos(a).toFloat(), 64f*sin(a).toFloat(), fine)
            }
            line.strokeWidth = 2.4f
            drawArc(-66f,-66f,66f,66f,0f,90f,false,line)
            drawArc(-74f,-74f,74f,74f,0f,90f,false,fine)
            drawCircle(0f,0f,12f,foil)
            drawCircle(0f,0f,9f,enamel)
            withSave {
                rotate(45f)
                drawRect(-4f,-4f,4f,4f,foil)
            }
            drawPath(Path().apply {
                moveTo(0f,180f)
                cubicTo(72f,186f,30f,240f,82f,244f)
                cubicTo(126f,249f,127f,197f,93f,200f)
                cubicTo(68f,201f,72f,230f,89f,223f)
            }, line)
            drawCircle(89f,223f,4.2f,foil)
            repeat(6) { i ->
                withSave {
                    translate(14f + 6f*i, 192f + i*9f)
                    rotate(if (i % 2 == 0) 56f else -58f)
                    drawOval(-3f, -17f, 3f, 2f, foil)
                }
            }
        }
        val text = Paint(cream).apply { textAlign = Paint.Align.CENTER }
        fun label(words: String, y: Float, fontSize: Float, spacing: Float, serif: Boolean) {
            text.typeface = if (serif) Typeface.SERIF else Typeface.SANS_SERIF
            text.textSize = fontSize
            text.letterSpacing = spacing
            text.color = relief.color
            c.drawText(words,301f,y+2f,text)
            text.color = cream.color
            c.drawText(words,300f,y,text)
        }
        label("ATELIER",133f,78f,.088f,true)
        label("P L A Y I N G    C A R D S",177f,17f,.13f,false)
        label("STANDARD   No. 52",550f,31f,.079f,true)
        label("LINEN    •    FINISH",593f,16f,.22f,false)
        for (side in listOf(-1f,1f)) c.withSave {
            scale(side,1f,300f,330f)
            drawLine(63f,352f,136f,352f,fine)
            drawLine(67f,171f,135f,171f,fine)
            drawLine(92f,586f,165f,586f,fine)
            for (i in 0..3) {
                withSave {
                    translate(55f + 20f*i,352f)
                    rotate(45f)
                    val r = if (i == 1) 8f else 4f
                    drawRect(-r,-r,r,r,foil)
                }
            }
        }
        // Interlaced curves surround a letterpress spade.
        c.translate(300f,352f)
        val petals = Path()
        repeat(12) { k ->
            for (i in 0..720) {
                val a = i * PI / 360
                val radius = 130 + 14 * cos(20*a + k*.29) + 4 * sin(k*.8)
                val x = (radius*cos(a)).toFloat()
                val y = (radius*sin(a)).toFloat()
                if (i == 0) petals.moveTo(x,y) else petals.lineTo(x,y)
            }
        }
        c.drawPath(petals,fine)
        c.drawCircle(0f,0f,113f,foil)
        c.drawCircle(0f,0f,107f,enamel)
        c.drawCircle(0f,0f,100f,cream)
        c.drawCircle(0f,0f,93f,fine)
        repeat(72) { i ->
            c.drawLine(0f,81f,0f,90f,fine)
            if (i % 6 == 0) c.drawCircle(0f,86f,2f,foil)
            c.rotate(5f)
        }
        val spade = Path().apply {
            moveTo(0f,-71f)
            cubicTo(-13f,-45f,-62f,-26f,-62f,8f)
            cubicTo(-62f,46f,-23f,53f,-6f,22f)
            cubicTo(-7f,40f,-12f,53f,-26f,61f)
            lineTo(26f,61f)
            cubicTo(12f,53f,7f,40f,6f,22f)
            cubicTo(23f,53f,62f,46f,62f,8f)
            cubicTo(62f,-26f,13f,-45f,0f,-71f)
            close()
        }
        c.drawPath(spade,enamel)
        line.strokeWidth = 2f
        c.drawPath(spade,line)
        c.rotate(45f)
        c.drawRect(-8f,-8f,8f,8f,foil)
        return bitmap.asImageBitmap().also { it.prepareToDraw() }
    }
}
