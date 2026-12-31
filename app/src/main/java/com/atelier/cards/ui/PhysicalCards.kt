package com.atelier.cards.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import android.content.res.AssetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import androidx.compose.ui.zIndex
import com.atelier.cards.R
import com.atelier.cards.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.math.roundToInt

// One clock drives the whole deal. The table commits the final poses once.
class SpreadMotion(cards: List<TableCard>) {
    val start = cards.associateBy { it.id }
    val progress = Animatable(0f)
}

// The first picture is decoded during extraction and shared with the reveal.
// Later faces are loaded on demand. Jobs are scoped to this round.
private class FaceImages(private val assets: AssetManager, private val scope: CoroutineScope) {
    // Limit concurrent PNG work when a table with many revealed cards is restored.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val decoder = Dispatchers.IO.limitedParallelism(2)
    private val jobs = mutableMapOf<PlayingCard, Deferred<ImageBitmap?>>()

    fun load(face: PlayingCard) = jobs.getOrPut(face) {
        scope.async(decoder) {
            try {
                assets.open(face.assetPath).use { stream ->
                    val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()?.also { it.prepareToDraw() }
                }
            } catch (_: java.io.IOException) { null }
        }
    }
}

// Bake the finish once for both the deck and the 52 spread cards. A modest
// oversample keeps the fine lines sharp while pulling the larger boxed deck.
@Composable
private fun printedBack(color: DeckColor, width: Dp): Painter {
    val art = ImageBitmap.imageResource(if (color == DeckColor.RED) R.drawable.back_red else R.drawable.back_blue)
    val pixels = with(LocalDensity.current) { (width.toPx() * 1.25f).roundToInt().coerceIn(1, art.width) }
    return remember(art, color, pixels) {
        val height = (pixels * 1.4f).roundToInt()
        val print = ImageBitmap(pixels, height)
        val tint = if (color == DeckColor.RED) Color(0x46340815) else Color(0x40132846)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(print), Size(pixels.toFloat(), height.toFloat())) {
            drawImage(art, dstSize = IntSize(pixels, height), filterQuality = FilterQuality.Medium)
            // Deepen the ink while preserving white paper and fine engraved lines.
            drawRect(tint, blendMode = BlendMode.Overlay)
            drawRect(Brush.linearGradient(listOf(Color(0x1AFFF4CF), Color.Transparent, Color(0x30200A01))))
            drawRect(linen, alpha = .85f)
        }
        print.prepareToDraw()
        BitmapPainter(print)
    }
}

@Composable
fun PhysicalCards(
    cards: List<TableCard>, color: DeckColor, cardWidth: Dp, interactive: Boolean,
    onReveal: (Int) -> Unit, onSelect: (Int) -> Unit, onMove: (Int, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    target: PlayingCard? = null, spread: SpreadMotion? = null,
) {
    val assets = LocalContext.current.assets
    val scope = rememberCoroutineScope()
    val images = remember(assets) { FaceImages(assets, scope) }
    LaunchedEffect(target) { target?.let { images.load(it) } }
    val alreadyOpen = remember { cards.filter { it.face != null }.map { it.id }.toSet() }
    val back = printedBack(color, cardWidth)
    var activeId by remember { mutableStateOf<Int?>(null) }
    val activeChanged = remember { { id: Int? -> activeId = id } }
    // Evaluated on pick-up/drop or a face change, never for every pointer movement.
    val layers = remember(cards, activeId) { DeckLayers(cards, activeId) }
    BoxWithConstraints(modifier) {
        val tableWidth = constraints.maxWidth.toFloat()
        val tableHeight = constraints.maxHeight.toFloat()
        cards.forEach { card -> key(card.id) {
            MovableCard(card, card.id in alreadyOpen, images, spread, back, cardWidth, tableWidth, tableHeight, interactive,
                layers.covered[card.id], layers.paperCount[card.id], layers.shadow[card.id], activeChanged,
                onReveal, onSelect, onMove)
        } }
    }
}

@Composable
private fun MovableCard(
    card: TableCard, restored: Boolean, images: FaceImages, spread: SpreadMotion?, back: Painter, width: Dp, tableWidth: Float, tableHeight: Float,
    interactive: Boolean, covered: Boolean, paperCount: Int, castsShadow: Boolean, onActive: (Int?) -> Unit,
    onReveal: (Int) -> Unit, onSelect: (Int) -> Unit, onMove: (Int, Float, Float) -> Unit,
) {
    val widthPx = with(LocalDensity.current) { width.toPx() }
    var dragging by remember { mutableStateOf(false) }
    val localX = remember { mutableFloatStateOf(card.x) }
    val localY = remember { mutableFloatStateOf(card.y) }
    val latest by rememberUpdatedState(card)
    val select by rememberUpdatedState(onSelect)
    val reveal by rememberUpdatedState(onReveal)
    val move by rememberUpdatedState(onMove)
    val active by rememberUpdatedState(onActive)
    val scope = rememberCoroutineScope()
    val departure = remember { Animatable(0f) }
    var departing by remember { mutableStateOf(false) }
    var destination by remember { mutableStateOf(card.x to card.y) }
    // Local pointer state is read only by the render layer. Commit once on release/cancellation.
    // Keep the ViewModel and the other 51 cards out of the drag loop.
    val finish = remember(widthPx, tableWidth, tableHeight) { {
        if (dragging) {
            destination = OffscreenPlacement.destination(localX.floatValue, localY.floatValue,
                widthPx / tableWidth / 2, widthPx * .7f / tableHeight)
            departing = destination != (localX.floatValue to localY.floatValue)
            if (departing) scope.launch {
                departure.snapTo(0f)
                departure.animateTo(1f, tween(160, easing = LinearOutSlowInEasing))
                departing = false
            }
            move(card.id, destination.first, destination.second)
            dragging = false
            active(null)
        }
    } }
    // A spread can interrupt a slide off the edge.
    if (departing && spread != null) SideEffect { departing = false }
    Box(Modifier.size(width, width * 1.4f).zIndex(card.z.toFloat())
        .graphicsLayer {
            // Position and deal share a single layer. Preserve subpixel movement
            // without re-running placement for this card on each pointer event.
            var x = card.x
            var y = card.y
            var angleDelta = 0f
            when {
                spread != null -> {
                    val from = spread.start.getValue(card.id)
                    val t = ((spread.progress.value - card.z * (.35f / 51f)) / .65f).coerceIn(0f, 1f)
                    val remaining = 1f - FastOutSlowInEasing.transform(t)
                    x += (from.x - x) * remaining
                    y += (from.y - y) * remaining
                    angleDelta = (from.angle - card.angle) * remaining
                }
                dragging -> {
                    x = localX.floatValue
                    y = localY.floatValue
                }
                departing -> {
                    x = localX.floatValue + (destination.first - localX.floatValue) * departure.value
                    y = localY.floatValue + (destination.second - localY.floatValue) * departure.value
                }
            }
            translationX = x * tableWidth - size.width / 2
            translationY = y * tableHeight - size.height / 2
            rotationZ = angleDelta
        }
        .testTag("physical_card_${card.id}")
        .semantics { contentDescription = "纸牌 ${card.id + 1}，${card.face?.displayName ?: "背面"}" }
        .pointerInput(card.id, interactive) {
            if (interactive) detectTapGestures(onTap = { select(card.id) },
                onDoubleTap = { reveal(card.id) })
        }
        .pointerInput(card.id, interactive, tableWidth, tableHeight, widthPx) {
            if (interactive) try {
                detectDragGestures(
                    onDragStart = {
                        localX.floatValue = latest.x; localY.floatValue = latest.y
                        dragging = true; active(card.id); select(card.id)
                    },
                    onDragEnd = finish, onDragCancel = finish,
                    onDrag = { change, amount ->
                        change.consume()
                        localX.floatValue += amount.x / tableWidth
                        localY.floatValue += amount.y / tableHeight
                    })
            } finally { finish() }
        }) {
        if (covered && !dragging) {
            if (paperCount > 0) PaperEdge(card.angle, castsShadow, paperCount, tableWidth, tableHeight)
        } else PhysicalCardSurface(card.face, restored, images, card.angle, back, dragging, castsShadow, Modifier.fillMaxSize())
    }
}

@Composable
private fun PaperEdge(angle: Float, bottom: Boolean, count: Int, tableWidth: Float, tableHeight: Float) {
    Canvas(Modifier.fillMaxSize()
        .graphicsLayer { rotationZ = angle; rotationX = 4f }
        .then(if (bottom) Modifier.paperShadow() else Modifier)
        .drawWithCache {
            val paper = Brush.horizontalGradient(
                0f to Color(0xFFAE9B7C), .1f to Color(0xFFE4D9C7),
                .46f to Color(0xFFFBF3DF), 1f to Color(0xFFC6B79C))
            val radius = CornerRadius(6.dp.toPx())
            val thickness = (count - 1) * tableHeight * TableCard.STEP_Y
            val offset = (count - 1) * tableWidth * TableCard.STEP_X
            // One solid base with a repeating paper grain. No full-card
            // overdraw for the hidden middle cards, even during extraction.
            val grain = Brush.verticalGradient(
                0f to Color(0x70917B5E), .32f to Color(0x08FFF9E9), 1f to Color(0x84FFFAE7),
                endY = maxOf(2.4f, tableHeight * TableCard.STEP_Y * 2f), tileMode = TileMode.Repeated)
            val outline = Stroke(.4.dp.toPx())
            onDrawBehind {
                drawRoundRect(paper, cornerRadius = radius)
                clipRect(top = (size.height - thickness - 12.dp.toPx()).coerceAtLeast(0f)) {
                    drawRoundRect(grain, cornerRadius = radius)
                }
                drawRoundRect(Color(0xFFAA9C85), cornerRadius = radius, style = outline)
                if (count > 5) {
                    val strip = Offset(-offset / 2, -thickness / 2)
                    clipRect(left = strip.x, top = strip.y, right = 10.dp.toPx()) {
                        drawRoundRect(paper, strip, cornerRadius = radius)
                        drawRoundRect(grain, strip, cornerRadius = radius)
                    }
                }
            }
        }) {}
}

@Composable
private fun PhysicalCardSurface(
    face: PlayingCard?, restored: Boolean, images: FaceImages, angle: Float, back: Painter,
    dragging: Boolean, castsShadow: Boolean, modifier: Modifier,
) {
    val flip = remember { Animatable(if (restored) 1f else 0f) }
    var bitmap by remember(face) { mutableStateOf<ImageBitmap?>(null) }
    var loadFailed by remember(face) { mutableStateOf(false) }
    LaunchedEffect(face) {
        if (face != null) {
            bitmap = images.load(face).await()
            loadFailed = bitmap == null
            if (!restored) flip.animateTo(1f, tween(420, easing = CubicBezierEasing(.38f, 0f, .22f, 1f)))
        }
    }
    val front by remember { derivedStateOf { flip.value >= .5f } }
    val lift = animateFloatAsState(if (dragging) 1f else 0f, tween(125), label = "card lift")
    val shape = remember { RoundedCornerShape(6.dp) }
    // Edge, artwork and shadow rotate as a single piece of paper. Switching
    // the texture edge-on avoids a mirrored face or a stationary blank card.
    Box(modifier.graphicsLayer {
        val arc = sin(flip.value * Math.PI).toFloat()
        rotationZ = angle + lift.value * 1.8f
        rotationX = 4f - lift.value * 6f
        rotationY = flip.value * 180f - if (front) 180f else 0f
        cameraDistance = 24 * density
        translationY = -(arc * 12f + lift.value * 3f) * density
        scaleX = 1f + lift.value * .035f + arc * .075f
        scaleY = scaleX
        shadowElevation = (lift.value * 16f + arc * 17f) * density
        ambientShadowColor = Color.Black.copy(alpha = .30f)
        spotShadowColor = Color.Black.copy(alpha = .42f)
        this.shape = shape
    }.then(if (castsShadow) Modifier.paperShadow() else Modifier)) {
        Canvas(Modifier.fillMaxSize().drawWithCache {
            val cut = Brush.horizontalGradient(listOf(Color(0xFF988464), Color(0xFFEEE5D2), Color(0xFF887659)))
            val d = .65.dp.toPx()
            val edge = Stroke(d * 2f)
            onDrawBehind {
                drawRoundRect(cut, Offset(d, d * 2.4f), Size(size.width - d * 2, size.height - d * 2),
                    cornerRadius = CornerRadius(6.dp.toPx() - d), style = edge)
            }
        }) {}
        Box(Modifier.fillMaxSize().graphicsLayer {
            this.shape = shape
            clip = true
        }.drawWithCache {
            val bevel = Brush.verticalGradient(listOf(Color(0xEEFFFFF7), Color(0x68F8ECD4), Color(0x8B7E6546)))
            val edge = Stroke(size.width * .0048f)
            val ivory = Brush.linearGradient(listOf(Color(0x12FFEED0), Color.Transparent, Color(0x1C775832)))
            onDrawWithContent {
                drawContent()
                if (front) {
                    drawRect(ivory)
                    drawRect(linen, alpha = .58f)
                }
                drawRoundRect(bevel, cornerRadius = CornerRadius(6.dp.toPx()), style = edge)
            }
        }) {
            if (!front) Image(back, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            else when {
                loadFailed -> Box(Modifier.fillMaxSize().background(Ivory), contentAlignment = Alignment.Center) {
                    Text(face?.displayName.orEmpty(), color = Felt)
                }
                bitmap == null -> Image(back, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                else -> bitmap?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
            }
            // The reflection only changes layer opacity. Do not re-record
            // the artwork or texture display list during a lift or turnover.
            Canvas(Modifier.fillMaxSize().graphicsLayer {
                alpha = maxOf(lift.value, sin(flip.value * Math.PI).toFloat())
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }.drawWithCache {
                val reflection = Brush.linearGradient(
                    0f to Color.Transparent, .27f to Color(0x33FFF7DF),
                    .48f to Color.Transparent, 1f to Color(0x20291C0B))
                onDrawBehind { drawRect(reflection) }
            }) {}
        }
    }
}
