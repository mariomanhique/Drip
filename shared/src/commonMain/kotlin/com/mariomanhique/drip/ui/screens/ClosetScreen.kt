package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.FloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.GARMENT_SLOTS
import com.mariomanhique.drip.presentation.profile.ProfileViewModel
import com.mariomanhique.drip.ui.LocalBottomBarInset
import com.mariomanhique.drip.ui.LocalPhotoPicker
import com.mariomanhique.drip.ui.LocalSubjectCutter
import com.mariomanhique.drip.ui.SectionTitle
import com.mariomanhique.drip.resources.Res
import com.mariomanhique.drip.resources.closet_add
import com.mariomanhique.drip.resources.closet_bottom
import com.mariomanhique.drip.resources.closet_empty
import com.mariomanhique.drip.resources.closet_hint
import com.mariomanhique.drip.resources.closet_outer
import com.mariomanhique.drip.resources.closet_scanning
import com.mariomanhique.drip.resources.closet_shoes
import com.mariomanhique.drip.resources.closet_title
import com.mariomanhique.drip.resources.closet_top
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
private fun slotLabel(slot: String) = stringResource(
    when (slot) {
        "outer" -> Res.string.closet_outer
        "bottom" -> Res.string.closet_bottom
        "shoes" -> Res.string.closet_shoes
        else -> Res.string.closet_top
    },
)

/** Scan garments (photo + automatic background removal) and preview them stacked as an invisible-body outfit. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClosetScreen(state: DripState, vm: ProfileViewModel = koinViewModel()) {
    val picker = LocalPhotoPicker.current
    val cutter = LocalSubjectCutter.current
    val scope = rememberCoroutineScope()
    var slot by remember { mutableStateOf("top") }
    var busy by remember { mutableStateOf(false) }
    var yaw by remember { mutableStateOf(0f) }
    var pitch by remember { mutableStateOf(0f) }
    val worn = remember { mutableStateMapOf<String, String>() }
    val wornUrls = GARMENT_SLOTS.associateWith { s -> state.closet.firstOrNull { it.id == worn[s] }?.url }

    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = LocalBottomBarInset.current + 72.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle(stringResource(Res.string.closet_title))

            Box(
                Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .pointerInput(Unit) {
                        detectDragGestures { _, d ->
                            yaw = (yaw + d.x * 0.1f).coerceIn(-18f, 18f)
                            pitch = (pitch - d.y * 0.1f).coerceIn(-12f, 12f)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.graphicsLayer { rotationY = yaw; rotationX = pitch; cameraDistance = 14f * density },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    listOf("outer" to 120.dp, "top" to 120.dp, "bottom" to 120.dp, "shoes" to 60.dp).forEachIndexed { i, (s, h) ->
                        val url = wornUrls[s]
                        if (url != null && !(s == "top" && wornUrls["outer"] != null)) {
                            coil3.compose.AsyncImage(
                                url, null,
                                Modifier.height(h).fillMaxWidth(0.7f).padding(top = if (i == 0) 0.dp else 0.dp)
                                    .graphicsLayer { translationX = yaw * (i + 1) * 0.6f; translationY = -pitch * (i + 1) * 0.6f }
                                    .shadow(10.dp, RoundedCornerShape(8.dp), clip = false, ambientColor = androidx.compose.ui.graphics.Color.Black, spotColor = androidx.compose.ui.graphics.Color.Black),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                }
            }
            Text(stringResource(Res.string.closet_hint), style = MaterialTheme.typography.bodySmall)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                GARMENT_SLOTS.forEach { s ->
                    FilterChip(selected = slot == s, onClick = { slot = s }, label = { Text(slotLabel(s)) }, shape = RoundedCornerShape(50), border = null)
                }
            }
            val items = state.closet.filter { it.slot == slot }
            if (items.isEmpty()) Text(stringResource(Res.string.closet_empty))
            items.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { g ->
                        Box(
                            Modifier.weight(1f).height(120.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .then(if (worn[g.slot] == g.id) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
                                .combinedClickable(
                                    onClick = { if (worn[g.slot] == g.id) worn.remove(g.slot) else worn[g.slot] = g.id },
                                    onLongClick = { if (worn[g.slot] == g.id) worn.remove(g.slot); vm.removeGarment(g.id) },
                                ),
                        ) {
                            coil3.compose.AsyncImage(g.url, null, Modifier.padding(6.dp).size(108.dp), contentScale = ContentScale.Fit)
                        }
                    }
                    repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            if (busy) Text(stringResource(Res.string.closet_scanning))
        }
        FloatingActionButton(
            onClick = {
                if (busy) return@FloatingActionButton
                picker.pick { uri ->
                    if (uri == null) return@pick
                    scope.launch {
                        busy = true
                        val cut = cutter?.cutOut(uri) ?: uri
                        vm.addGarment(cut, slot) { busy = false }
                    }
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).padding(bottom = LocalBottomBarInset.current),
        ) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}
