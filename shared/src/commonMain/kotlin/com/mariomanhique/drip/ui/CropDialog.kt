package com.mariomanhique.drip.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.mariomanhique.drip.resources.Res
import com.mariomanhique.drip.resources.cancel
import com.mariomanhique.drip.resources.crop_free
import com.mariomanhique.drip.resources.crop_use
import com.mariomanhique.drip.resources.crop_use_video
import org.jetbrains.compose.resources.stringResource
import kotlin.math.max
import kotlin.math.min

/** Full-screen crop editor; [onCrop] receives fractions (0..1) of the image. */
@Composable
fun CropDialog(uri: String, onCancel: () -> Unit, videoFrame: Boolean = false, onCrop: (Float, Float, Float, Float) -> Unit) {
    var imgSize by remember { mutableStateOf<Size?>(null) }
    var aspect by remember { mutableStateOf<Float?>(if (videoFrame) 9f / 16f else 4f / 5f) }
    // Crop rect as fractions of the image, in normalized units.
    var l by remember { mutableStateOf(0f) }
    var t by remember { mutableStateOf(0f) }
    var r by remember { mutableStateOf(1f) }
    var b by remember { mutableStateOf(1f) }

    fun applyAspect(a: Float?) {
        aspect = a
        val s = imgSize ?: return
        if (a == null) { l = 0f; t = 0f; r = 1f; b = 1f; return }
        // Largest centred rect with pixel aspect a (w/h).
        val imgAspect = s.width / s.height
        val w: Float; val h: Float
        if (imgAspect > a) { h = 1f; w = a / imgAspect } else { w = 1f; h = imgAspect / a }
        l = (1f - w) / 2; r = l + w; t = (1f - h) / 2; b = t + h
    }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val density = LocalDensity.current
                val cw = with(density) { maxWidth.toPx() }
                val ch = with(density) { maxHeight.toPx() }
                AsyncImage(
                    uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                    onSuccess = { st ->
                        val sz = st.painter.intrinsicSize
                        if (imgSize == null && sz.width > 0 && sz.height > 0) { imgSize = sz; applyAspect(aspect) }
                    },
                )
                val s = imgSize
                if (s != null) {
                    val scale = min(cw / s.width, ch / s.height)
                    val dw = s.width * scale
                    val dh = s.height * scale
                    val ox = (cw - dw) / 2
                    val oy = (ch - dh) / 2
                    val minFrac = 0.1f
                    Canvas(
                        Modifier.fillMaxSize().pointerInput(aspect, s) {
                            var corner = -1
                            detectDragGestures(
                                onDragStart = { p ->
                                    val pts = listOf(
                                        Offset(ox + l * dw, oy + t * dh), Offset(ox + r * dw, oy + t * dh),
                                        Offset(ox + l * dw, oy + b * dh), Offset(ox + r * dw, oy + b * dh),
                                    )
                                    val hit = 56.dp.toPx()
                                    val idx = pts.indices.minByOrNull { (pts[it] - p).getDistance() }!!
                                    corner = if ((pts[idx] - p).getDistance() < hit) idx else -1
                                },
                                onDrag = { change, d ->
                                    change.consume()
                                    val dx = d.x / dw
                                    val dy = d.y / dh
                                    if (corner < 0) {
                                        val w = r - l; val h = b - t
                                        l = (l + dx).coerceIn(0f, 1f - w); r = l + w
                                        t = (t + dy).coerceIn(0f, 1f - h); b = t + h
                                    } else {
                                        val left = corner % 2 == 0
                                        val top = corner < 2
                                        var nx = (if (left) l else r) + dx
                                        var ny = (if (top) t else b) + dy
                                        nx = nx.coerceIn(0f, 1f); ny = ny.coerceIn(0f, 1f)
                                        val ax = if (left) r else l
                                        val ay = if (top) b else t
                                        var w = max(minFrac, kotlin.math.abs(nx - ax))
                                        var h = max(minFrac, kotlin.math.abs(ny - ay))
                                        aspect?.let { a ->
                                            // Keep pixel aspect: w*dw / (h*dh) == a
                                            h = w * dw / (dh * a)
                                            val maxH = if (top) ay else 1f - ay
                                            val maxW = if (left) ax else 1f - ax
                                            if (h > maxH) { h = maxH; w = h * dh * a / dw }
                                            if (w > maxW) { w = maxW; h = w * dw / (dh * a) }
                                        }
                                        if (left) { l = ax - w; r = ax } else { l = ax; r = ax + w }
                                        if (top) { t = ay - h; b = ay } else { t = ay; b = ay + h }
                                    }
                                },
                            )
                        },
                    ) {
                        val x0 = ox + l * dw; val y0 = oy + t * dh; val x1 = ox + r * dw; val y1 = oy + b * dh
                        val dim = Color.Black.copy(alpha = 0.55f)
                        drawRect(dim, Offset(ox, oy), Size(dw, y0 - oy))
                        drawRect(dim, Offset(ox, y1), Size(dw, oy + dh - y1))
                        drawRect(dim, Offset(ox, y0), Size(x0 - ox, y1 - y0))
                        drawRect(dim, Offset(x1, y0), Size(ox + dw - x1, y1 - y0))
                        drawRect(Color.White, Offset(x0, y0), Size(x1 - x0, y1 - y0), style = Stroke(2.dp.toPx()))
                        for (i in 1..2) {
                            val gx = x0 + (x1 - x0) * i / 3; val gy = y0 + (y1 - y0) * i / 3
                            drawLine(Color.White.copy(alpha = 0.4f), Offset(gx, y0), Offset(gx, y1), 1.dp.toPx())
                            drawLine(Color.White.copy(alpha = 0.4f), Offset(x0, gy), Offset(x1, gy), 1.dp.toPx())
                        }
                        listOf(Offset(x0, y0), Offset(x1, y0), Offset(x0, y1), Offset(x1, y1)).forEach { drawCircle(Color.White, 9.dp.toPx(), it) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (videoFrame) FilterChip(aspect == 9f / 16f, { applyAspect(9f / 16f) }, { Text("9:16") })
                FilterChip(aspect == 4f / 5f, { applyAspect(4f / 5f) }, { Text("4:5") })
                FilterChip(aspect == 1f, { applyAspect(1f) }, { Text("1:1") })
                FilterChip(aspect == null, { applyAspect(null) }, { Text(stringResource(Res.string.crop_free)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onCancel) { Text(stringResource(Res.string.cancel), color = Color.White) }
                Button({ onCrop(l, t, r, b) }, enabled = imgSize != null) { Text(stringResource(if (videoFrame) Res.string.crop_use_video else Res.string.crop_use)) }
            }
        }
    }
}
