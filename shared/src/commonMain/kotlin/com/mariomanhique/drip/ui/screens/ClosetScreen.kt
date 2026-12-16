package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.GARMENT_SLOTS
import com.mariomanhique.drip.presentation.profile.ProfileViewModel
import com.mariomanhique.drip.ui.LocalBottomBarInset
import com.mariomanhique.drip.ui.OutfitAvatar
import com.mariomanhique.drip.ui.LocalPhotoPicker
import com.mariomanhique.drip.ui.LocalSubjectCutter
import com.mariomanhique.drip.ui.SectionTitle
import com.mariomanhique.drip.resources.Res
import com.mariomanhique.drip.resources.closet_add
import com.mariomanhique.drip.resources.closet_bottom
import com.mariomanhique.drip.resources.closet_add_photo
import com.mariomanhique.drip.resources.closet_change_photo
import com.mariomanhique.drip.resources.closet_generating
import com.mariomanhique.drip.resources.closet_hint2
import com.mariomanhique.drip.resources.closet_try_on
import com.mariomanhique.drip.resources.closet_empty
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
    var trying by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    fun pickModel() = picker.pick { uri -> if (uri != null) { result = null; vm.setModelPhoto(uri) {} } }
    val pageScroll = rememberScrollState()
    val worn = remember { mutableStateMapOf<String, String>() }
    val wornUrls = GARMENT_SLOTS.associateWith { sl -> state.closet.firstOrNull { it.id == worn[sl] }?.url }

    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(pageScroll).padding(16.dp).padding(bottom = LocalBottomBarInset.current + 72.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle(stringResource(Res.string.closet_title))

            Box(Modifier.fillMaxWidth().height(460.dp).clip(RoundedCornerShape(20.dp)).background(androidx.compose.ui.graphics.Color(0xFFEDEBEE))) {
                val shown = result ?: state.modelPhoto
                if (shown != null) coil3.compose.AsyncImage(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else OutfitAvatar(wornUrls, true, Modifier.fillMaxSize().padding(vertical = 12.dp))
                if (trying) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0x88000000)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.CircularProgressIndicator(color = androidx.compose.ui.graphics.Color.White)
                        Text(stringResource(Res.string.closet_generating), color = androidx.compose.ui.graphics.Color.White)
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = false, onClick = { pickModel() }, label = { Text(stringResource(if (state.modelPhoto == null) Res.string.closet_add_photo else Res.string.closet_change_photo)) }, shape = RoundedCornerShape(50), border = null)
                if (state.modelPhoto != null) FilterChip(
                    selected = true, enabled = !trying && worn.isNotEmpty(),
                    onClick = {
                        trying = true; error = null
                        vm.tryOn(worn.values.toList()) { url, err -> trying = false; if (url != null) result = url else error = err }
                    },
                    label = { Text(stringResource(Res.string.closet_try_on)) }, shape = RoundedCornerShape(50), border = null,
                )
            }
            Text(stringResource(Res.string.closet_hint2), style = MaterialTheme.typography.bodySmall)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                GARMENT_SLOTS.forEach { s ->
                    FilterChip(selected = slot == s, onClick = { slot = s }, label = { Text(slotLabel(s)) }, shape = RoundedCornerShape(50), border = null)
                }
            }
            val items = state.closet.filter { it.slot == slot }
            if (items.isEmpty()) Text(stringResource(Res.string.closet_empty))
            items.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { g ->
                        Box(
                            Modifier.weight(1f).height(210.dp).clip(RoundedCornerShape(16.dp))
                                .background(androidx.compose.ui.graphics.Color(0xFFF6EFE6))
                                .then(if (worn[g.slot] == g.id) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier)
                                .combinedClickable(
                                    onClick = {
                                        if (worn[g.slot] == g.id) worn.remove(g.slot) else { worn[g.slot] = g.id; scope.launch { pageScroll.animateScrollTo(0) } }
                                    },
                                    onLongClick = { if (worn[g.slot] == g.id) worn.remove(g.slot); vm.removeGarment(g.id) },
                                ),
                        ) {
                            // Silhouette-shaped soft shadow under the cut-out, like a product shot.
                            coil3.compose.AsyncImage(
                                g.url, null,
                                Modifier.fillMaxSize().padding(18.dp).offset(y = 6.dp).blur(8.dp).graphicsLayer { alpha = 0.25f },
                                contentScale = ContentScale.Fit,
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(androidx.compose.ui.graphics.Color.Black),
                            )
                            coil3.compose.AsyncImage(g.url, null, Modifier.fillMaxSize().padding(18.dp), contentScale = ContentScale.Fit)
                            Text(
                                slotLabel(g.slot).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                                    .background(androidx.compose.ui.graphics.Color(0xFF4A3F4F), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    repeat(2 - row.size) { Box(Modifier.weight(1f)) }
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
