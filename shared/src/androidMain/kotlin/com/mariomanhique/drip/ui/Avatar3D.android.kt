package com.mariomanhique.drip.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.ui.screens.AvatarBody
import com.mariomanhique.drip.ui.screens.InflatedGarment

// Android keeps the pseudo-3D layered preview until a Filament renderer is added.
@Composable
actual fun Avatar3D(worn: Map<String, String?>, showBody: Boolean, modifier: Modifier) {
    var yaw by remember { mutableStateOf(0f) }
    val rad = yaw * 0.0174533f
    Box(
        modifier.pointerInput(Unit) { detectDragGestures { _, d -> yaw = (yaw + d.x * 0.35f).coerceIn(-70f, 70f) } },
        contentAlignment = Alignment.TopCenter,
    ) {
        if (showBody) AvatarBody(rad, Modifier.fillMaxSize())
        listOf(
            Triple("bottom", 150.dp, 195.dp),
            Triple("shoes", 322.dp, 56.dp),
            Triple("top", 54.dp, 170.dp),
            Triple("outer", 48.dp, 180.dp),
        ).forEach { (s, y, h) ->
            val url = worn[s] ?: return@forEach
            InflatedGarment(url, rad, Modifier.padding(top = y).height(h).fillMaxWidth(0.85f))
        }
    }
}
