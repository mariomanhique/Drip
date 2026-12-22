package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.mariomanhique.drip.ui.DripAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.isGroupKey
import com.mariomanhique.drip.presentation.messages.MessagesViewModel
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.Avatar
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private fun candidates(state: DripState, exclude: Set<String>): List<String> {
    val meId = state.currentUserId
    return (state.conversations.filter { !it.group }.map { it.otherId } + state.users.map { it.id }.filter { state.isFollowing(it) })
        .distinct().filter { it != meId && it !in exclude && !isGroupKey(it) && state.user(it) != null && !state.isBlocked(it) }
}

@Composable
private fun PersonRow(state: DripState, id: String, checked: Boolean, onToggle: () -> Unit) {
    val u = state.user(id) ?: return
    Row(
        Modifier.fillMaxWidth().clickable { onToggle() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(u, 40.dp)
        Text(u.displayName.ifBlank { u.handle }, Modifier.weight(1f))
        Checkbox(checked, { onToggle() })
    }
}

@Composable
fun NewGroupScreen(state: DripState, vm: MessagesViewModel = koinViewModel()) {
    var name by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(setOf<String>()) }
    val people = remember(state.conversations, state.users) { candidates(state, emptySet()) }
    var creating by remember { mutableStateOf(false) }
    val ready = name.isNotBlank() && picked.size >= 2
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(stringResource(Res.string.group_name_hint)) },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (picked.size < 2) stringResource(Res.string.group_pick_members) else stringResource(Res.string.group_members_count, picked.size + 1),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(people, key = { it }) { id ->
                PersonRow(state, id, id in picked) {
                    picked = if (id in picked) picked - id else if (picked.size < 29) picked + id else picked
                }
            }
        }
        Button({ creating = true; vm.createGroup(name.trim(), picked.toList()) }, Modifier.fillMaxWidth().padding(bottom = 16.dp), enabled = ready && !creating) {
            Text(stringResource(Res.string.group_create))
        }
    }
}

@Composable
fun GroupInfoScreen(state: DripState, gid: String, vm: MessagesViewModel = koinViewModel()) {
    val conv = state.conversations.firstOrNull { it.otherId == gid }
    val meId = state.currentUserId
    val isAdmin = meId in (conv?.admins ?: emptyList())
    var name by remember(conv?.name) { mutableStateOf(conv?.name.orEmpty()) }
    var adding by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val members = conv?.members ?: emptyList()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GroupAvatar(name, 56.dp)
            OutlinedTextField(name, { name = it.take(40) }, Modifier.weight(1f), singleLine = true, enabled = isAdmin)
        }
        if (isAdmin && name.isNotBlank() && name.trim() != conv?.name) TextButton({ vm.updateGroup(gid, name = name.trim()) }) {
            Text(stringResource(Res.string.group_rename))
        }
        if ((conv?.createdAt ?: 0L) > 0L) Text(
            stringResource(Res.string.group_created_on, formatCivilDate(conv!!.createdAt)),
            Modifier.padding(top = 4.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(Res.string.group_members_title) + " · " + members.size,
            Modifier.padding(top = 12.dp, bottom = 4.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
        )
        if (isAdmin && members.size < 30) TextButton({ adding = true }) { Text("+ " + stringResource(Res.string.group_add_members)) }
        LazyColumn(Modifier.weight(1f)) {
            items(members, key = { it }) { id ->
                val u = state.user(id)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (u != null) Avatar(u, 40.dp)
                    Column(Modifier.weight(1f).clickable(enabled = id != meId && u != null) { vm.openProfile(id) }) {
                        Text(if (id == meId) stringResource(Res.string.chat_you) else u?.let { it.displayName.ifBlank { it.handle } }.orEmpty(), fontWeight = FontWeight.SemiBold)
                        if (id in (conv?.admins ?: emptyList())) Text(stringResource(Res.string.group_admin), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    if (isAdmin && id != meId && id !in (conv?.admins ?: emptyList())) TextButton({ vm.updateGroup(gid, promote = listOf(id)) }) {
                        Text(stringResource(Res.string.group_make_admin))
                    }
                    if (isAdmin && id != meId) TextButton({ vm.updateGroup(gid, remove = listOf(id)) }) {
                        Text(stringResource(Res.string.group_remove), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        TextButton({ leaving = true }, Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 16.dp)) {
            Text(stringResource(Res.string.group_leave), color = MaterialTheme.colorScheme.error)
        }
    }

    if (leaving) DripAlertDialog(
        onDismissRequest = { leaving = false },
        text = { Text(stringResource(Res.string.group_leave_confirm)) },
        confirmButton = { TextButton({ leaving = false; vm.updateGroup(gid, leave = true) }) { Text(stringResource(Res.string.group_leave), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ leaving = false }) { Text(stringResource(Res.string.cancel)) } },
    )
    if (adding) {
        var picked by remember { mutableStateOf(setOf<String>()) }
        val people = candidates(state, members.toSet())
        DripAlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(Res.string.group_add_members)) },
            text = {
                LazyColumn(Modifier.height(320.dp)) {
                    items(people, key = { it }) { id -> PersonRow(state, id, id in picked) { picked = if (id in picked) picked - id else picked + id } }
                }
            },
            confirmButton = {
                TextButton({ adding = false; vm.updateGroup(gid, add = picked.toList()) }, enabled = picked.isNotEmpty()) { Text(stringResource(Res.string.group_add_members)) }
            },
            dismissButton = { TextButton({ adding = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

private fun formatCivilDate(ms: Long): String {
    val z = ms / 86_400_000L + 719_468L
    val era = (if (z >= 0) z else z - 146_096L) / 146_097L
    val doe = z - era * 146_097L
    val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    val y = yoe + era * 400 + if (m <= 2) 1 else 0
    return "$d/$m/$y"
}
