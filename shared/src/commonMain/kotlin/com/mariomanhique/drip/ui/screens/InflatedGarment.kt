package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import coil3.compose.rememberAsyncImagePainter
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

private const val STRIPS = 56

/**
 * Draws a flat cut-out as if it were wrapped around a cylinder (an "inflated" garment) and rotated by [yawRad],
 * so turning it reveals depth and shading instead of just sliding a flat image.
 */
@Composable
fun InflatedGarment(url: String, yawRad: Float, modifier: Modifier = Modifier) {
    val painter = rememberAsyncImagePainter(url)
    Canvas(modifier) {
        val intrinsic = painter.intrinsicSize
        if (!intrinsic.width.isFinite() || !intrinsic.height.isFinite() || intrinsic.width <= 0f || intrinsic.height <= 0f) return@Canvas
        val fit = minOf(size.width / intrinsic.width, size.height / intrinsic.height)
        val dw = intrinsic.width * fit
        val dh = intrinsic.height * fit
        val top = (size.height - dh) / 2f
        val cx = size.width / 2f
        val r = dw / 2f
        val stripW = dw / STRIPS
        for (i in 0 until STRIPS) {
            val u0 = -1f + 2f * i / STRIPS
            val u1 = -1f + 2f * (i + 1) / STRIPS
            val t0 = asin(u0) + yawRad
            val t1 = asin(u1) + yawRad
            val facing = (cos(t0) + cos(t1)) / 2f
            if (facing <= 0.02f) continue
            val x0 = cx + r * sin(t0)
            val x1 = cx + r * sin(t1)
            val wd = x1 - x0
            if (wd <= 0f) continue
            val srcX = (u0 + 1f) / 2f * dw
            val shade = ((1f - facing) * 0.55f).coerceIn(0f, 0.6f)
            clipRect(x0, top, x1 + 0.6f, top + dh) {
                withTransform({
                    translate(x0, top)
                    scale(wd / stripW, 1f, Offset.Zero)
                    translate(-srcX, 0f)
                }) {
                    with(painter) {
                        draw(Size(dw, dh), colorFilter = ColorFilter.tint(Color.Black.copy(alpha = shade), BlendMode.SrcAtop))
                    }
                }
            }
        }
    }
}

/** Neutral mannequin silhouette that the garments are worn on; narrows as it turns with [yawRad]. */
@Composable
fun AvatarBody(yawRad: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val body = Color(0xFFD8D0C4)
        val turn = maxOf(cos(yawRad), 0.35f)
        withTransform({ scale(turn, 1f, Offset(cx, h / 2f)) }) {
            drawCircle(body, radius = h * 0.058f, center = Offset(cx, h * 0.085f))
            drawRoundRect(body, Offset(cx - w * 0.03f, h * 0.12f), Size(w * 0.06f, h * 0.05f), androidx.compose.ui.geometry.CornerRadius(w * 0.02f))
            drawRoundRect(body, Offset(cx - w * 0.19f, h * 0.15f), Size(w * 0.38f, h * 0.34f), androidx.compose.ui.geometry.CornerRadius(w * 0.1f))
            drawRoundRect(body, Offset(cx - w * 0.29f, h * 0.17f), Size(w * 0.08f, h * 0.36f), androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
            drawRoundRect(body, Offset(cx + w * 0.21f, h * 0.17f), Size(w * 0.08f, h * 0.36f), androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
            drawRoundRect(body, Offset(cx - w * 0.18f, h * 0.44f), Size(w * 0.17f, h * 0.5f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
            drawRoundRect(body, Offset(cx + w * 0.01f, h * 0.44f), Size(w * 0.17f, h * 0.5f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
        }
    }
}
