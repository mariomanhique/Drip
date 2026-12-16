package com.mariomanhique.drip.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private class Region(val x: Float, val y: Float, val w: Float, val h: Float)

// Anchor boxes as fractions of the figure (width 1, height 1), top-down order of drawing.
private val regions = listOf(
    "bottom" to Region(0.20f, 0.45f, 0.60f, 0.42f),
    "top" to Region(0.14f, 0.17f, 0.72f, 0.36f),
    "outer" to Region(0.08f, 0.16f, 0.84f, 0.46f),
    "shoes" to Region(0.18f, 0.87f, 0.64f, 0.12f),
)

/** A flat mannequin; each worn garment is fitted into the body region of its slot. */
@Composable
fun OutfitAvatar(urls: Map<String, String?>, showBody: Boolean, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.fillMaxHeight().aspectRatio(0.5f)) {
            val density = LocalDensity.current
            val w = maxWidth
            val h = maxHeight
            if (showBody) Canvas(Modifier.fillMaxSize()) {
                val skin = Color(0xFFE3D6CC)
                val cw = size.width
                val ch = size.height
                fun rr(x: Float, y: Float, bw: Float, bh: Float, r: Float) =
                    drawRoundRect(skin, Offset(x * cw, y * ch), Size(bw * cw, bh * ch), CornerRadius(r * cw))
                drawCircle(skin, 0.11f * cw, Offset(0.5f * cw, 0.08f * ch))
                rr(0.45f, 0.12f, 0.10f, 0.05f, 0.04f)
                rr(0.18f, 0.17f, 0.64f, 0.30f, 0.12f)
                rr(0.04f, 0.18f, 0.12f, 0.34f, 0.06f)
                rr(0.84f, 0.18f, 0.12f, 0.34f, 0.06f)
                rr(0.24f, 0.44f, 0.24f, 0.46f, 0.08f)
                rr(0.52f, 0.44f, 0.24f, 0.46f, 0.08f)
            }
            regions.forEach { (slot, r) ->
                val url = urls[slot] ?: return@forEach
                coil3.compose.AsyncImage(
                    url, null,
                    Modifier.offset(w * r.x, h * r.y).size(w * r.w, h * r.h),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}
