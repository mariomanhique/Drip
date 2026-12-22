package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.mariomanhique.drip.ui.DripAlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomanhique.drip.domain.AUDIENCE_CUSTOM
import com.mariomanhique.drip.domain.AUDIENCE_EVERYONE
import com.mariomanhique.drip.domain.AUDIENCE_FOLLOWERS
import com.mariomanhique.drip.domain.AUDIENCE_MUTUAL
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.StoryAudience
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.Avatar
import org.jetbrains.compose.resources.stringResource

/** Pill showing the current story audience; tapping opens the picker. */
@Composable
fun AudienceChip(state: DripState, audience: MutableState<StoryAudience>, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val a = audience.value
    val label = when (a.mode) {
        AUDIENCE_FOLLOWERS -> stringResource(Res.string.audience_followers)
        AUDIENCE_MUTUAL -> stringResource(Res.string.audience_mutual)
        AUDIENCE_CUSTOM -> stringResource(Res.string.audience_custom_n, a.picked.size)
        else -> stringResource(Res.string.audience_everyone)
    }
    Box(
        modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).clickable { open = true }
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) { Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    if (open) AudienceDialog(state, a, onDismiss = { open = false }) { audience.value = it; open = false }
}

@Composable
private fun AudienceDialog(state: DripState, initial: StoryAudience, onDismiss: () -> Unit, onDone: (StoryAudience) -> Unit) {
    val me = state.currentUserId
    var mode by remember { mutableStateOf(initial.mode) }
    var picked by remember { mutableStateOf(initial.picked) }
    val people = remember(state.follows, state.users) {
        val ids = state.follows.filter { it.first == me || it.second == me }.flatMap { listOf(it.first, it.second) }.toSet() - setOfNotNull(me)
        ids.mapNotNull { state.user(it) }.sortedBy { it.displayName.lowercase() }
    }
    DripAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.audience_title)) },
        text = {
            Column {
                listOf(
                    AUDIENCE_EVERYONE to Res.string.audience_everyone,
                    AUDIENCE_FOLLOWERS to Res.string.audience_followers,
                    AUDIENCE_MUTUAL to Res.string.audience_mutual,
                    AUDIENCE_CUSTOM to Res.string.audience_custom,
                ).forEach { (m, res) ->
                    Row(Modifier.fillMaxWidth().clickable { mode = m }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(mode == m, { mode = m })
                        Text(stringResource(res), fontSize = 15.sp)
                    }
                }
                if (mode == AUDIENCE_CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(people, key = { it.id }) { u ->
                            Row(
                                Modifier.fillMaxWidth().clickable { picked = if (u.id in picked) picked - u.id else picked + u.id },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(u.id in picked, { picked = if (it) picked + u.id else picked - u.id })
                                Avatar(u, 28.dp)
                                Text(u.displayName, Modifier.padding(start = 8.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = mode != AUDIENCE_CUSTOM || picked.isNotEmpty(), onClick = { onDone(StoryAudience(mode, if (mode == AUDIENCE_CUSTOM) picked else emptySet())) }) {
                Text(stringResource(Res.string.audience_done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.story_close)) } },
    )
}
