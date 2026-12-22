package com.mariomanhique.drip.ui.screens

import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.Avatar
import com.mariomanhique.drip.ui.SectionTitle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SearchScreen(state: DripState, vm: com.mariomanhique.drip.presentation.feed.SearchViewModel = koinViewModel()) {
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim().removePrefix("@").lowercase()
    val results = remember(q, state.users, state.currentUserId) {
        if (q.isEmpty()) emptyList()
        else state.users
            .filter { it.id != state.currentUserId && !state.isBlocked(it.id) }
            .filter { it.handle.lowercase().contains(q) || it.displayName.lowercase().contains(q) }
            .sortedBy { u ->
                // Prefix matches first, then alphabetical.
                if (u.handle.lowercase().startsWith(q) || u.displayName.lowercase().startsWith(q)) 0 else 1
            }
            .take(50)
    }
    val uid = state.currentUserId.orEmpty()
    val recentIds by vm.recentIds(uid).collectAsState(emptyList())
    val recentUsers = remember(recentIds, state.users) {
        recentIds.mapNotNull { id -> state.users.firstOrNull { it.id == id } }
            .filter { !state.isBlocked(it.id) }
    }
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current),
    ) {
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(stringResource(Res.string.search))
                OutlinedTextField(
                    query, { query = it },
                    Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(Res.string.search_hint)) },
                    leadingIcon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Search, null) },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                    singleLine = true,
                )
            }
        }
        if (q.isNotEmpty() && results.isEmpty()) item { Text(stringResource(Res.string.search_empty), Modifier.padding(16.dp)) }
        if (q.isEmpty() && recentUsers.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.search_recent), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                TextButton({ vm.clear(uid) }) { Text(stringResource(Res.string.search_clear)) }
            }
        }
        val shown = if (q.isEmpty()) recentUsers else results
        items(shown, key = { it.id }) { u ->
            Row(
                Modifier.fillMaxWidth().clickable { vm.select(uid, u.id) }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(u, 44.dp)
                Column(Modifier.weight(1f)) {
                    Text(u.handle, fontWeight = FontWeight.SemiBold)
                    if (u.displayName.isNotBlank()) Text(u.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (q.isEmpty()) TextButton({ vm.remove(uid, u.id) }) { androidx.compose.material3.Icon(Icons.Filled.Close, null) }
            }
        }
    }
}
