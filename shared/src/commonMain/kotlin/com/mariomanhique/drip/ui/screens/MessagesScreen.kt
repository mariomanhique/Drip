package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.presentation.messages.MessagesViewModel
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.Avatar
import com.mariomanhique.drip.ui.SectionTitle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun InboxScreen(state: DripState, vm: MessagesViewModel = koinViewModel()) {
    val items = state.conversations.filter { !state.isBlocked(it.otherId) && state.user(it.otherId) != null }
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current)) {
        item { Column(Modifier.padding(16.dp)) { SectionTitle(stringResource(Res.string.messages)) } }
        if (items.isEmpty()) item { Text(stringResource(Res.string.messages_empty), Modifier.padding(16.dp)) }
        items(items, key = { it.otherId }) { c ->
            val other = state.user(c.otherId)!!
            val fromMe = c.lastSenderId == state.currentUserId
            Row(
                Modifier.fillMaxWidth().clickable { vm.open(com.mariomanhique.drip.presentation.navigation.Screen.Chat(c.otherId)) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(other, 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(other.displayName.ifBlank { other.handle }, fontWeight = if (c.unread > 0) FontWeight.Bold else FontWeight.SemiBold)
                    Text(
                        (if (fromMe) "You: " else "") + c.lastText,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (c.unread > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (c.unread > 0) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                if (c.unread > 0) Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

@Composable
fun ChatScreen(state: DripState, userId: String, vm: MessagesViewModel = koinViewModel()) {
    DisposableEffect(userId) {
        vm.open(userId)
        onDispose { vm.close() }
    }
    val other = state.user(userId)
    val messages = state.chat
    val unread = state.conversations.firstOrNull { it.otherId == userId }?.unread ?: 0
    LaunchedEffect(unread) { if (unread > 0) vm.read(userId) }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex) }
    var text by remember { mutableStateOf("") }
    val blocked = state.isBlocked(userId)
    val picker = com.mariomanhique.drip.ui.LocalPhotoPicker.current
    var pendingPhoto by remember { mutableStateOf<com.mariomanhique.drip.ui.PickedMedia?>(null) }
    var viewing by remember { mutableStateOf<String?>(null) }
    viewing?.let { url ->
        com.mariomanhique.drip.ui.FullscreenOverlay(onDismiss = { viewing = null }) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).clickable { viewing = null }) {
                coil3.compose.AsyncImage(
                    url, null, Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                )
            }
        }
    }
    pendingPhoto?.let { media ->
        CaptionDialog(media, onCancel = { pendingPhoto = null }, onConfirm = { caption -> pendingPhoto = null; vm.sendPhoto(userId, media.uri, caption) })
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().clickable { vm.openProfile(userId) }.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (other != null) Avatar(other, 36.dp)
            Text(other?.displayName?.ifBlank { other.handle }.orEmpty(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty()) Text(stringResource(Res.string.chat_empty), Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(messages, key = { it.id }) { m ->
                    val mine = m.senderId == state.currentUserId
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        if (m.photoUri != null) Column(
                            Modifier.width(220.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            coil3.compose.AsyncImage(
                                m.photoUri, null, Modifier.size(220.dp, 280.dp).clickable { viewing = m.photoUri },
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                            if (m.text.isNotBlank()) Text(
                                m.text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        } else Text(
                            m.text,
                            Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        if (vm.sendingPhoto) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        if (blocked) {
            Text(stringResource(Res.string.message_blocked), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                androidx.compose.material3.IconButton({ picker.pick { uri -> if (uri != null) pendingPhoto = com.mariomanhique.drip.ui.PickedMedia(uri, false) } }) {
                    Text("📷")
                }
                OutlinedTextField(
                    text, { text = it.take(1000) }, Modifier.weight(1f), maxLines = 4,
                    placeholder = { Text(stringResource(Res.string.message_hint)) },
                    shape = RoundedCornerShape(24.dp),
                )
                Button({ vm.send(userId, text); text = "" }, enabled = text.isNotBlank()) { Text(stringResource(Res.string.message_send)) }
            }
        }
        Spacer(Modifier.size(com.mariomanhique.drip.ui.LocalBottomBarInset.current))
    }
}
