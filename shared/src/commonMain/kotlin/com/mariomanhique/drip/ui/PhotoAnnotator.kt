package com.mariomanhique.drip.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Shadow
import androidx.compose.material3.Text
import coil3.compose.AsyncImage
import kotlin.math.roundToInt

val AnnoColors = listOf(Color.White, Color.Black, Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF0A84FF), Color(0xFFFF2D92))

class AnnoState {
    val strokes = mutableStateListOf<AnnoStroke>()
    val texts = mutableStateListOf<AnnoText>()
    var drawing by mutableStateOf(false)
    var color by mutableStateOf(Color.White)
    var textSize by mutableStateOf(0.06f)
    val isEmpty get() = strokes.isEmpty() && texts.isEmpty()

    fun clear() { strokes.clear(); texts.clear() }

    fun undo() {
        if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) else if (texts.isNotEmpty()) texts.removeAt(texts.lastIndex)
    }

    private var nextId = 0L

    fun addText(text: String) {
        texts.add(AnnoText(++nextId, text, color.toArgb(), textSize, 0.5f, 0.5f))
    }

    fun addStickerImage(url: String) {
        texts.add(AnnoText(++nextId, "", 0, 0.25f, 0.5f, 0.5f, url))
    }

    fun addSticker(emoji: String) {
        texts.add(AnnoText(++nextId, emoji, Color.White.toArgb(), 0.16f, 0.5f, 0.5f))
    }
}

/** The photo shown whole with drawings and draggable text on top, in the same fractions [FaceBlurrer.annotate] uses. */
@Composable
fun AnnotatedPhoto(uri: String, state: AnnoState, modifier: Modifier = Modifier) {
    var ratio by remember(uri) { mutableStateOf<Float?>(null) }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (ratio == null) {
            AsyncImage(
                uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                onSuccess = { s -> val sz = s.painter.intrinsicSize; if (sz.width > 0f && sz.height > 0f) ratio = sz.width / sz.height },
            )
        } else {
            FittedBox(ratio!!) {
                AsyncImage(uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                Overlay(state)
            }
        }
    }
}

@Composable
private fun FittedBox(ratio: Float, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val fitW = if (maxWidth / maxHeight > ratio) maxHeight * ratio else maxWidth
        val fitH = fitW / ratio
        Box(Modifier.size(fitW, fitH).clipToBounds()) { content() }
    }
}

@Composable
private fun Overlay(state: AnnoState) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val current = remember { mutableStateListOf<Offset>() }
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize().onSizeChanged { size = it }) {
        Canvas(Modifier.fillMaxSize()) {
            val h = size.height.toFloat()
            fun draw(points: List<Offset>, color: Color, width: Float) {
                if (points.isEmpty()) return
                val path = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    if (points.size == 1) lineTo(points[0].x + 0.1f, points[0].y) else points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            state.strokes.forEach { s -> draw(s.points.map { Offset(it.first * size.width, it.second * h) }, Color(s.color), s.width * h) }
            draw(current.toList(), state.color, STROKE_FRACTION * h)
        }
        if (state.drawing) Box(
            Modifier.fillMaxSize().pointerInput(size) {
                detectDragGestures(
                    onDragStart = { current.clear(); current.add(it) },
                    onDragEnd = { commit(state, current, size); current.clear() },
                    onDragCancel = { current.clear() },
                ) { change, _ -> change.consume(); current.add(change.position) }
            },
        )
        state.texts.toList().forEach { t ->
            androidx.compose.runtime.key(t.id) {
                val place = Modifier.layout { m, c ->
                    val p = m.measure(androidx.compose.ui.unit.Constraints())
                    layout(c.maxWidth, c.maxHeight) {
                        p.place((t.x * c.maxWidth).roundToInt() - p.width / 2, (t.y * c.maxHeight).roundToInt() - p.height / 2)
                    }
                }.pointerInput(t.id) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val i = state.texts.indexOfFirst { it.id == t.id }
                        if (i >= 0 && size.width > 0) {
                            val c = state.texts[i]
                            state.texts[i] = c.copy(x = (c.x + drag.x / size.width).coerceIn(0f, 1f), y = (c.y + drag.y / size.height).coerceIn(0f, 1f))
                        }
                    }
                }
                if (t.image != null) coil3.compose.AsyncImage(
                    t.image, null, place.size(with(density) { (t.size * size.height).toDp() }),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                ) else Text(
                    t.text, place,
                    style = TextStyle(
                        color = Color(t.color), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        fontSize = with(density) { (t.size * size.height).toSp() },
                        shadow = Shadow(Color.Black.copy(alpha = 0.8f), blurRadius = 8f),
                    ),
                )
            }
        }
    }
}

private const val STROKE_FRACTION = 0.008f

private fun commit(state: AnnoState, points: List<Offset>, size: IntSize) {
    if (points.isEmpty() || size.width == 0) return
    state.strokes.add(AnnoStroke(state.color.toArgb(), STROKE_FRACTION, points.map { it.x / size.width to it.y / size.height }))
}
