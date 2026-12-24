package com.mariomanhique.drip.ui.screens

import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Surface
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
import com.mariomanhique.drip.resources.theme_default
import com.mariomanhique.drip.resources.choose_photo
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.Avatar
import com.mariomanhique.drip.ui.SectionTitle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(state: DripState, vm: MessagesViewModel = koinViewModel()) {
    val settings = org.koin.compose.koinInject<com.mariomanhique.drip.data.local.SettingsStore>()
    val favorites by settings.favoriteChats.collectAsState(emptySet())
    val pinned by settings.pinnedChats.collectAsState(emptyList())
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var filter by remember { mutableStateOf(0) }
    var actions by remember { mutableStateOf<String?>(null) }
    val items = state.conversations.filter { it.group || (!state.isBlocked(it.otherId) && state.user(it.otherId) != null) }
        .filter { when (filter) { 1 -> it.unread > 0; 2 -> it.otherId in favorites; else -> true } }
        .sortedByDescending { it.otherId in pinned }
    var deleting by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val q = query.trim().removePrefix("@").lowercase()
    val people = if (q.isEmpty()) emptyList() else state.users.filter {
        it.id != state.currentUserId && !state.isBlocked(it.id) &&
            (it.handle.lowercase().contains(q) || it.displayName.lowercase().contains(q))
    }.take(30)
    actions?.let { id ->
        com.mariomanhique.drip.ui.DripAlertDialog(
            onDismissRequest = { actions = null },
            confirmButton = {},
            text = {
                @Composable
                fun row(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Icon(icon, null, tint = color)
                        Spacer(Modifier.width(16.dp))
                        Text(label, fontSize = 16.sp, color = color)
                    }
                }
                val on = MaterialTheme.colorScheme.onSurface
                Column(Modifier.fillMaxWidth()) {
                    row(androidx.compose.material.icons.Icons.Filled.PushPin, stringResource(if (id in pinned) Res.string.inbox_unpin else Res.string.inbox_pin), on) { scope.launch { settings.togglePinnedChat(id) }; actions = null }
                    row(androidx.compose.material.icons.Icons.Filled.Star, stringResource(if (id in favorites) Res.string.inbox_unfavorite else Res.string.inbox_favorite), on) { scope.launch { settings.toggleFavoriteChat(id) }; actions = null }
                    row(androidx.compose.material.icons.Icons.Filled.Delete, stringResource(Res.string.chat_delete_chat), MaterialTheme.colorScheme.error) { actions = null; deleting = id }
                }
            },
        )
    }
    deleting?.let { id ->
        com.mariomanhique.drip.ui.DripAlertDialog(
            onDismissRequest = { deleting = null },
            text = { Text(stringResource(Res.string.chat_delete_chat_confirm)) },
            confirmButton = { androidx.compose.material3.TextButton({ vm.clearChat(id); deleting = null }) { Text(stringResource(Res.string.chat_delete_chat), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { androidx.compose.material3.TextButton({ deleting = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current)) {
        item {
            androidx.compose.foundation.text.BasicTextField(
                query, { query = it.take(40) },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text(stringResource(Res.string.search_hint), fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            inner()
                        }
                        if (query.isNotEmpty()) androidx.compose.material3.Icon(
                            Icons.Filled.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp).clickable { query = "" },
                        )
                    }
                },
            )
        }
        if (q.isEmpty()) item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Res.string.inbox_filter_all, Res.string.inbox_filter_unread, Res.string.inbox_filter_favorites).forEachIndexed { i, r ->
                    androidx.compose.material3.FilterChip(filter == i, { filter = i }, { Text(stringResource(r)) }, shape = androidx.compose.foundation.shape.RoundedCornerShape(50), border = null)
                }
            }
        }
        if (q.isNotEmpty()) {
            if (people.isEmpty()) item { Text(stringResource(Res.string.search_empty), Modifier.padding(16.dp)) }
            items(people, key = { "u" + it.id }) { u ->
                Row(
                    Modifier.fillMaxWidth().clickable { query = ""; vm.open(com.mariomanhique.drip.presentation.navigation.Screen.Chat(u.id)) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OnlineAvatar(u, 48.dp, state.presence[u.id], state.activityHidden)
                    Column(Modifier.weight(1f)) {
                        Text(u.displayName.ifBlank { u.handle }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text("@" + u.handle, maxLines = 1, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            return@LazyColumn
        }
        if (items.isEmpty() && "inbox" !in state.loaded) items(7) { com.mariomanhique.drip.ui.ListRowSkeleton() }
        else if (items.isEmpty()) item { Text(stringResource(when (filter) { 1 -> Res.string.inbox_no_unread; 2 -> Res.string.inbox_no_favorites; else -> Res.string.messages_empty }), Modifier.padding(16.dp)) }
        items(items, key = { it.otherId }) { c ->
            val other = state.user(c.otherId)
            val fromMe = c.lastSenderId == state.currentUserId
            val dismiss = androidx.compose.material3.rememberSwipeToDismissBoxState(confirmValueChange = {
                if (it == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) deleting = c.otherId
                false
            })
            androidx.compose.material3.SwipeToDismissBox(
                state = dismiss,
                enableDismissFromStartToEnd = false,
                backgroundContent = {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.error).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(28.dp))
                    }
                },
            ) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).combinedClickable(onLongClick = { actions = c.otherId }) { vm.open(com.mariomanhique.drip.presentation.navigation.Screen.Chat(c.otherId)) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (c.group) GroupAvatar(c.name, 48.dp) else OnlineAvatar(other!!, 48.dp, state.presence[c.otherId], state.activityHidden)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text((if (c.otherId in pinned) "📌 " else "") + (if (c.otherId in favorites) "★ " else "") + if (c.group) c.name else other!!.displayName.ifBlank { other.handle }, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (c.unread > 0) FontWeight.Bold else FontWeight.SemiBold)
                        if (c.lastAt > 0) {
                            val nowMs = kotlin.time.Clock.System.now().toEpochMilliseconds()
                            val day = com.mariomanhique.drip.ui.formatTimestamp(c.lastAt, "yyyyMMdd")
                            val label = when (day) {
                                com.mariomanhique.drip.ui.formatTimestamp(nowMs, "yyyyMMdd") -> com.mariomanhique.drip.ui.formatTimestamp(c.lastAt, "HH:mm")
                                com.mariomanhique.drip.ui.formatTimestamp(nowMs - 86_400_000L, "yyyyMMdd") -> stringResource(Res.string.chat_yesterday)
                                else -> com.mariomanhique.drip.ui.formatTimestamp(c.lastAt, "dd/MM/yy")
                            }
                            Text(label, Modifier.padding(start = 8.dp), fontSize = 12.sp, color = if (c.unread > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    var now by remember { mutableStateOf(kotlin.time.Clock.System.now().toEpochMilliseconds()) }
                    val typedAt = if (c.group) null else state.typingAt[c.otherId]
                    if (typedAt != null) LaunchedEffect(typedAt) { while (true) { kotlinx.coroutines.delay(1_000); now = kotlin.time.Clock.System.now().toEpochMilliseconds() } }
                    val typing = typedAt != null && !state.activityHidden && kotlin.math.abs(now - typedAt) < 7_000
                    if (typing) Text(stringResource(Res.string.chat_typing), maxLines = 1, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    else Text(
                        (if (fromMe) "You: " else if (c.group && c.lastSenderName.isNotBlank()) c.lastSenderName + ": " else "") + c.lastText,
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
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ChatScreen(state: DripState, userId: String, vm: MessagesViewModel = koinViewModel()) {
    val themeSettings = org.koin.compose.koinInject<com.mariomanhique.drip.data.local.SettingsStore>()
    val themeIndex by themeSettings.chatTheme(userId).collectAsState(0)
    val base = MaterialTheme.colorScheme
    val scheme = CHAT_THEMES.getOrNull(themeIndex)?.let { t ->
        base.copy(
            primary = Color(t.primary), onPrimary = Color(t.onPrimary), tertiary = Color(t.primary),
            background = Color(t.background), surface = Color(t.background),
            surfaceContainerLowest = Color(t.background), surfaceContainerLow = Color(t.background), surfaceContainer = Color(t.background),
            surfaceContainerHigh = Color(t.background), surfaceContainerHighest = Color(t.bubble),
            surfaceVariant = Color(t.bubble), onBackground = Color(t.text), onSurface = Color(t.text),
            onSurfaceVariant = Color(t.text).copy(alpha = 0.65f), outline = Color(t.text).copy(alpha = 0.4f),
        )
    } ?: base
    com.mariomanhique.drip.ui.StatusBarIcons(
        darkIcons = scheme.background.luminance() > 0.5f,
        restoreDarkIcons = base.background.luminance() > 0.5f,
    )
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        ChatScreenBody(state, userId, themeIndex, base, vm)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun ChatScreenBody(state: DripState, userId: String, themeIndex: Int, baseScheme: androidx.compose.material3.ColorScheme, vm: MessagesViewModel) {
    DisposableEffect(userId) {
        vm.open(userId)
        onDispose { vm.close() }
    }
    val other = state.user(userId)
    val isGroup = com.mariomanhique.drip.domain.isGroupKey(userId)
    val groupConv = if (isGroup) state.conversations.firstOrNull { it.otherId == userId } else null
    fun nameOf(id: String) = state.user(id)?.let { u -> u.displayName.ifBlank { u.handle } } ?: ""
    val allMessages = state.chat
    var chatLimit by remember(userId) { mutableStateOf(30) }
    val messages = allMessages.takeLast(chatLimit)
    val unread = state.conversations.firstOrNull { it.otherId == userId }?.unread ?: 0
    LaunchedEffect(unread) { if (unread > 0) vm.read(userId) }
    val listState = rememberLazyListState()
    LaunchedEffect(allMessages.size) { if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex, Int.MAX_VALUE / 2) }
    LaunchedEffect(listState, userId) {
        var armed = false
        androidx.compose.runtime.snapshotFlow { listState.firstVisibleItemIndex }.collect { i ->
            if (i > 0) armed = true
            if (i == 0 && armed && chatLimit < state.chat.size) { armed = false; chatLimit += 30 }
        }
    }
    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow { listState.layoutInfo.viewportSize.height }.collect { h ->
            if (h > 0 && listState.layoutInfo.totalItemsCount > 0) {
                kotlinx.coroutines.delay(60)
                listState.scrollToItem(listState.layoutInfo.totalItemsCount - 1, Int.MAX_VALUE / 2)
            }
        }
    }
    var text by remember { mutableStateOf("") }
    LaunchedEffect(text) {
        if (text.isBlank()) { vm.setTyping(userId, false); return@LaunchedEffect }
        vm.setTyping(userId, true)
        while (true) { kotlinx.coroutines.delay(4_000); vm.setTyping(userId, true) }
    }
    androidx.compose.runtime.DisposableEffect(userId) { onDispose { vm.setTyping(userId, false) } }
    val blocked = !isGroup && state.isBlocked(userId)
    val picker = com.mariomanhique.drip.ui.LocalPhotoPicker.current
    val cutter = com.mariomanhique.drip.ui.LocalSubjectCutter.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var cutting by remember { mutableStateOf(false) }
    val settings = org.koin.compose.koinInject<com.mariomanhique.drip.data.local.SettingsStore>()
    val recentStickers by settings.recentStickers.collectAsState(emptyList())
    val wallpaperPhoto by settings.wallpaperPhoto(userId).collectAsState(null)
    val mineBg = MaterialTheme.colorScheme.primary
    val mineFg = MaterialTheme.colorScheme.onPrimary
    var pickingTheme by remember { mutableStateOf(false) }
    var pickingWallpaper by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var reportingUser by remember { mutableStateOf(false) }
    val moderation = koinViewModel<com.mariomanhique.drip.presentation.profile.ProfileViewModel>()
    var pendingPhoto by remember { mutableStateOf<com.mariomanhique.drip.ui.PickedMedia?>(null) }
    var pendingTrim by remember { mutableStateOf<com.mariomanhique.drip.ui.PickedMedia?>(null) }
    var trimming by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<String?>(null) }
    var viewingVideo by remember { mutableStateOf<String?>(null) }
    var reactTo by remember { mutableStateOf<String?>(null) }
    var selectMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var forwardIds by remember { mutableStateOf<List<String>?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }
    if (reportingUser) ReportDialog({ reportingUser = false }) { reason ->
        moderation.report(com.mariomanhique.drip.domain.ReportTarget.USER, userId, reason); reportingUser = false
    }
    var editing by remember { mutableStateOf<com.mariomanhique.drip.domain.Message?>(null) }
    var replying by remember { mutableStateOf<com.mariomanhique.drip.domain.Message?>(null) }
    val replyPhoto = stringResource(Res.string.chat_reply_photo)
    val replyVideo = stringResource(Res.string.chat_reply_video)
    val replyVoice = stringResource(Res.string.chat_reply_voice)
    val replySticker = stringResource(Res.string.chat_reply_sticker)
    fun previewOf(m: com.mariomanhique.drip.domain.Message) = when {
        m.text.isNotBlank() -> m.text
        m.photoUri != null -> replyPhoto
        m.videoUri != null -> replyVideo
        m.audioUri != null -> replyVoice
        else -> replySticker
    }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var translations by remember { mutableStateOf(mapOf<String, String>()) }
    val translateFailed = stringResource(Res.string.chat_translate_failed)
    val targetLang = androidx.compose.ui.text.intl.Locale.current.language.ifBlank { "en" }
    val meId = state.currentUserId
    reactTo?.let { mid ->
        val msg = messages.firstOrNull { it.id == mid }
        com.mariomanhique.drip.ui.DripAlertDialog(
            onDismissRequest = { reactTo = null },
            text = {
                Column {
                    if (msg?.deleted != true) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf("❤️", "😂", "🔥", "😮", "😢", "👍").forEach { e ->
                            Text(e, Modifier.clickable { vm.react(userId, mid, e); reactTo = null }.padding(4.dp), fontSize = 30.sp)
                        }
                    }
                    @Composable fun action(label: String, danger: Boolean = false, onClick: () -> Unit) = Text(
                        label, Modifier.fillMaxWidth().clickable { reactTo = null; onClick() }.padding(vertical = 12.dp),
                        color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                    if (msg != null && !msg.deleted) {
                        action(stringResource(Res.string.chat_reply)) { replying = msg; editing = null }
                        if (msg.senderId == meId && msg.audioUri == null && msg.stickerUri == null && msg.text.isNotBlank() && kotlin.time.Clock.System.now().toEpochMilliseconds() - msg.at < 15 * 60_000L) action(stringResource(Res.string.chat_edit)) { editing = msg; replying = null; text = msg.text }
                        action(stringResource(Res.string.chat_forward)) { forwardIds = listOf(mid) }
                        if (msg.text.isNotBlank()) action(stringResource(Res.string.chat_translate)) {
                            if (translations.containsKey(mid)) translations = translations - mid
                            else {
                                translations = translations + (mid to "…")
                                vm.translate(msg.text, targetLang) { out, _ -> translations = translations + (mid to (out ?: translateFailed)) }
                            }
                        }
                        if (msg.text.isNotBlank()) action(stringResource(Res.string.chat_copy)) { clipboard.setText(androidx.compose.ui.text.AnnotatedString(msg.text)) }
                    }
                    action(stringResource(Res.string.chat_select)) { selectMode = true; selected = setOf(mid) }
                    action(stringResource(Res.string.chat_delete_me), danger = true) { vm.deleteForMe(userId, listOf(mid)) }
                    if (msg != null && !msg.deleted && msg.senderId == meId) action(stringResource(Res.string.chat_delete_all), danger = true) { vm.deleteForEveryone(userId, listOf(mid)) }
                }
            },
            confirmButton = {},
        )
    }
    fun exitSelect() { selectMode = false; selected = emptySet() }
    forwardIds?.let { ids ->
        val targets = (state.conversations.map { it.otherId } + state.users.map { it.id }.filter { state.isFollowing(it) })
            .distinct().filter { it != meId && (com.mariomanhique.drip.domain.isGroupKey(it) || (state.user(it) != null && !state.isBlocked(it))) }
        var picked by remember { mutableStateOf(setOf<String>()) }
        com.mariomanhique.drip.ui.DripAlertDialog(
            onDismissRequest = { forwardIds = null },
            title = { Text(stringResource(Res.string.chat_forward_to)) },
            text = {
                if (targets.isEmpty()) Text(stringResource(Res.string.chat_no_targets))
                else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(targets, key = { it }) { id ->
                        val u = state.user(id)
                        val gc = state.conversations.firstOrNull { it.otherId == id && it.group }
                        Row(
                            Modifier.fillMaxWidth().clickable { picked = if (id in picked) picked - id else picked + id }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (gc != null) GroupAvatar(gc.name, 36.dp) else if (u != null) Avatar(u, 36.dp)
                            Text(if (gc != null) gc.name else u?.let { it.displayName.ifBlank { it.handle } }.orEmpty(), Modifier.weight(1f))
                            androidx.compose.material3.Checkbox(id in picked, { picked = if (id in picked) picked - id else picked + id })
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = { vm.forward(picked.toList(), ids); forwardIds = null; exitSelect() },
                    enabled = picked.isNotEmpty(),
                ) { Text(stringResource(Res.string.message_send)) }
            },
            dismissButton = { androidx.compose.material3.TextButton({ forwardIds = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    confirm?.let { kind ->
        val allMine = selected.isNotEmpty() && messages.filter { it.id in selected }.all { it.senderId == meId && !it.deleted }
        com.mariomanhique.drip.ui.DripAlertDialog(
            onDismissRequest = { confirm = null },
            title = { if (kind == "bulk") Text(stringResource(Res.string.chat_delete_n, selected.size)) },
            text = { if (kind == "clear") Text(stringResource(Res.string.chat_clear_confirm)) else if (kind == "delete") Text(stringResource(Res.string.chat_delete_chat_confirm)) },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    val danger = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    androidx.compose.material3.TextButton(
                        onClick = {
                            when (kind) {
                                "clear" -> vm.clearChat(userId)
                                "delete" -> { vm.clearChat(userId); vm.back() }
                                else -> { vm.deleteForMe(userId, selected.toList()); exitSelect() }
                            }
                            confirm = null
                        },
                        colors = danger,
                    ) { Text(stringResource(if (kind == "bulk") Res.string.chat_delete_me else if (kind == "clear") Res.string.chat_clear else Res.string.chat_delete_chat)) }
                    if (kind == "bulk" && allMine) androidx.compose.material3.TextButton(
                        onClick = { vm.deleteForEveryone(userId, selected.toList()); exitSelect(); confirm = null }, colors = danger,
                    ) { Text(stringResource(Res.string.chat_delete_all)) }
                }
            },
            dismissButton = { androidx.compose.material3.TextButton({ confirm = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    androidx.compose.ui.backhandler.BackHandler(enabled = selectMode) { exitSelect() }
    var showStickers by remember { mutableStateOf(false) }
    val inputFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var saveSticker by remember { mutableStateOf<String?>(null) }
    saveSticker?.let { url ->
        com.mariomanhique.drip.ui.DripAlertDialog(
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
            var scale by remember { mutableStateOf(1f) }
            var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
                coil3.compose.AsyncImage(
                    url, null,
                    Modifier.fillMaxSize()
                        .zoomGestures(
                            onTap = { viewing = null },
                            onDoubleTap = { if (scale > 1f) { scale = 1f; offset = androidx.compose.ui.geometry.Offset.Zero } else scale = 2.5f },
                            onTransform = { pan, zoom ->
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else offset + pan
                            },
                        )
                        .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                )
            }
        }
    }
    viewingVideo?.let { url ->
        com.mariomanhique.drip.ui.FullscreenOverlay(onDismiss = { viewingVideo = null }) {
            var playing by remember { mutableStateOf(true) }
            var total by remember { mutableStateOf(0L) }
            var pos by remember { mutableStateOf(0L) }
            var seek by remember { mutableStateOf(-1L) }
            var scrubbing by remember { mutableStateOf(false) }
            var scrubPos by remember { mutableStateOf(0f) }
            fun fmt(ms: Long): String { val t = ms / 1000; return "${t / 60}:${(t % 60).toString().padStart(2, '0')}" }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                com.mariomanhique.drip.ui.VideoPlayer(url, playing, { total = it }, Modifier.fillMaxSize().clickable { playing = !playing }, seek) { if (!scrubbing) pos = it }
                if (!playing) Box(Modifier.align(Alignment.Center).size(72.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).clickable { playing = true }, contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(40.dp))
                }
                Box(
                    Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp).size(40.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)).clickable { viewingVideo = null },
                    contentAlignment = Alignment.Center,
                ) { androidx.compose.material3.Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = Color.White,
                        modifier = Modifier.size(32.dp).clip(CircleShape).clickable { playing = !playing },
                    )
                    Text(fmt(if (scrubbing) scrubPos.toLong() else pos), color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
                    androidx.compose.material3.Slider(
                        value = (if (scrubbing) scrubPos else pos.toFloat()).coerceIn(0f, total.coerceAtLeast(1L).toFloat()),
                        onValueChange = { scrubbing = true; scrubPos = it; seek = it.toLong() },
                        onValueChangeFinished = { scrubbing = false },
                        valueRange = 0f..total.coerceAtLeast(1L).toFloat(),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                    Text(fmt(total), color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
    pendingTrim?.let { media ->
        TrimDialog(
            media = media,
            busy = trimming,
            onCancel = { if (!trimming) pendingTrim = null },
            onConfirm = { start, end, crop, caption, mute ->
                trimming = true
                picker.trimVideo(media, start, end, crop, mute) { result ->
                    trimming = false
                    pendingTrim = null
                    if (result != null) {
                        if (result.thumbUri != null) vm.sendVideo(userId, result, caption)
                        else picker.videoFrames(result, 1) { f -> f.firstOrNull()?.let { vm.sendVideo(userId, result.copy(thumbUri = it), caption) } }
                    }
                }
            },
        )
    }
    pendingPhoto?.let { media ->
        CaptionDialog(media, state = state, onCancel = { pendingPhoto = null }, onConfirm = { caption, media -> pendingPhoto = null; if (media.isVideo) {
                if (media.durationMs > com.mariomanhique.drip.ui.MAX_VIDEO_MS || media.sizeBytes > com.mariomanhique.drip.ui.MAX_VIDEO_BYTES) return@CaptionDialog
                if (media.thumbUri != null) vm.sendVideo(userId, media, caption)
                else picker.videoFrames(media, 1) { f -> f.firstOrNull()?.let { vm.sendVideo(userId, media.copy(thumbUri = it), caption) } }
            } else vm.sendPhoto(userId, media.uri, caption) })
    }

    if (pickingTheme) com.mariomanhique.drip.ui.DripAlertDialog(
        onDismissRequest = { pickingTheme = false },
        confirmButton = {},
        title = { Text(stringResource(Res.string.chat_theme)) },
        text = {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CHAT_THEMES.forEachIndexed { i, t ->
                    val tBg = t?.let { Color(it.background) } ?: baseScheme.background
                    val tBubble = t?.let { Color(it.bubble) } ?: baseScheme.surfaceVariant
                    val tPrimary = t?.let { Color(it.primary) } ?: baseScheme.primary
                    val tText = t?.let { Color(it.text) } ?: baseScheme.onBackground
                    Column(
                        Modifier.width(88.dp).clip(RoundedCornerShape(14.dp))
                            .border(if (i == themeIndex) 3.dp else 1.dp, if (i == themeIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                            .background(tBg).clickable { scope.launch { settings.setChatTheme(userId, i) }; pickingTheme = false }.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(Modifier.align(Alignment.Start).width(40.dp).height(14.dp).clip(RoundedCornerShape(7.dp)).background(tBubble))
                        Box(Modifier.align(Alignment.End).width(40.dp).height(14.dp).clip(RoundedCornerShape(7.dp)).background(tPrimary))
                        Text(t?.name ?: stringResource(Res.string.theme_default), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = tText, maxLines = 1)
                    }
                }
            }
        },
    )

    if (pickingWallpaper) com.mariomanhique.drip.ui.DripAlertDialog(
        onDismissRequest = { pickingWallpaper = false },
        confirmButton = {},
        title = { Text(stringResource(Res.string.chat_theme_wallpaper)) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    pickingWallpaper = false
                    picker.pick { uri -> if (uri != null) scope.launch { settings.setWallpaperPhoto(userId, uri) } }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("🖼  " + stringResource(Res.string.choose_photo)) }
            if (wallpaperPhoto != null) androidx.compose.material3.OutlinedButton(
                onClick = { scope.launch { settings.setWallpaperPhoto(userId, null) }; pickingWallpaper = false },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(Res.string.remove)) }
          }
        },
    )

    val statusTop = with(androidx.compose.ui.platform.LocalDensity.current) { WindowInsets.statusBars.getTop(this).toFloat() }
    val chatBg = MaterialTheme.colorScheme.background
    Column(Modifier.fillMaxSize().drawBehind { drawRect(chatBg, androidx.compose.ui.geometry.Offset(0f, -statusTop), androidx.compose.ui.geometry.Size(size.width, statusTop)) }.background(MaterialTheme.colorScheme.background).then(Modifier).imePadding()) {
        Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
          Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (selectMode) {
                androidx.compose.material3.Icon(Icons.Filled.Close, null, Modifier.clickable { exitSelect() }.padding(12.dp))
                Text(stringResource(Res.string.chat_selected, selected.size), Modifier.weight(1f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                val has = selected.isNotEmpty()
                val canForward = has && messages.filter { it.id in selected }.none { it.deleted }
                Text("↪", Modifier.clickable(enabled = canForward) { forwardIds = messages.filter { it.id in selected }.map { it.id } }.padding(12.dp), fontSize = 22.sp,
                    color = if (canForward) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.material3.Icon(Icons.Filled.Delete, null, Modifier.clickable(enabled = has) { confirm = "bulk" }.padding(12.dp))
            } else {
                androidx.compose.material3.Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.clickable { vm.back() }.padding(horizontal = 12.dp).size(28.dp))
                Row(
                    Modifier.weight(1f).clickable { if (isGroup) vm.open(com.mariomanhique.drip.presentation.navigation.Screen.GroupInfo(userId)) else vm.openProfile(userId) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isGroup) GroupAvatar(groupConv?.name.orEmpty(), 36.dp)
                    else if (other != null) OnlineAvatar(other, 36.dp, state.presence[userId], state.activityHidden)
                    Column {
                        Text(if (isGroup) groupConv?.name.orEmpty() else other?.displayName?.ifBlank { other.handle }.orEmpty(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (isGroup) Text(stringResource(Res.string.group_members_count, groupConv?.members?.size ?: 0), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else PresenceLine(state.presence[userId], state.activityHidden, state.typingAt[userId])
                    }
                }
                Box {
                    androidx.compose.material3.Icon(Icons.Filled.MoreVert, null, Modifier.clickable { menuOpen = true }.padding(horizontal = 12.dp))
                    com.mariomanhique.drip.ui.DripDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        androidx.compose.material3.DropdownMenuItem({ Text(stringResource(if (isGroup) Res.string.group_info else Res.string.chat_view_profile)) }, { menuOpen = false; if (isGroup) vm.open(com.mariomanhique.drip.presentation.navigation.Screen.GroupInfo(userId)) else vm.openProfile(userId) })
                        androidx.compose.material3.DropdownMenuItem({ Text("🎨  " + stringResource(Res.string.chat_theme)) }, { menuOpen = false; pickingTheme = true })
                        androidx.compose.material3.DropdownMenuItem({ Text("🖼  " + stringResource(Res.string.chat_theme_wallpaper)) }, { menuOpen = false; pickingWallpaper = true })
                        androidx.compose.material3.DropdownMenuItem({ Text(stringResource(Res.string.chat_select)) }, { menuOpen = false; selectMode = true })
                        androidx.compose.material3.DropdownMenuItem({ Text(stringResource(Res.string.chat_clear)) }, { menuOpen = false; confirm = "clear" })
                        if (!isGroup) androidx.compose.material3.DropdownMenuItem({ Text(stringResource(if (blocked) Res.string.unblock else Res.string.block)) }, { menuOpen = false; moderation.block(userId) })
                        androidx.compose.material3.DropdownMenuItem({ Text(stringResource(Res.string.report)) }, { menuOpen = false; reportingUser = true })
                        androidx.compose.material3.DropdownMenuItem({ Text(stringResource(Res.string.chat_delete_chat), color = MaterialTheme.colorScheme.error) }, { menuOpen = false; confirm = "delete" })
                    }
                }
            }
          }
        }
        val lastMineId = messages.lastOrNull { it.senderId == state.currentUserId }?.id
        Box(Modifier.weight(1f).fillMaxWidth().then(Modifier)) {
            wallpaperPhoto?.let {
                coil3.compose.AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            }
            if (messages.isEmpty() && "chat" !in state.loaded) com.mariomanhique.drip.ui.ChatSkeleton()
            else if (messages.isEmpty()) Text(stringResource(Res.string.chat_empty), Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    Box(Modifier.fillMaxWidth().then(if (m.id in selected) Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)) else Modifier)) {
                    var drag by remember { mutableStateOf(0f) }
                    val dragDp = with(androidx.compose.ui.platform.LocalDensity.current) { 64.dp.toPx() }
                    Row(
                        Modifier.fillMaxWidth().offset { androidx.compose.ui.unit.IntOffset(drag.toInt(), 0) }.pointerInput(m.id, selectMode, m.deleted) {
                            if (selectMode || m.deleted) return@pointerInput
                            detectHorizontalDragGestures(
                                onDragEnd = { if (drag > dragDp * 0.8f) replying = m; drag = 0f },
                                onDragCancel = { drag = 0f },
                            ) { _, d -> drag = (drag + d).coerceIn(0f, dragDp) }
                        },
                        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                    ) {
                      Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                        if (isGroup && !mine) Text(nameOf(m.senderId), Modifier.padding(horizontal = 6.dp, vertical = 1.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        val inBubble = m.replyText != null && !m.deleted && m.stickerUri == null && m.audioUri == null && m.photoUri == null && m.videoUri == null
                        val quote: @Composable (Modifier) -> Unit = { mod ->
                            val accent = if (inBubble && mine) mineFg else if (m.replyFrom == meId) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            Row(mod.height(androidx.compose.foundation.layout.IntrinsicSize.Min).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = if (inBubble && mine) 0.10f else 0.18f))) {
                                Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
                                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                    Text(if (m.replyFrom == meId) stringResource(Res.string.chat_you) else if (isGroup) nameOf(m.replyFrom.orEmpty()) else (other?.displayName?.ifBlank { other.handle } ?: ""), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                                    Text(m.replyText.orEmpty(), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = if (inBubble && mine) mineFg.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (m.replyText != null && !m.deleted && !inBubble) quote(Modifier.widthIn(max = 280.dp).padding(bottom = 2.dp))
                        if (m.forwarded && !m.deleted) Text("↪ " + stringResource(Res.string.chat_forwarded), fontSize = 11.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        if (m.deleted) Text(
                            "🚫 " + stringResource(Res.string.chat_deleted),
                            Modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                .combinedClickable(onLongClick = { reactTo = m.id }) {}.padding(horizontal = 14.dp, vertical = 8.dp),
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else if (m.stickerUri != null) {
                            if (m.stickerUri.startsWith(EMOJI_STICKER_PREFIX)) Text(m.stickerUri.removePrefix(EMOJI_STICKER_PREFIX), fontSize = 72.sp)
                            else coil3.compose.AsyncImage(
                                m.stickerUri, null,
                                Modifier.size(150.dp).clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = { saveSticker = m.stickerUri }, onLongClick = { reactTo = m.id }),
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                            )
                        } else if (m.audioUri != null) Row(
                            Modifier.widthIn(min = 160.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (mine) mineBg else MaterialTheme.colorScheme.surfaceVariant)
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
                            val tint = if (mine) mineFg else MaterialTheme.colorScheme.onSurface
                            Text(if (playingId == m.id) "⏸" else "▶", color = tint)
                            VoiceWave(m.id, tint)
                            Text(com.mariomanhique.drip.ui.formatDuration(m.audioMs), color = tint, fontSize = 13.sp)
                        } else if (m.videoUri != null) Column(
                            Modifier.width(220.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (mine) mineBg else MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Box(Modifier.size(220.dp, 280.dp).combinedClickable(onLongClick = { reactTo = m.id }) { viewingVideo = m.videoUri }, contentAlignment = Alignment.Center) {
                                coil3.compose.AsyncImage(m.thumbUri, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                Box(Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                                    androidx.compose.material3.Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                                if (m.videoMs > 0) Text(
                                    com.mariomanhique.drip.ui.formatDuration(m.videoMs), Modifier.align(Alignment.BottomStart).padding(8.dp),
                                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                )
                            }
                            if (m.text.isNotBlank()) Text(
                                m.text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                color = if (mine) mineFg else MaterialTheme.colorScheme.onSurface,
                            )
                        } else if (m.photoUri != null) Column(
                            Modifier.width(220.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (mine) mineBg else MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                coil3.compose.AsyncImage(
                                    m.photoUri, null, Modifier.size(220.dp, 280.dp).combinedClickable(onLongClick = { reactTo = m.id }) { viewing = m.photoUri },
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                )
                                if (m.pending || m.failed) Box(
                                    Modifier.size(52.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (m.failed) Color(0xFFE53935) else Color.Black.copy(alpha = 0.55f))
                                        .then(if (m.failed) Modifier.clickable { vm.retryPhoto(m.id) } else Modifier),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (m.failed) androidx.compose.material3.Icon(Icons.Filled.Refresh, stringResource(Res.string.chat_retry), tint = Color.White, modifier = Modifier.size(28.dp))
                                    else androidx.compose.material3.CircularProgressIndicator(Modifier.size(30.dp), color = Color.White, strokeWidth = 3.dp)
                                }
                            }
                            if (m.text.isNotBlank()) Text(
                                m.text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                color = if (mine) mineFg else MaterialTheme.colorScheme.onSurface,
                            )
                        } else Column(
                            Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (mine) mineBg else MaterialTheme.colorScheme.surfaceVariant)
                                .combinedClickable(onLongClick = { reactTo = m.id }) {}
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            if (inBubble) quote(Modifier.fillMaxWidth().padding(bottom = 4.dp))
                            Text(
                                m.text, Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                color = if (mine) mineFg else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        translations[m.id]?.let { t ->
                            Text(
                                t, Modifier.widthIn(max = 280.dp).padding(top = 2.dp).clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)).padding(horizontal = 10.dp, vertical = 4.dp),
                                fontSize = 13.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (m.reactions.isNotEmpty() && !m.deleted) Text(
                            m.reactions.values.groupingBy { it }.eachCount().entries.joinToString(" ") { if (it.value > 1) "${it.key}${it.value}" else it.key },
                            Modifier.padding(top = 2.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 13.sp,
                        )
                        Text(
                            (if (m.edited && !m.deleted) stringResource(Res.string.chat_edited) + " · " else "") + com.mariomanhique.drip.ui.formatTimestamp(m.at, "HH:mm"),
                            Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!isGroup && mine && m.id == lastMineId && !state.activityHidden && (state.chatReads[userId] ?: 0L) >= m.at) Text(
                            stringResource(Res.string.chat_seen),
                            Modifier.padding(horizontal = 4.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                    if (selectMode) Box(Modifier.matchParentSize().clickable { selected = if (m.id in selected) selected - m.id else selected + m.id })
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
                }) { androidx.compose.material3.Icon(Icons.Filled.Close, null) }
                Text("🔴 " + com.mariomanhique.drip.ui.formatDuration(elapsed), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Button({
                    recording = false
                    voice.stopRecording(true) { uri, ms -> if (uri != null) vm.sendVoice(userId, uri, ms) }
                }) { Text(stringResource(Res.string.message_send)) }
            } else Column {
              editing?.let { _ ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.chat_editing), Modifier.weight(1f).padding(vertical = 10.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    androidx.compose.material3.TextButton({ editing = null; text = "" }) { androidx.compose.material3.Icon(Icons.Filled.Close, null) }
                }
              }
              replying?.let { r ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                        Text(stringResource(Res.string.chat_replying_to, if (r.senderId == meId) stringResource(Res.string.chat_you) else if (isGroup) nameOf(r.senderId) else (other?.displayName?.ifBlank { other.handle } ?: "")), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(previewOf(r), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.TextButton({ replying = null }) { androidx.compose.material3.Icon(Icons.Filled.Close, null) }
                }
              }
              Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        text, { text = it.take(1000) },
                        Modifier.weight(1f).padding(vertical = 8.dp).focusRequester(inputFocus).onFocusChanged { if (it.isFocused) showStickers = false },
                        maxLines = 5,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (text.isEmpty()) Text(stringResource(Res.string.message_hint), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                inner()
                            }
                        },
                    )
                    androidx.compose.material3.IconButton({ if (showStickers) inputFocus.requestFocus() else { focusManager.clearFocus(); showStickers = true } }, Modifier.size(36.dp)) { if (showStickers) Text("⌨️") else SmileyIcon(MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Box(
                    Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { picker.pickMedia { m -> if (m != null) { if (m.isVideo) pendingTrim = m else pendingPhoto = m } } },
                    contentAlignment = Alignment.Center,
                ) { androidx.compose.material3.Icon(Icons.Filled.PhotoCamera, null, Modifier.size(22.dp)) }
                Box(
                    Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.primary)
                        .clickable {
                            if (text.isBlank()) voice.startRecording { started -> recording = started }
                            else {
                                val e = editing
                                if (e != null) { vm.edit(userId, e.id, text); editing = null }
                                else { vm.send(userId, text, replying?.let { previewOf(it) }, replying?.senderId); replying = null }
                                text = ""
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { androidx.compose.material3.Icon(if (text.isBlank()) Icons.Filled.Mic else Icons.AutoMirrored.Filled.Send, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimary) }
            }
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
        val imeOpen = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
        Spacer(Modifier.size(if (imeOpen) 0.dp else com.mariomanhique.drip.ui.LocalBottomBarInset.current))
    }
}

private class ChatPalette(val name: String, val background: Long, val bubble: Long, val primary: Long, val onPrimary: Long, val text: Long)

private val CHAT_THEMES: List<ChatPalette?> = listOf(
    null,
    ChatPalette("Ocean", 0xFFEAF4FF, 0xFFD3E6FA, 0xFF0A84FF, 0xFFFFFFFF, 0xFF0B2545),
    ChatPalette("Sunset", 0xFFFFF1E6, 0xFFFFDCC2, 0xFFF4511E, 0xFFFFFFFF, 0xFF4A1F0E),
    ChatPalette("Forest", 0xFFEDF7EE, 0xFFD2EBD6, 0xFF2E7D32, 0xFFFFFFFF, 0xFF16301A),
    ChatPalette("Berry", 0xFFFDEEF4, 0xFFF9D3E3, 0xFFD81B60, 0xFFFFFFFF, 0xFF4A0E27),
    ChatPalette("Lavender", 0xFFF3EEFF, 0xFFE2D6FA, 0xFF7E57C2, 0xFFFFFFFF, 0xFF2A1A4F),
    ChatPalette("Midnight", 0xFF0B1220, 0xFF1C2A44, 0xFF4C8DFF, 0xFFFFFFFF, 0xFFE6EDF7),
    ChatPalette("Neon", 0xFF120A1F, 0xFF2A1745, 0xFFFF2D95, 0xFFFFFFFF, 0xFFF3E8FF),
    ChatPalette("Graphite", 0xFF1A1A1C, 0xFF2C2C30, 0xFFB0B0B8, 0xFF111111, 0xFFECECEF),
)


/** Avatar with a green dot when the person was seen in the last 2 minutes (hidden if I hide my own activity). */
@Composable
internal fun OnlineAvatar(user: com.mariomanhique.drip.domain.User, size: androidx.compose.ui.unit.Dp, seenAt: Long?, hidden: Boolean) {
    var now by remember { mutableStateOf(kotlin.time.Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); now = kotlin.time.Clock.System.now().toEpochMilliseconds() } }
    val online = !hidden && seenAt != null && now - seenAt < 120_000
    Box {
        Avatar(user, size)
        if (online) Box(
            Modifier.align(Alignment.BottomEnd).size(size * 0.28f)
                .background(MaterialTheme.colorScheme.background, androidx.compose.foundation.shape.CircleShape)
                .padding(size * 0.04f)
                .background(androidx.compose.ui.graphics.Color(0xFF34C759), androidx.compose.foundation.shape.CircleShape),
        )
    }
}

@Composable
internal fun PresenceLine(seenAt: Long?, hidden: Boolean, typingAt: Long? = null) {
    if (seenAt == null || hidden) return
    var now by remember { mutableStateOf(kotlin.time.Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); now = kotlin.time.Clock.System.now().toEpochMilliseconds() } }
    if (typingAt != null) {
        LaunchedEffect(typingAt) { while (true) { kotlinx.coroutines.delay(1_000); now = kotlin.time.Clock.System.now().toEpochMilliseconds() } }
        if (kotlin.math.abs(now - typingAt) < 7_000) {
            Text(stringResource(Res.string.chat_typing), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            return
        }
    }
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

private fun Modifier.zoomGestures(onTap: () -> Unit, onDoubleTap: () -> Unit, onTransform: (androidx.compose.ui.geometry.Offset, Float) -> Unit): Modifier =
    this.pointerInput(Unit) {
        detectTapGestures(onTap = { onTap() }, onDoubleTap = { onDoubleTap() })
    }.pointerInput(Unit) {
        detectTransformGestures { _, pan, zoom, _ -> onTransform(pan, zoom) }
    }


@Composable
internal fun GroupAvatar(name: String, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().take(1).uppercase().ifBlank { "G" }, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
    }
}


@Composable
internal fun SmileyIcon(color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(26.dp)) {
        val w = size.width
        val st = w * 0.08f
        val a = w * 0.1f
        val b = w * 0.9f
        val fold = w * 0.34f
        val r = w * 0.24f
        val c = w * 0.06f
        val round = androidx.compose.ui.graphics.StrokeJoin.Round
        val cap = androidx.compose.ui.graphics.StrokeCap.Round
        val body = androidx.compose.ui.graphics.Path().apply {
            moveTo(a + r, a); lineTo(b - r, a); quadraticTo(b, a, b, a + r)
            lineTo(b, b - fold - c); quadraticTo(b, b - fold, b - c, b - fold + c)
            lineTo(b - fold + c, b - c); quadraticTo(b - fold, b, b - fold - c, b)
            lineTo(a + r, b); quadraticTo(a, b, a, b - r)
            lineTo(a, a + r); quadraticTo(a, a, a + r, a); close()
        }
        drawPath(body, color, style = androidx.compose.ui.graphics.drawscope.Stroke(st, join = round, cap = cap))
        val k = w * 0.1f
        val flap = androidx.compose.ui.graphics.Path().apply {
            moveTo(b - c, b - fold + c)
            lineTo(b - fold + k, b - fold + c * 0.2f)
            quadraticTo(b - fold, b - fold, b - fold + c * 0.2f, b - fold + k)
            lineTo(b - fold + c, b - c)
            close()
        }
        drawPath(flap, color.copy(alpha = 0.35f))
        drawPath(flap, color, style = androidx.compose.ui.graphics.drawscope.Stroke(st * 0.8f, join = round, cap = cap))
    }
}

@Composable
private fun VoiceWave(seed: String, color: Color) {
    val bars = remember(seed) { val h = seed.hashCode(); List(18) { i -> 0.25f + 0.75f * (((h ushr (i % 16)) xor (i * 7919)) and 7) / 7f } }
    androidx.compose.foundation.Canvas(Modifier.size(width = 90.dp, height = 22.dp)) {
        val step = size.width / bars.size
        bars.forEachIndexed { i, v ->
            val hgt = size.height * v
            drawLine(color, androidx.compose.ui.geometry.Offset(step * i + step / 2, (size.height - hgt) / 2), androidx.compose.ui.geometry.Offset(step * i + step / 2, (size.height + hgt) / 2), 2.5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}
