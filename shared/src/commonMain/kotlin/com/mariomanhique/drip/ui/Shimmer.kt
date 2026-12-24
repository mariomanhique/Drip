package com.mariomanhique.drip.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Animated placeholder fill: a soft highlight sweeping across a neutral base. */
fun Modifier.shimmer(): Modifier = composed {
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val hi = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    val t by rememberInfiniteTransition(label = "shimmer").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "shimmerT",
    )
    drawWithContent {
        val w = size.width.coerceAtLeast(1f)
        val x = -w + t * 3f * w
        drawRect(Brush.linearGradient(listOf(base, hi, base), Offset(x, 0f), Offset(x + w, size.height * 0.3f)))
    }
}

@Composable
fun ShimmerBlock(modifier: Modifier) = Box(modifier.shimmer())

/** Placeholder shaped like an OutfitCard, shown while the feed loads. */
@Composable
fun OutfitCardSkeleton() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerBlock(Modifier.size(36.dp).clip(CircleShape))
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                ShimmerBlock(Modifier.width(120.dp).height(12.dp).clip(RoundedCornerShape(6.dp)))
                ShimmerBlock(Modifier.width(70.dp).height(10.dp).clip(RoundedCornerShape(6.dp)))
            }
        }
        ShimmerBlock(Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(RoundedCornerShape(16.dp)))
        ShimmerBlock(Modifier.fillMaxWidth(0.6f).height(12.dp).clip(RoundedCornerShape(6.dp)))
    }
}

/** Thumbnail + two text lines, like a list row. */
@Composable
fun ListRowSkeleton() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ShimmerBlock(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            ShimmerBlock(Modifier.fillMaxWidth(0.7f).height(12.dp).clip(RoundedCornerShape(6.dp)))
            ShimmerBlock(Modifier.fillMaxWidth(0.4f).height(12.dp).clip(RoundedCornerShape(6.dp)))
        }
    }
}

/** Alternating left/right rounded bubbles shown while a conversation loads. */
@Composable
fun ChatSkeleton() {
    val rows = listOf(false to 0.55f, true to 0.4f, false to 0.7f, true to 0.45f, false to 0.5f, true to 0.35f)
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        rows.forEach { (mine, w) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) androidx.compose.foundation.layout.Arrangement.End else androidx.compose.foundation.layout.Arrangement.Start) {
                ShimmerBlock(Modifier.fillMaxWidth(w).height(if (w > 0.6f) 52.dp else 40.dp).clip(RoundedCornerShape(16.dp)))
            }
        }
    }
}

/** Square-tile placeholder grid for profile and closet. */
@Composable
fun GridSkeleton(columns: Int = 3, rows: Int = 3) {
    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
        repeat(rows) {
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                repeat(columns) { ShimmerBlock(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp))) }
            }
        }
    }
}
