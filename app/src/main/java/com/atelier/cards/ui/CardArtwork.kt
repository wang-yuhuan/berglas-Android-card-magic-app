package com.atelier.cards.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.random.Random
import androidx.compose.ui.unit.dp
import com.atelier.cards.domain.DeckColor

// Shared, deterministic linen embossing. No per-frame noise or bitmap allocation.
internal val linen by lazy {
    val random = Random(52)
    val grain = androidx.core.graphics.createBitmap(128, 128)
    val pixels = IntArray(128 * 128) { index ->
        val x = index % 128
        val y = index / 128
        val weave = when {
            (x + y) % 4 == 0 -> 9
            (x + y) % 4 == 1 -> -8
            else -> 0
        }
        val value = weave + random.nextInt(-12, 13)
        if (value > 0) (value shl 24) or 0xfff4dd else (-value shl 24) or 0x211804
    }
    grain.setPixels(pixels, 0, 128, 0, 0, 128, 128)
    ShaderBrush(ImageShader(grain.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

// Rasterize the soft contact shadow once. Scaling this shared texture is
// inexpensive during the deal and also works on pre-Android 9 devices.
private val paperShade by lazy {
    val bitmap = androidx.core.graphics.createBitmap(232, 312)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    val canvas = android.graphics.Canvas(bitmap)
    paint.setShadowLayer(10f, 3f, 6f, 0x700F0801)
    canvas.drawRoundRect(16f, 16f, 216f, 296f, 8f, 8f, paint)
    paint.setShadowLayer(3f, 0f, 2f, 0x650F0801)
    canvas.drawRoundRect(16f, 16f, 216f, 296f, 8f, 8f, paint)
    bitmap.asImageBitmap()
}

internal fun Modifier.paperShadow() = drawBehind {
    val dx = (size.width * .08f).toInt()
    val dy = (size.height * (16f / 280f)).toInt()
    drawImage(paperShade, dstOffset = IntOffset(-dx, -dy),
        dstSize = IntSize(size.width.toInt() + 2 * dx, size.height.toInt() + 2 * dy))
}

/** The insert flap and back wall share one hinge and one coordinate system. */
@Composable
fun TuckBoxBack(color: DeckColor, bodyHeight: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val flapHeight = bodyHeight * .22f
        val frontWidth = maxWidth - 9.dp // Exclude the right side panel, like BoxFront.
        Box(Modifier.fillMaxSize().padding(end = 9.dp).paperShadow())
        BoxLid(color, Modifier.offset(y = -flapHeight).size(frontWidth, flapHeight)
            .testTag("tuck_lid"))
        BoxInterior(Modifier.fillMaxSize().testTag("tuck_interior"))
    }
}

@Composable
private fun BoxLid(color: DeckColor, modifier: Modifier = Modifier) {
    val ink = if (color == DeckColor.RED) InkRed else InkBlue
    Canvas(modifier.graphicsLayer {
        // The bottom paper crease stays attached even when the flap is tilted backward.
        transformOrigin = TransformOrigin(.5f, 1f)
        rotationX = -38f
        cameraDistance = 28 * density
    }.drawWithCache {
        val w = size.width; val h = size.height
        val shoulder = w * .055f
        val radius = minOf(9.dp.toPx(), h * .19f)
        val tongue = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * .43f)
            quadraticTo(0f, h * .35f, shoulder, h * .29f)
            lineTo(shoulder, radius)
            quadraticTo(shoulder, 0f, shoulder + radius, 0f)
            lineTo(w - shoulder - radius, 0f)
            quadraticTo(w - shoulder, 0f, w - shoulder, radius)
            lineTo(w - shoulder, h * .29f)
            quadraticTo(w, h * .35f, w, h * .43f)
            lineTo(w, h); close()
        }
        val paper = Brush.verticalGradient(
            0f to Color(0xFFFFF8E5), .28f to Color(0xFFE6D9C0), .32f to Color(0xFFFFF1DB),
            .72f to Color(0xFFD1BA93), 1f to Color(0xFF897153))
        onDrawBehind {
            drawPath(tongue, paper)
            drawPath(tongue, linen)
            drawPath(tongue, Color(0xFFB8A88A), style = Stroke(.55.dp.toPx()))
            drawLine(Color.White.copy(alpha = .65f), Offset(shoulder + radius, .8.dp.toPx()),
                Offset(w - shoulder - radius, .8.dp.toPx()), .55.dp.toPx())
            // Thin scored paper folds, not a dark floating drop shadow.
            drawLine(Color(0xFFB1A082).copy(alpha = .5f), Offset(shoulder, h * .31f),
                Offset(w - shoulder, h * .31f), .4.dp.toPx())
            drawLine(ink.copy(alpha = .16f), Offset(1.dp.toPx(), h - 2.dp.toPx()),
                Offset(w - 1.dp.toPx(), h - 2.dp.toPx()), .5.dp.toPx())
            drawLine(Color(0xFF9D8B6D), Offset(0f, h - .35.dp.toPx()),
                Offset(w, h - .35.dp.toPx()), .7.dp.toPx())
        }
    }) { }
}
@Composable
fun BoxInterior(modifier: Modifier = Modifier) {
    Canvas(modifier.drawWithCache {
        val w = size.width - 9.dp.toPx(); val h = size.height
        val shell = Path().apply {
            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(0f, h); close()
        }
        val leftFold = Path().apply {
            moveTo(0f, h * .24f); lineTo(w * .06f, h * .02f); lineTo(w * .17f, h * .08f)
            lineTo(w * .13f, h * .44f); close()
        }
        val rightFold = Path().apply {
            moveTo(w, h * .24f); lineTo(w * .94f, h * .02f); lineTo(w * .83f, h * .08f)
            lineTo(w * .87f, h * .44f); close()
        }
        val inside = Brush.horizontalGradient(listOf(Color(0xFF8E7F65), Color(0xFFD2C5AB), Color(0xFF9F8B6D)))
        onDrawBehind {
            drawPath(shell, inside)
            drawPath(leftFold, Brush.horizontalGradient(listOf(Color(0xFFE0D5BF), Color(0xFFB4A084))))
            drawPath(rightFold, Brush.horizontalGradient(listOf(Color(0xFFAA9679), Color(0xFFDFD3BB))))
            drawLine(Color.White.copy(alpha = .35f), Offset(w * .06f, h * .02f), Offset(w * .13f, h * .44f), .7.dp.toPx())
        }
    }) { }
}

@Composable
fun BoxFront(color: DeckColor, modifier: Modifier = Modifier) {
    val plate = TuckPrint[color]
    val red = color == DeckColor.RED
    Canvas(modifier.drawWithCache {
        val side = 9.dp.toPx()
        val foot = 5.dp.toPx()
        val w = size.width - side
        val h = size.height - foot
        val notch = w * .094f
        val round = w * .012f
        val face = Path().apply {
            moveTo(round, 0f)
            lineTo(w / 2 - notch, 0f)
            cubicTo(w / 2 - notch, notch * .65f, w / 2 + notch, notch * .65f, w / 2 + notch, 0f)
            lineTo(w - round, 0f)
            quadraticTo(w, 0f, w, round)
            lineTo(w, h - round)
            quadraticTo(w, h, w - round, h)
            lineTo(round, h)
            quadraticTo(0f, h, 0f, h - round)
            lineTo(0f, round)
            quadraticTo(0f, 0f, round, 0f)
            close()
        }
        val flank = Path().apply {
            moveTo(w - round, 0f)
            lineTo(size.width, foot)
            lineTo(size.width, size.height - round)
            quadraticTo(size.width, size.height, size.width - round, size.height)
            lineTo(side, size.height)
            lineTo(0f, h - round)
            close()
        }
        val depth = if (red) Color(0xFF380D17) else Color(0xFF08192C)
        val edge = if (red) Color(0xFF732331) else Color(0xFF243851)
        val sideLight = Brush.horizontalGradient(
            0f to depth, .32f to edge, .85f to depth, 1f to edge, startX = w, endX = size.width)
        val bevel = Brush.horizontalGradient(
            0f to Color(0x57FFF1CD), .012f to Color.Transparent,
            .978f to Color.Transparent, .995f to Color(0x540C0301), 1f to Color(0x9EFFF8DD))
        val lip = Brush.verticalGradient(0f to Color(0x60FFEBBF), .13f to Color.Transparent,
            .95f to Color.Transparent, 1f to Color(0x600D0000))
        val artSize = IntSize(w.toInt(), h.toInt())
        onDrawBehind {
            // The bottom of the front panel projects past the inside wall.
            // Keep the top of this contact shadow well below the thumb cut-out.
            drawImage(paperShade,
                dstOffset = IntOffset((-w * .068f).toInt(), (h * .07f).toInt()),
                dstSize = IntSize((w * 1.16f).toInt(), (h * 1.005f).toInt()))
            // Occlusion under the rim follows the sleeve, including the notch.
            translate(top = -w * .009f) { drawPath(face, Color(0x342A130A)) }
            translate(top = -w * .004f) { drawPath(face, Color(0x62211106)) }
            drawPath(flank, sideLight)
            drawPath(flank, linen)
            for (f in listOf(.10f, .13f, .87f, .90f)) {
                drawLine(Color(0xFFB68B50), Offset(w, h * f), Offset(size.width, h * f + foot), w * .003f)
            }
            clipPath(face) {
                drawImage(plate, dstSize = artSize)
                drawRect(linen)
                drawRect(bevel, size = androidx.compose.ui.geometry.Size(w, h))
                drawRect(lip)
            }
            drawPath(face, Color(0xB9FFE7BA), style = Stroke(w * .0025f))
        }
    }) {}
}
