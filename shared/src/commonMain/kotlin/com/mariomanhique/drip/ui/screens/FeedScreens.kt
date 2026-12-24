package com.mariomanhique.drip.ui.screens

import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Close
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.mariomanhique.drip.ui.DripAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.Comment
import com.mariomanhique.drip.domain.Outfit
import com.mariomanhique.drip.domain.ReportTarget
import com.mariomanhique.drip.ui.Avatar
import com.mariomanhique.drip.ui.CategoryChips
import com.mariomanhique.drip.ui.DripCoral
import com.mariomanhique.drip.presentation.feed.FeedViewModel
import org.koin.compose.viewmodel.koinViewModel
import com.mariomanhique.drip.ui.EmptyState
import com.mariomanhique.drip.ui.OutfitArt
import com.mariomanhique.drip.ui.Pill
import com.mariomanhique.drip.presentation.navigation.Screen
import com.mariomanhique.drip.ui.SectionTitle
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.domain.votableBattles
import com.mariomanhique.drip.ui.localizedLabel
import com.mariomanhique.drip.ui.reportReasonLabel
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.delay

private const val FEED_PAGE_SIZE = 10

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(state: DripState, vm: FeedViewModel = koinViewModel(), listState: LazyListState = rememberLazyListState(), refreshTick: Int = 0) {
    var category by vm.feedCategory
    var followingOnly by vm.feedFollowingOnly
    var showFilter by remember { mutableStateOf(false) }
    if (showFilter) com.mariomanhique.drip.ui.DripSheet({ showFilter = false }) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
            CategoryChips(category, { category = it; showFilter = false })
        }
    }
    val outfits = state.visibleOutfits()
        .filter { category == null || it.category == category }
        .filter { !followingOnly || state.isFollowing(it.authorId) }
    var shownCount by remember(category, followingOnly) { mutableStateOf(FEED_PAGE_SIZE) }
    LaunchedEffect(refreshTick) { shownCount = FEED_PAGE_SIZE }

    Column(Modifier.fillMaxWidth()) {
    var barVisible by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        var prev = 0
        androidx.compose.runtime.snapshotFlow { listState.firstVisibleItemIndex * 100_000 + listState.firstVisibleItemScrollOffset }.collect { pos ->
            val d = pos - prev
            if (pos < 50 || d < -20) { barVisible = true; prev = pos } else if (d > 20) { barVisible = false; prev = pos }
        }
    }
    androidx.compose.animation.AnimatedVisibility(barVisible, enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()) {
        FeedTopBar(state.unreadNotifications, state.unreadMessages, { vm.open(Screen.Search) }, { vm.open(Screen.Inbox) }) { vm.open(Screen.Notifications) }
    }
    val repo = org.koin.compose.koinInject<com.mariomanhique.drip.domain.repository.DripRepository>()
    var refreshing by remember { mutableStateOf(false) }
    val refreshScope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(refreshTick) {
        if (refreshTick > 0) { refreshing = true; try { repo.refresh(); delay(900) } finally { refreshing = false } }
    }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        refreshing,
        { refreshing = true; repo.refresh(); refreshScope.launch { try { delay(900) } finally { refreshing = false } } },
        Modifier.fillMaxWidth().weight(1f),
    ) {
    LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = com.mariomanhique.drip.ui.bottomBarListPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { StoriesRow(state) }
        item {
            com.mariomanhique.drip.ui.HeroBlock({ vm.open(Screen.Create()) })
        }
        item {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!followingOnly, { followingOnly = false }, { Text(stringResource(Res.string.feed_for_you)) })
                    FilterChip(followingOnly, { followingOnly = true }, { Text(stringResource(Res.string.feed_following)) })
                    FilterChip(
                        category != null, { showFilter = true },
                        { Text(category?.let { "${it.emoji} ${it.localizedLabel()}" } ?: stringResource(Res.string.feed_filter)) },
                        leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.FilterList, null, Modifier.size(18.dp)) },
                    )
                }
            }
        }
        if (!state.feedLoaded && state.outfits.isEmpty()) items(2) { com.mariomanhique.drip.ui.OutfitCardSkeleton() }
        else if (outfits.isEmpty()) item { EmptyState(stringResource(if (followingOnly) Res.string.feed_empty_following else Res.string.feed_empty)) }
        val vsMe = state.currentUserId
        val vs = if (vsMe == null || category != null || followingOnly) emptyList() else state.votableBattles(vsMe, vm.nowMs())
        outfits.take(shownCount).forEachIndexed { i, o ->
            item(key = o.id) { OutfitCard(state, o, vm) }
            if ((i + 1) % 3 == 0) vs.getOrNull((i + 1) / 3 - 1)?.let { b ->
                item(key = "vs${b.id}") { com.mariomanhique.drip.ui.screens.VoteCard(state, b) { id -> vm.vote(b.id, id) } }
            }
        }
        if (outfits.size > shownCount) item(key = "feed-more-$shownCount") {
            LaunchedEffect(Unit) { shownCount += FEED_PAGE_SIZE }
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
    }
    }
    }
}

@Composable
fun OutfitCard(state: DripState, outfit: Outfit, vm: FeedViewModel, onDeleted: () -> Unit = {}) {
    val author = state.user(outfit.authorId)
    val unknown = stringResource(Res.string.unknown_user)
    val me = state.currentUserId
    var showComments by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    var showDuelPicker by remember { mutableStateOf(false) }
    var showReactors by remember { mutableStateOf(false) }
    if (showReactors) ReactorsSheet(state, outfit, vm) { showReactors = false }
    if (showDuelPicker) DuelPicker(state, outfit, vm) { showDuelPicker = false }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable { vm.openProfile(outfit.authorId) }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            author?.let { Avatar(it, 32.dp) }
            Column(Modifier.weight(1f)) {
                Text(author?.handle ?: unknown, fontWeight = FontWeight.SemiBold)
                state.challenges.firstOrNull { it.id == outfit.challengeId }?.let {
                    Text("🏆 ${it.title}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Pill("${outfit.category.emoji} ${outfit.category.localizedLabel()}")
            androidx.compose.material3.IconButton({ showOptions = true }, Modifier.size(32.dp)) {
                androidx.compose.material3.Icon(Icons.Filled.MoreVert, null, tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        val pop = remember { androidx.compose.animation.core.Animatable(0f) }
        var popTick by remember { mutableStateOf(0) }
        LaunchedEffect(popTick) {
            if (popTick > 0) {
                pop.snapTo(0f)
                pop.animateTo(1f, androidx.compose.animation.core.tween(650))
            }
        }
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 5f)) {
            OutfitArt(
                outfit,
                Modifier.fillMaxSize().pointerInput(outfit.id, me, outfit.propsFrom) {
                    detectTapGestures(onDoubleTap = {
                        if (me != null && outfit.authorId != me) {
                            popTick++
                            if (me !in outfit.propsFrom) vm.toggleProps(outfit.id)
                        }
                    })
                },
            )
            if (pop.value > 0f && pop.value < 1f) {
                val p = pop.value
                val scale = if (p < 0.3f) 0.4f + 1.1f * (p / 0.3f) else 1.5f - 0.3f * ((p - 0.3f) / 0.7f)
                androidx.compose.material3.Icon(
                    com.mariomanhique.drip.ui.FireFilled, null,
                    tint = androidx.compose.ui.graphics.Color(0xFFFF6B1A),
                    modifier = Modifier.align(Alignment.Center).size(96.dp).graphicsLayer {
                        scaleX = scale; scaleY = scale
                        alpha = if (p < 0.6f) 1f else 1f - (p - 0.6f) / 0.4f
                    },
                )
            }
        }
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val given = me != null && me in outfit.propsFrom
            TextButton({ vm.toggleProps(outfit.id) }, enabled = outfit.authorId != me, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 4.dp)) {
                androidx.compose.material3.Icon(
                    if (given) com.mariomanhique.drip.ui.FireFilled else com.mariomanhique.drip.ui.FireOutlined,
                    contentDescription = stringResource(Res.string.cd_fire),
                    tint = if (given) androidx.compose.ui.graphics.Color(0xFFFF6B1A) else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                "${outfit.props}", Modifier.clickable(enabled = outfit.props > 0) { showReactors = true }.padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!outfit.commentsDisabled) {
                TextButton({ showComments = true }) {
                    androidx.compose.material3.Icon(
                        com.mariomanhique.drip.ui.CommentOutlined, stringResource(Res.string.cd_comments),
                        tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${outfit.comments.size}", color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (me != null && outfit.authorId != me) {
                androidx.compose.material3.IconButton({ showDuelPicker = true }) {
                    androidx.compose.material3.Icon(
                        com.mariomanhique.drip.ui.TabIcons.of(com.mariomanhique.drip.presentation.navigation.Tab.BATTLES, false),
                        stringResource(Res.string.duel_challenge),
                        tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            val saved = me != null && me in outfit.savedBy
            androidx.compose.material3.IconButton({ vm.toggleSave(outfit.id) }) {
                androidx.compose.material3.Icon(
                    if (saved) com.mariomanhique.drip.ui.BookmarkFilled else com.mariomanhique.drip.ui.BookmarkOutlined,
                    stringResource(Res.string.cd_save), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp),
                )
            }
        }
        if (outfit.caption.isNotBlank()) {
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold))
                    append(author?.handle ?: unknown)
                    pop()
                    append(" ${outfit.caption}")
                },
                Modifier.padding(horizontal = 12.dp),
            )
            var captionTr by remember(outfit.id, outfit.caption) { mutableStateOf<String?>(null) }
            val trFailed = stringResource(Res.string.chat_translate_failed)
            val lang = androidx.compose.ui.text.intl.Locale.current.language.ifBlank { "en" }
            captionTr?.let { Text(it, Modifier.padding(horizontal = 12.dp), fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(
                stringResource(if (captionTr != null) Res.string.comment_hide_translation else Res.string.chat_translate),
                Modifier.padding(horizontal = 12.dp).clickable {
                    if (captionTr != null) captionTr = null
                    else {
                        captionTr = "…"
                        vm.translate(outfit.caption, lang) { out, _ -> captionTr = out ?: trFailed }
                    }
                },
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (showComments) CommentsSheet(state, outfit, vm) { showComments = false }
    if (showOptions) PostOptionsSheet(
        outfit, outfit.authorId == me, me != null && me in outfit.savedBy, vm, onDeleted,
    ) { showOptions = false }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PostOptionsSheet(
    outfit: Outfit, isOwner: Boolean, saved: Boolean, vm: FeedViewModel,
    onDeleted: () -> Unit, onDismiss: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var confirmShowdown by remember { mutableStateOf(false) }
    var sameCategory by remember { mutableStateOf(false) }

    @Composable
    fun Option(label: String, destructive: Boolean = false, onClick: () -> Unit) {
        Text(
            label,
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp),
            color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
        )
    }

    com.mariomanhique.drip.ui.DripSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Option(stringResource(if (saved) Res.string.option_unsave else Res.string.save)) { vm.toggleSave(outfit.id); onDismiss() }
            if (isOwner) {
                Option(stringResource(Res.string.edit)) { vm.open(com.mariomanhique.drip.presentation.navigation.Screen.EditPost(outfit.id)); onDismiss() }
                Option(stringResource(if (outfit.archived) Res.string.option_unarchive else Res.string.option_archive)) {
                    vm.setArchived(outfit.id, !outfit.archived); onDismiss()
                }
                Option(stringResource(if (outfit.commentsDisabled) Res.string.option_comments_on else Res.string.option_comments_off)) {
                    vm.setCommentsDisabled(outfit.id, !outfit.commentsDisabled); onDismiss()
                }
                Option(stringResource(Res.string.start_showdown)) { confirmShowdown = true }
                Option(stringResource(Res.string.option_delete), destructive = true) { confirmDelete = true }
            } else {
                Option(stringResource(Res.string.report)) { reporting = true }
                Option(stringResource(Res.string.block), destructive = true) { vm.block(outfit.authorId); onDismiss(); onDeleted() }
            }
        }
    }
    if (reporting) ReportDialog({ reporting = false }) { reason ->
        vm.report(ReportTarget.OUTFIT, outfit.id, reason)
        reporting = false; onDismiss()
    }
    if (confirmShowdown) DripAlertDialog(
        onDismissRequest = { confirmShowdown = false },
        title = { Text(stringResource(Res.string.start_showdown)) },
        text = {
            Column {
                Text(stringResource(Res.string.showdown_confirm))
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!sameCategory, { sameCategory = false }, { Text(stringResource(Res.string.showdown_any)) })
                    FilterChip(sameCategory, { sameCategory = true }, { Text(stringResource(Res.string.showdown_same_category)) })
                }
            }
        },
        confirmButton = { TextButton({ vm.startBattle(outfit.id, sameCategory); confirmShowdown = false; onDismiss() }) { Text(stringResource(Res.string.start)) } },
        dismissButton = { TextButton({ confirmShowdown = false }) { Text(stringResource(Res.string.cancel)) } },
    )
    if (confirmDelete) DripAlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(Res.string.delete_post_title)) },
        text = { Text(stringResource(Res.string.delete_post_message)) },
        confirmButton = {
            TextButton({ vm.delete(outfit.id); confirmDelete = false; onDismiss(); onDeleted() }) {
                Text(stringResource(Res.string.option_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(Res.string.cancel)) } },
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ReactorsSheet(state: DripState, outfit: Outfit, vm: FeedViewModel, onDismiss: () -> Unit) {
    com.mariomanhique.drip.ui.DripSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(stringResource(Res.string.reactors_title), Modifier.padding(horizontal = 24.dp, vertical = 8.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            outfit.propsFrom.toList().forEach { uid ->
                val u = state.user(uid)
                Row(
                    Modifier.fillMaxWidth().clickable { onDismiss(); vm.openProfile(uid) }.padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    u?.let { Avatar(it, 36.dp) }
                    Text(u?.handle ?: stringResource(Res.string.unknown_user), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CommentsSheet(state: DripState, outfit: Outfit, vm: FeedViewModel, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<Comment?>(null) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(setOf<String>()) }
    var shownRoots by remember { mutableStateOf(10) }
    var reportingId by remember { mutableStateOf<String?>(null) }
    var translations by remember { mutableStateOf(mapOf<String, String>()) }
    var copiedId by remember { mutableStateOf<String?>(null) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val translateFailed = stringResource(Res.string.chat_translate_failed)
    val targetLang = androidx.compose.ui.text.intl.Locale.current.language.ifBlank { "en" }
    androidx.compose.runtime.LaunchedEffect(copiedId) { if (copiedId != null) { delay(1500); copiedId = null } }
    val me = state.currentUserId?.let { state.user(it) }
    val meId = state.currentUserId
    val flameColor = androidx.compose.ui.graphics.Color(0xFFFF6B1A)
    val unknown = stringResource(Res.string.unknown_user)
    com.mariomanhique.drip.ui.DripSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.85f).imePadding()) {
            Text(
                stringResource(Res.string.comments_title), Modifier.fillMaxWidth().padding(bottom = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium,
            )
            LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (outfit.comments.isEmpty()) item {
                    Text(stringResource(Res.string.comments_empty_sheet), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val byId = outfit.comments.associateBy { it.id }
                fun rootOf(c: Comment): String {
                    var cur = c; var n = 0
                    while (n++ < 50) cur = cur.replyTo?.let { byId[it] } ?: return cur.id
                    return cur.id
                }
                val allRoots = outfit.comments.filter { it.replyTo == null || byId[it.replyTo] == null }
                val roots = allRoots.take(shownRoots)
                val threaded = roots.flatMap { r ->
                    val replies = outfit.comments.filter { it.id != r.id && it.replyTo != null && rootOf(it) == r.id }
                    val open = r.id in expanded
                    listOf(Triple(r, 0, replies.size)) + (if (open) replies.map { Triple(it, 1, 0) } else emptyList()) +
                        (if (replies.isNotEmpty()) listOf(Triple(r, 2, replies.size)) else emptyList())
                }
                if (allRoots.size > shownRoots) item(key = "comments-more-$shownRoots") {
                    LaunchedEffect(Unit) { shownRoots += 10 }
                    Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
                items(threaded.size) { i ->
                    val (c, depth, n) = threaded[i]
                    if (depth == 2) {
                        val open = c.id in expanded
                        Text(
                            if (open) "Hide replies" else "View $n ${if (n == 1) "reply" else "replies"}",
                            Modifier.padding(start = 40.dp).clickable { expanded = if (open) expanded - c.id else expanded + c.id },
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        return@items
                    }
                    val author = state.user(c.authorId)
                    Row(Modifier.fillMaxWidth().padding(start = if (depth > 0) 40.dp else 0.dp).combinedClickable(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(c.text)); copiedId = c.id }, onLongClick = { menuFor = c.id }), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        author?.let { Avatar(it, if (depth > 0) 28.dp else 36.dp) }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${author?.handle ?: unknown}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                                if (c.at > 0) Text(" · ${shortAge(c.at)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            c.replyTo?.takeIf { depth > 0 && byId[it]?.replyTo != null }?.let { rid ->
                                val parent = outfit.comments.firstOrNull { it.id == rid }
                                Text("↩ @${parent?.let { state.user(it.authorId)?.handle } ?: unknown}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(c.text)
                            translations[c.id]?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (copiedId == c.id) Text(stringResource(Res.string.comment_copied) + " · ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                if (c.edited) Text("edited · ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!outfit.commentsDisabled) Text(
                                    "Reply", Modifier.clickable { replyTo = c; editingId = null; expanded = expanded + rootOf(c) }.padding(top = 4.dp),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    stringResource(if (translations.containsKey(c.id)) Res.string.comment_hide_translation else Res.string.chat_translate),
                                    Modifier.padding(start = 16.dp).clickable {
                                        if (translations.containsKey(c.id)) translations = translations - c.id
                                        else {
                                            translations = translations + (c.id to "…")
                                            vm.translate(c.text, targetLang) { out, _ -> translations = translations + (c.id to (out ?: translateFailed)) }
                                        }
                                    }.padding(top = 4.dp),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (c.authorId == meId) Text(
                                    "Edit", Modifier.padding(start = 16.dp).clickable { replyTo = null; editingId = c.id; text = c.text }.padding(top = 4.dp),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        val liked = meId != null && meId in c.likes
                        Row(Modifier.clickable { vm.toggleCommentLike(outfit.id, c.id) }.padding(horizontal = 2.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Icon(
                                if (liked) com.mariomanhique.drip.ui.FireFilled else com.mariomanhique.drip.ui.FireOutlined, null,
                                tint = if (liked) flameColor else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp),
                            )
                            if (c.likes.isNotEmpty()) { Spacer(Modifier.width(3.dp)); Text("${c.likes.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface) }
                        Box {
                            com.mariomanhique.drip.ui.DripDropdownMenu(menuFor == c.id, { menuFor = null }) {
                                androidx.compose.material3.DropdownMenuItem(
                                    { Text(stringResource(Res.string.chat_copy)) },
                                    { menuFor = null; clipboard.setText(androidx.compose.ui.text.AnnotatedString(c.text)); copiedId = c.id },
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    { Text(stringResource(Res.string.chat_translate)) },
                                    {
                                        menuFor = null
                                        if (translations.containsKey(c.id)) translations = translations - c.id
                                        else {
                                            translations = translations + (c.id to "…")
                                            vm.translate(c.text, targetLang) { out, _ -> translations = translations + (c.id to (out ?: translateFailed)) }
                                        }
                                    },
                                )
                                if (c.authorId == meId || outfit.authorId == meId) androidx.compose.material3.DropdownMenuItem(
                                    { Text(stringResource(Res.string.option_delete)) },
                                    { menuFor = null; vm.deleteComment(outfit.id, c.id) },
                                )
                                if (c.authorId != meId) androidx.compose.material3.DropdownMenuItem(
                                    { Text(stringResource(Res.string.report)) },
                                    { menuFor = null; reportingId = c.id },
                                )
                                if (c.authorId != meId) androidx.compose.material3.DropdownMenuItem(
                                    { Text(stringResource(Res.string.block)) },
                                    { menuFor = null; vm.block(c.authorId) },
                                )
                            }
                        }
                        }
                    }
                }
            }
            if (outfit.commentsDisabled) Text(
                stringResource(Res.string.comments_turned_off), Modifier.fillMaxWidth().padding(16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
            ) else {
            val banner = if (editingId != null) stringResource(Res.string.editing_comment) else replyTo?.let { stringResource(Res.string.chat_replying_to, "@${state.user(it.authorId)?.handle ?: unknown}") }
            if (banner != null) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(banner, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton({ replyTo = null; if (editingId != null) text = ""; editingId = null }) { androidx.compose.material3.Icon(Icons.Filled.Close, null) }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                me?.let { Avatar(it, 36.dp) }
                OutlinedTextField(
                    text, { text = it }, Modifier.weight(1f),
                    placeholder = { Text(stringResource(Res.string.comment_placeholder)) },
                    shape = RoundedCornerShape(24.dp), minLines = 1, maxLines = 5,
                )
                TextButton({
                    val e = editingId
                    if (e != null) vm.editComment(outfit.id, e, text) else vm.addComment(outfit.id, text, replyTo?.id)
                    text = ""; replyTo = null; editingId = null
                }, enabled = text.isNotBlank()) { Text(if (editingId != null) "Save" else stringResource(Res.string.comment_post)) }
            }
            }
            reportingId?.let { id -> ReportDialog({ reportingId = null }) { reason ->
                vm.report(ReportTarget.COMMENT, id, reason); reportingId = null
            } }
        }
    }
}

@Composable
fun OutfitDetailScreen(state: DripState, outfitId: String, vm: FeedViewModel = koinViewModel()) {
    val outfit = state.outfit(outfitId)
    if (outfit == null) { EmptyState(stringResource(Res.string.fit_not_found)); return }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutfitCard(state, outfit, vm, onDeleted = { vm.back() })
    }
}

val reportReasons = listOf("Spam", "Stolen photo", "Nudity or explicit", "Hate or harassment", "Other")

@Composable
fun ReportDialog(onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    var reason by remember { mutableStateOf(reportReasons.first()) }
    DripAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.report)) },
        text = {
            Column {
                reportReasons.forEach {
                    Row(
                        Modifier.fillMaxWidth().selectable(reason == it, onClick = { reason = it }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(reason == it, { reason = it })
                        Text(reportReasonLabel(it))
                    }
                }
            }
        },
        confirmButton = { TextButton({ onSubmit(reason) }) { Text(stringResource(Res.string.submit)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun FeedTopBar(unread: Int, unreadMessages: Int, onSearch: () -> Unit, onInbox: () -> Unit, onBell: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Drippin", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onSearch), contentAlignment = Alignment.Center) {
            Icon(com.mariomanhique.drip.ui.SearchOutlined, stringResource(Res.string.search), Modifier.size(26.dp))
        }
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onInbox), contentAlignment = Alignment.Center) {
            Icon(com.mariomanhique.drip.ui.CommentOutlined, stringResource(Res.string.messages), Modifier.size(26.dp))
            if (unreadMessages > 0) Box(
                Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 4.dp).size(if (unreadMessages > 9) 20.dp else 18.dp)
                    .clip(CircleShape).background(MaterialTheme.colorScheme.error),
                contentAlignment = Alignment.Center,
            ) { Text(if (unreadMessages > 9) "9+" else unreadMessages.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
        }
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBell), contentAlignment = Alignment.Center) {
            Icon(com.mariomanhique.drip.ui.BellOutlined, stringResource(Res.string.notifications), Modifier.size(26.dp))
            if (unread > 0) Box(
                Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 4.dp).size(if (unread > 9) 20.dp else 18.dp)
                    .clip(CircleShape).background(MaterialTheme.colorScheme.error),
                contentAlignment = Alignment.Center,
            ) { Text(if (unread > 9) "9+" else unread.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Lets me choose which of my own outfits to put up against [target]. */
@Composable
private fun DuelPicker(state: DripState, target: Outfit, vm: FeedViewModel, onDismiss: () -> Unit) {
    val me = state.currentUserId ?: return
    val inBattle = state.battles.flatMap { listOfNotNull(it.outfitAId, it.outfitBId) }.toSet()
    val mine = state.outfits.filter { it.authorId == me && !it.hidden && !it.archived && it.id !in inBattle && !state.isPrivateEntry(it) }
    com.mariomanhique.drip.ui.DripAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text(stringResource(Res.string.cancel)) } },
        dismissButton = {
            TextButton({ vm.open(Screen.Create(duelTargetId = target.id)); onDismiss() }) { Text(stringResource(Res.string.duel_from_gallery)) }
        },
        title = { Text(stringResource(Res.string.duel_pick_title)) },
        text = {
            if (mine.isEmpty()) Text(stringResource(Res.string.duel_no_outfits))
            else androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(mine, key = { it.id }) { o ->
                    OutfitArt(
                        o,
                        Modifier.width(110.dp).aspectRatio(4f / 5f).clickable { vm.duel(o.id, target.id); onDismiss() },
                    )
                }
            }
        },
    )
}

@Composable
fun EditPostScreen(state: DripState, outfitId: String, vm: FeedViewModel = koinViewModel()) {
    val outfit = state.outfit(outfitId) ?: return
    val picker = com.mariomanhique.drip.ui.LocalPhotoPicker.current
    var caption by remember { mutableStateOf(outfit.caption) }
    var newPhoto by remember { mutableStateOf<String?>(null) }
    var cropping by remember { mutableStateOf<String?>(null) }
    val blurrer = com.mariomanhique.drip.ui.LocalFaceBlurrer.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val locked = outfit.challengeId != null ||
        state.battles.any { it.outfitAId == outfit.id || it.outfitBId == outfit.id } ||
        state.duels.any { it.fromOutfitId == outfit.id || it.toOutfitId == outfit.id }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)
            .padding(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutfitArt(
            outfit.copy(photoUri = newPhoto ?: outfit.photoUri),
            Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(RoundedCornerShape(16.dp)),
        )
        if (locked) {
            Text(stringResource(Res.string.photo_locked), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        } else {
            cropping?.let { src ->
                com.mariomanhique.drip.ui.CropDialog(src, { cropping = null }) { l, t, r, b ->
                    cropping = null
                    scope.launch { newPhoto = blurrer?.crop(src, l, t, r, b) ?: src }
                }
            }
            OutlinedButton({ picker.pick { if (it != null) newPhoto = it } }, Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.change_photo))
            }
            val cur = newPhoto ?: outfit.photoUri
            if (blurrer != null && cur != null) OutlinedButton({ cropping = cur }, Modifier.fillMaxWidth()) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Crop, null)
            }
        }
        OutlinedTextField(
            caption, { caption = it.take(280) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(Res.string.edit_caption_title)) }, minLines = 3, maxLines = 8,
        )
        Text("${caption.length}/280", Modifier.align(Alignment.End), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.material3.Button({
            if (caption != outfit.caption) vm.editCaption(outfit.id, caption)
            newPhoto?.let { vm.editPhoto(outfit.id, it) }
            vm.back()
        }, Modifier.fillMaxWidth(), enabled = caption.isNotBlank()) { Text(stringResource(Res.string.save)) }
    }
}

private fun shortAge(at: Long): String {
    val m = (kotlin.time.Clock.System.now().toEpochMilliseconds() - at).coerceAtLeast(0) / 60_000
    return when {
        m < 1 -> "now"
        m < 60 -> "${m}m"
        m < 1440 -> "${m / 60}h"
        m < 10080 -> "${m / 1440}d"
        else -> "${m / 10080}w"
    }
}
