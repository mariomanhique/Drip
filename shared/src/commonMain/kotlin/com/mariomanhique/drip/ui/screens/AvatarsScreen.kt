package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.presentation.profile.ProfileViewModel
import com.mariomanhique.drip.resources.Res
import com.mariomanhique.drip.resources.avatars_add
import com.mariomanhique.drip.resources.avatars_empty
import com.mariomanhique.drip.resources.avatars_hint
import com.mariomanhique.drip.resources.avatars_scanning
import com.mariomanhique.drip.resources.avatars_title
import com.mariomanhique.drip.ui.LocalBottomBarInset
import com.mariomanhique.drip.ui.LocalPhotoPicker
import com.mariomanhique.drip.ui.LocalSubjectCutter
import com.mariomanhique.drip.ui.SectionTitle
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Manage the full-body photos (background removed) used for virtual try-on. Tap to use, long-press to delete. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AvatarsScreen(state: DripState, vm: ProfileViewModel = koinViewModel()) {
    val picker = LocalPhotoPicker.current
    val cutter = LocalSubjectCutter.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = LocalBottomBarInset.current + 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionTitle(stringResource(Res.string.avatars_title))
        Text(stringResource(Res.string.avatars_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilterChip(
            selected = true, enabled = !busy,
            onClick = {
                picker.pick { uri ->
                    if (uri != null) scope.launch {
                        busy = true
                        val cut = cutter?.cutOut(uri) ?: uri
                        vm.addAvatar(cut) { busy = false }
                    }
                }
            },
            label = { Text(stringResource(if (busy) Res.string.avatars_scanning else Res.string.avatars_add)) },
            shape = RoundedCornerShape(50), border = null,
        )
        if (state.avatars.isEmpty()) Text(stringResource(Res.string.avatars_empty), style = MaterialTheme.typography.bodyMedium)
        state.avatars.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { a ->
                    val active = state.modelPhoto == a.url || (state.modelPhoto != null && state.modelPhoto.substringBefore('?') == a.url.substringBefore('?'))
                    Box(
                        Modifier.weight(1f).aspectRatio(0.6f).clip(RoundedCornerShape(16.dp)).background(androidx.compose.ui.graphics.Color(0xFFEDEBEE))
                            .then(if (active) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier)
                            .combinedClickable(onClick = { vm.selectAvatar(a) }, onLongClick = { vm.removeAvatar(a.id, active) }),
                    ) { coil3.compose.AsyncImage(a.url, null, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit) }
                }
                repeat(2 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
