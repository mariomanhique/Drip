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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.border
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.unit.sp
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
                if (c.unread > 0) Box(
                    Modifier.defaultMinSize(minWidth = 22.dp).height(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(if (c.unread > 99) "99+" else c.unread.toString(), color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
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
    val cutter = com.mariomanhique.drip.ui.LocalSubjectCutter.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var cutting by remember { mutableStateOf(false) }
    val settings = org.koin.compose.koinInject<com.mariomanhique.drip.data.local.SettingsStore>()
    val recentStickers by settings.recentStickers.collectAsState(emptyList())
    val wallpaperIndex by settings.wallpaper(userId).collectAsState(0)
    val wallpaperPhoto by settings.wallpaperPhoto(userId).collectAsState(null)
    var pickingWallpaper by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var pendingPhoto by remember { mutableStateOf<com.mariomanhique.drip.ui.PickedMedia?>(null) }
    var viewing by remember { mutableStateOf<String?>(null) }
    var reactTo by remember { mutableStateOf<String?>(null) }
    reactTo?.let { mid ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { reactTo = null },
            text = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("❤️", "😂", "🔥", "😮", "😢", "👍").forEach { e ->
                        Text(e, Modifier.clickable { vm.react(userId, mid, e); reactTo = null }.padding(4.dp), fontSize = 30.sp)
                    }
                }
            },
            confirmButton = {},
        )
    }
    var showStickers by remember { mutableStateOf(false) }
    var saveSticker by remember { mutableStateOf<String?>(null) }
    saveSticker?.let { url ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { saveSticker = null },
            text = { coil3.compose.AsyncImage(url, null, Modifier.size(160.dp).clip(RoundedCornerShape(14.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop) },
            confirmButton = { androidx.compose.material3.TextButton({ vm.addSticker(url); saveSticker = null }) { Text("Add to favourites") } },
            dismissButton = { androidx.compose.material3.TextButton({ saveSticker = null }) { Text("Close") } },
        )
    }
    val voice = com.mariomanhique.drip.ui.LocalVoiceTools.current
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableStateOf(0L) }
    var playingId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(recording) {
        elapsed = 0
        while (recording) {
            kotlinx.coroutines.delay(200)
            elapsed += 200
            if (elapsed >= com.mariomanhique.drip.ui.MAX_VOICE_MS) {
                recording = false
                voice.stopRecording(true) { uri, ms -> if (uri != null) vm.sendVoice(userId, uri, ms) }
            }
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { voice.stopPlayback(); if (recording) voice.stopRecording(false) { _, _ -> } }
    }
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

    if (pickingWallpaper) androidx.compose.material3.AlertDialog(
        onDismissRequest = { pickingWallpaper = false },
        confirmButton = {},
        title = { Text("Chat wallpaper") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    pickingWallpaper = false
                    picker.pick { uri -> if (uri != null) scope.launch { settings.setWallpaperPhoto(userId, uri) } }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("🖼  Choose a photo") }
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CHAT_WALLPAPERS.forEachIndexed { i, brush ->
                    Box(
                        Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                            .then(if (brush != null) Modifier.background(brush) else Modifier.background(MaterialTheme.colorScheme.surfaceVariant))
                            .then(if (i == wallpaperIndex) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
                            .clickable { scope.launch { settings.setWallpaper(userId, i); settings.setWallpaperPhoto(userId, null) }; pickingWallpaper = false },
                        contentAlignment = Alignment.Center,
                    ) { if (brush == null) Text("∅") }
                }
            }
          }
        },
    )

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().clickable { vm.openProfile(userId) }.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (other != null) Avatar(other, 36.dp)
            Column(Modifier.weight(1f)) {
                Text(other?.displayName?.ifBlank { other.handle }.orEmpty(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                PresenceLine(state.presence[userId], state.activityHidden)
            }
            Box {
                Text("⋮", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { menuOpen = true }.padding(horizontal = 8.dp))
                androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("🎨  Wallpaper") },
                        onClick = { menuOpen = false; pickingWallpaper = true },
                    )
                }
            }
        }
        val lastMineId = messages.lastOrNull { it.senderId == state.currentUserId }?.id
        Box(Modifier.weight(1f).fillMaxWidth().then(CHAT_WALLPAPERS.getOrNull(wallpaperIndex)?.let { Modifier.background(it) } ?: Modifier)) {
            wallpaperPhoto?.let {
                coil3.compose.AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            }
            if (messages.isEmpty()) Text(stringResource(Res.string.chat_empty), Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(messages, key = { _, m -> m.id }) { index, m ->
                    val mine = m.senderId == state.currentUserId
                    val day = com.mariomanhique.drip.ui.formatTimestamp(m.at, "yyyyMMdd")
                    if (index == 0 || com.mariomanhique.drip.ui.formatTimestamp(messages[index - 1].at, "yyyyMMdd") != day) Text(
                        com.mariomanhique.drip.ui.formatTimestamp(m.at, "EEE, d MMM"),
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                      Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                        if (m.stickerUri != null) {
                            if (m.stickerUri.startsWith(EMOJI_STICKER_PREFIX)) Text(m.stickerUri.removePrefix(EMOJI_STICKER_PREFIX), fontSize = 72.sp)
                            else coil3.compose.AsyncImage(
                                m.stickerUri, null,
                                Modifier.size(150.dp).clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = { saveSticker = m.stickerUri }, onLongClick = { reactTo = m.id }),
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                            )
                        } else if (m.audioUri != null) Row(
                            Modifier.widthIn(min = 160.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .combinedClickable(onLongClick = { reactTo = m.id }) {
                                    if (playingId == m.id) voice.stopPlayback()
                                    else {
                                        playingId = m.id
                                        voice.play(m.audioUri) { if (playingId == m.id) playingId = null }
                                    }
                                }.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val tint = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            Text(if (playingId == m.id) "⏸" else "▶", color = tint)
                            Text("🎤 " + com.mariomanhique.drip.ui.formatDuration(m.audioMs), color = tint)
                        } else if (m.photoUri != null) Column(
                            Modifier.width(220.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            coil3.compose.AsyncImage(
                                m.photoUri, null, Modifier.size(220.dp, 280.dp).combinedClickable(onLongClick = { reactTo = m.id }) { viewing = m.photoUri },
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
                                .combinedClickable(onLongClick = { reactTo = m.id }) {}
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                        if (m.reactions.isNotEmpty()) Text(
                            m.reactions.values.groupingBy { it }.eachCount().entries.joinToString(" ") { if (it.value > 1) "${it.key}${it.value}" else it.key },
                            Modifier.padding(top = 2.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 13.sp,
                        )
                        Text(
                            com.mariomanhique.drip.ui.formatTimestamp(m.at, "HH:mm"),
                            Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (mine && m.id == lastMineId && !state.activityHidden && (state.chatReads[userId] ?: 0L) >= m.at) Text(
                            stringResource(Res.string.chat_seen),
                            Modifier.padding(horizontal = 4.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                }
            }
        }
        if (vm.sendingPhoto || cutting) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        if (blocked) {
            Text(stringResource(Res.string.message_blocked), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            if (recording) Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                androidx.compose.material3.TextButton({
                    recording = false
                    voice.stopRecording(false) { _, _ -> }
                }) { Text("✕") }
                Text("🔴 " + com.mariomanhique.drip.ui.formatDuration(elapsed), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Button({
                    recording = false
                    voice.stopRecording(true) { uri, ms -> if (uri != null) vm.sendVoice(userId, uri, ms) }
                }) { Text(stringResource(Res.string.message_send)) }
            } else Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                androidx.compose.material3.IconButton({ showStickers = !showStickers }) { Text(if (showStickers) "⌨️" else "😀") }
                androidx.compose.material3.IconButton({ picker.pick { uri -> if (uri != null) pendingPhoto = com.mariomanhique.drip.ui.PickedMedia(uri, false) } }) {
                    Text("📷")
                }
                OutlinedTextField(
                    text, { text = it.take(1000) }, Modifier.weight(1f), maxLines = 4,
                    placeholder = { Text(stringResource(Res.string.message_hint)) },
                    shape = RoundedCornerShape(24.dp),
                )
                if (text.isBlank()) androidx.compose.material3.IconButton({
                    voice.startRecording { started -> recording = started }
                }) { Text("🎤") }
                else Button({ vm.send(userId, text); text = "" }) { Text(stringResource(Res.string.message_send)) }
            }
        }
        if (showStickers && !blocked) StickerPanel(
            favourites = state.stickers,
            recents = recentStickers,
            onSend = { vm.sendSticker(userId, it); scope.launch { settings.pushRecentSticker(it) }; showStickers = false },
            onCreate = {
                picker.pick { uri ->
                    if (uri == null) return@pick
                    scope.launch {
                        cutting = true
                        val cut = cutter?.cutOut(uri)
                        cutting = false
                        vm.addSticker(cut ?: uri)
                    }
                }
            },
            onRemove = { vm.removeSticker(it.id) },
        )
        Spacer(Modifier.size(com.mariomanhique.drip.ui.LocalBottomBarInset.current))
    }
}

private fun wallpaper(vararg c: Long) = androidx.compose.ui.graphics.Brush.linearGradient(c.map { androidx.compose.ui.graphics.Color(it) })

private val CHAT_WALLPAPERS: List<androidx.compose.ui.graphics.Brush?> = listOf(
    null,
    wallpaper(0xFFFFE0EC, 0xFFFFC2D9),
    wallpaper(0xFFDDEBFF, 0xFFB8D4FF),
    wallpaper(0xFFD9F7E3, 0xFFA8E6C0),
    wallpaper(0xFFFFEBD0, 0xFFFFD0A0),
    wallpaper(0xFFE8DDFF, 0xFFC9B5FF),
    wallpaper(0xFF2B1B4E, 0xFF6B2F7A),
    wallpaper(0xFF0F2027, 0xFF2C5364),
    wallpaper(0xFF232526, 0xFF414345),
)

@Composable
internal fun PresenceLine(seenAt: Long?, hidden: Boolean) {
    if (seenAt == null || hidden) return
    var now by remember { mutableStateOf(kotlin.time.Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); now = kotlin.time.Clock.System.now().toEpochMilliseconds() } }
    val mins = ((now - seenAt) / 60_000).coerceAtLeast(0)
    Text(
        when {
            mins < 2 -> stringResource(Res.string.presence_online)
            mins < 60 -> stringResource(Res.string.presence_minutes, mins.toInt())
            mins < 1440 -> stringResource(Res.string.presence_hours, (mins / 60).toInt())
            else -> stringResource(Res.string.presence_days, (mins / 1440).toInt())
        },
        fontSize = 12.sp,
        color = if (mins < 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
