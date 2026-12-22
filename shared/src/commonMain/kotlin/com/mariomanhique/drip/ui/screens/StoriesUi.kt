package com.mariomanhique.drip.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.ChevronRight
import com.mariomanhique.drip.ui.VideoPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import com.mariomanhique.drip.ui.DripAlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.presentation.feed.StoriesViewModel
import com.mariomanhique.drip.ui.Avatar
import com.mariomanhique.drip.ui.DripCoral
import com.mariomanhique.drip.ui.DripCoralDark
import com.mariomanhique.drip.ui.LocalPhotoPicker
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

private const val STORY_MS = 5000

@Composable
fun StoriesRow(state: DripState, vm: StoriesViewModel = koinViewModel()) {
    val me = state.currentUserId ?: return
    val picker = LocalPhotoPicker.current
    val groups = state.storyGroups(Clock.System.now().toEpochMilliseconds())
    val mine = groups.firstOrNull { it.first == me }
    val others = groups.filter { it.first != me }
    var pendingTrim by remember { mutableStateOf<com.mariomanhique.drip.ui.PickedMedia?>(null) }
    var trimming by remember { mutableStateOf(false) }
    var pendingPost by remember { mutableStateOf<com.mariomanhique.drip.ui.PickedMedia?>(null) }
    val audience = remember { mutableStateOf(com.mariomanhique.drip.domain.StoryAudience()) }
    val storiesEnabled by org.koin.compose.koinInject<com.mariomanhique.drip.data.local.SettingsStore>().storiesEnabled.collectAsState(true)
    if (!storiesEnabled) return
    val blurrer = com.mariomanhique.drip.ui.LocalFaceBlurrer.current
    val cropScope = androidx.compose.runtime.rememberCoroutineScope()
    var cropping by remember { mutableStateOf<com.mariomanhique.drip.ui.PickedMedia?>(null) }
    val onPicked: (com.mariomanhique.drip.ui.PickedMedia) -> Unit = { m ->
        if (m.isVideo) pendingTrim = m
        else if (!m.isVideo && blurrer != null) cropping = m
        else pendingPost = m
    }
    cropping?.let { m ->
        com.mariomanhique.drip.ui.CropDialog(m.uri, { cropping = null }) { l, t, r, b ->
            cropping = null
            cropScope.launch {
                val out = blurrer?.crop(m.uri, l, t, r, b)
                pendingPost = if (out != null) m.copy(uri = out, thumbUri = null) else m
            }
        }
    }
    pendingPost?.let { media ->
        CaptionDialog(
            initial = media,
            onCancel = { pendingPost = null },
            onConfirm = { caption, m -> pendingPost = null; vm.post(m, caption, audience.value) },
            state = state,
            audience = audience,
        )
    }
    pendingTrim?.let { media ->
        TrimDialog(
            media = media,
            busy = trimming,
            state = state,
            audience = audience,
            onCancel = { if (!trimming) pendingTrim = null },
            onConfirm = { start, end, crop, caption, mute ->
                trimming = true
                picker.trimVideo(media, start, end, crop, mute) { result ->
                    trimming = false
                    pendingTrim = null
                    if (result != null) vm.post(result, caption, audience.value)
                }
            },
        )
    }

    val platform = coil3.compose.LocalPlatformContext.current
    val thumbs = state.stories.mapNotNull { it.thumbUri }
    LaunchedEffect(thumbs) {
        val loader = coil3.SingletonImageLoader.get(platform)
        thumbs.forEach { loader.enqueue(coil3.request.ImageRequest.Builder(platform).data(it).build()) }
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        item(key = "me") {
            state.user(me)?.let { meUser -> StoryTile(
                user = meUser,
                label = stringResource(Res.string.story_your),
                ring = if (mine != null) RingState.UNSEEN else RingState.NONE,
                showPlus = true,
                onClick = { if (mine != null) vm.view(me) else picker.pickMedia { it?.let(onPicked) } },
                onPlus = { picker.pickMedia { it?.let(onPicked) } },
            ) }
        }
        items(others, key = { it.first }) { (author, stories) ->
            state.user(author)?.let { u -> StoryTile(
                user = u,
                label = state.user(author)?.displayName.orEmpty(),
                ring = if (stories.all { it.seen }) RingState.SEEN else RingState.UNSEEN,
                onClick = { vm.view(author) },
            ) }
        }
    }
}

private enum class RingState { NONE, SEEN, UNSEEN }

@Composable
private fun StoryTile(
    user: com.mariomanhique.drip.domain.User,
    label: String,
    ring: RingState,
    onClick: () -> Unit,
    showPlus: Boolean = false,
    onPlus: () -> Unit = {},
) {
    Column(Modifier.width(68.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            val ringMod = when (ring) {
                RingState.UNSEEN -> Modifier.border(2.5.dp, Brush.linearGradient(listOf(DripCoralDark, DripCoral)), CircleShape)
                RingState.SEEN -> Modifier.border(2.dp, Color.Gray.copy(alpha = 0.5f), CircleShape)
                RingState.NONE -> Modifier
            }
            Box(ringMod.padding(4.dp)) { Avatar(user, 56.dp) }
            if (showPlus) Box(
                Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(DripCoral).clickable(onClick = onPlus),
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Icon(Icons.Filled.Add, null, tint = Color.Black, modifier = Modifier.size(16.dp)) }
        }
        Text(label, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Immersive full-screen viewer, drawn above everything while [StoriesViewModel.viewingAuthor] is set. */
@Composable
fun StoryViewerHost(state: DripState, vm: StoriesViewModel = koinViewModel()) {
    val author = vm.viewingAuthor.value ?: return
    val me = state.currentUserId
    val stories = state.stories.filter { it.authorId == author && it.expiresAt > Clock.System.now().toEpochMilliseconds() }
        .sortedBy { it.createdAt }
    if (stories.isEmpty()) {
        LaunchedEffect(Unit) { vm.close() }
        return
    }
    val firstUnseen = remember(author) { stories.indexOfFirst { !it.seen }.coerceAtLeast(0) }
    var index by remember(author) { mutableIntStateOf(firstUnseen) }
    var paused by remember { mutableStateOf(false) }
    var showViewers by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var storyMenu by remember { mutableStateOf(false) }
    var reportingStory by remember { mutableStateOf(false) }
    val moderation = koinViewModel<com.mariomanhique.drip.presentation.profile.ProfileViewModel>()
    val i = index.coerceIn(0, stories.lastIndex)
    val story = stories[i]
    val progress = remember(story.id) { Animatable(0f) }
    var playerMs by remember(story.id) { mutableStateOf(0L) }
    val storyMs = when {
        !story.isVideo -> STORY_MS
        playerMs > 0 -> playerMs.toInt()
        story.durationMs > 0 -> story.durationMs.toInt()
        else -> STORY_MS
    }

    LaunchedEffect(story.id) { vm.viewed(story.id) }
    var ready by remember(story.id) { mutableStateOf(!story.isVideo) }
    LaunchedEffect(story.id, paused, ready) {
        if (paused || !ready) return@LaunchedEffect
        try {
            progress.animateTo(1f, tween(((1f - progress.value) * storyMs).toInt(), easing = LinearEasing))
            if (i < stories.lastIndex) index = i + 1 else vm.close()
        } catch (e: CancellationException) {
            throw e
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (story.isVideo) androidx.compose.runtime.key(story.id) { Box(Modifier.fillMaxSize()) {
            VideoPlayer(story.photoUri, playing = !paused, onReady = { playerMs = it; ready = true }, modifier = Modifier.fillMaxSize())
            if (!ready) story.thumbUri?.let { AsyncImage(it, null, Modifier.fillMaxSize().background(Color.Black), contentScale = ContentScale.Fit) }
            if (!ready) androidx.compose.material3.CircularProgressIndicator(
                Modifier.align(Alignment.Center), color = Color.White,
            )
        } }
        else AsyncImage(story.photoUri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        // Overlay above the media so native video views can't swallow touches.
        Box(Modifier.fillMaxSize().pointerInput(story.id, i) {
            detectTapGestures(
                onPress = { paused = true; tryAwaitRelease(); paused = false },
                onLongPress = { },
                onTap = { offset ->
                    if (offset.x < size.width / 3) { if (i > 0) index = i - 1 else vm.close() }
                    else if (i < stories.lastIndex) index = i + 1 else vm.close()
                },
            )
        })
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                stories.forEachIndexed { n, _ ->
                    val fill = when { n < i -> 1f; n == i -> progress.value; else -> 0f }
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.3f))) {
                        Box(Modifier.fillMaxWidth(fill).height(3.dp).background(Color.White))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.user(author)?.let { Avatar(it, 32.dp) }
                Text(state.user(author)?.displayName.orEmpty(), color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (author == me) TextButton({ confirmDelete = true; paused = true }) {
                    Text(stringResource(Res.string.story_delete), color = Color(0xFFFF6B6B))
                }
                if (author != me) Box {
                    TextButton({ storyMenu = true; paused = true }) { Text("⋯", color = Color.White, fontSize = 22.sp) }
                    com.mariomanhique.drip.ui.DripDropdownMenu(storyMenu, { storyMenu = false; paused = false }) {
                        androidx.compose.material3.DropdownMenuItem({ Text(stringResource(Res.string.report)) }, { storyMenu = false; reportingStory = true })
                        androidx.compose.material3.DropdownMenuItem({ Text(stringResource(Res.string.block), color = MaterialTheme.colorScheme.error) }, { storyMenu = false; moderation.block(author); vm.close() })
                    }
                }
                TextButton({ vm.close() }) { Text(stringResource(Res.string.story_close), color = Color.White) }
            }
        }
        if (story.caption.isNotBlank()) Text(
            story.caption, color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(bottom = if (author == me) 88.dp else 0.dp)
                .background(Color.Black.copy(alpha = 0.55f))
                .navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
        )
        if (author == me) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp).background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton({ showViewers = true; paused = true }) {
                    Text("👁 ${story.viewerIds.size}", color = Color.White)
                }
                TextButton({ confirmDelete = true; paused = true }) {
                    Text(stringResource(Res.string.story_delete), color = Color(0xFFFF6B6B))
                }
            }
        }
    }

    if (reportingStory) ReportDialog({ reportingStory = false; paused = false }) { reason ->
        moderation.report(com.mariomanhique.drip.domain.ReportTarget.USER, author, reason); reportingStory = false; paused = false
    }

    if (confirmDelete) DripAlertDialog(
        onDismissRequest = { confirmDelete = false; paused = false },
        title = { Text(stringResource(Res.string.story_delete)) },
        confirmButton = {
            TextButton({
                confirmDelete = false
                vm.delete(story.id)
                if (stories.size == 1) vm.close() else { index = i.coerceAtMost(stories.size - 2); paused = false }
            }) { Text(stringResource(Res.string.story_delete), color = Color(0xFFFF6B6B)) }
        },
        dismissButton = { TextButton({ confirmDelete = false; paused = false }) { Text(stringResource(Res.string.story_close)) } },
    )

    if (showViewers) DripAlertDialog(
        onDismissRequest = { showViewers = false; paused = false },
        confirmButton = { TextButton({ showViewers = false; paused = false }) { Text(stringResource(Res.string.story_close)) } },
        title = { Text(stringResource(Res.string.story_viewers)) },
        text = {
            if (story.viewerIds.isEmpty()) Text(stringResource(Res.string.story_no_viewers), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                story.viewerIds.forEach { id ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.user(id)?.let { Avatar(it, 32.dp) }
                        Text(state.user(id)?.displayName.orEmpty())
                    }
                }
            }
        },
    )
}

private const val MIN_TRIM_MS = 1000L

@Composable
internal fun TrimDialog(
    media: com.mariomanhique.drip.ui.PickedMedia,
    busy: Boolean,
    onCancel: () -> Unit,
    onConfirm: (startMs: Long, endMs: Long, crop: com.mariomanhique.drip.ui.VideoCrop?, caption: String, mute: Boolean) -> Unit,
    state: DripState? = null,
    audience: androidx.compose.runtime.MutableState<com.mariomanhique.drip.domain.StoryAudience>? = null,
) {
    val picker = LocalPhotoPicker.current
    val total = media.durationMs.coerceAtLeast(1L)
    val maxMs = com.mariomanhique.drip.ui.MAX_VIDEO_MS
    var startMs by remember { mutableStateOf(0L) }
    var endMs by remember { mutableStateOf(minOf(maxMs, total)) }
    var caption by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var mute by remember { mutableStateOf(false) }
    var seekTo by remember { mutableStateOf(0L) }
    var playhead by remember { mutableStateOf(0L) }
    var seekNonce by remember { mutableStateOf(0) }
    var crop by remember { mutableStateOf<com.mariomanhique.drip.ui.VideoCrop?>(null) }
    var showCrop by remember { mutableStateOf(false) }
    var frames by remember { mutableStateOf<List<String>>(emptyList()) }
    var barWidth by remember { mutableStateOf(1f) }
    LaunchedEffect(media.uri) { picker.videoFrames(media, 10) { frames = it } }
    fun fmt(ms: Long): String { val s = ms / 1000; return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }
    val handle = 18.dp

    if (showCrop) media.thumbUri?.let { frame ->
        com.mariomanhique.drip.ui.CropDialog(frame, { showCrop = false }, videoFrame = true) { l, t, r, b ->
            showCrop = false
            crop = if (l <= 0.001f && t <= 0.001f && r >= 0.999f && b >= 0.999f) null else com.mariomanhique.drip.ui.VideoCrop(l, t, r, b)
        }
    }
    com.mariomanhique.drip.ui.FullscreenOverlay(onCancel) {
        com.mariomanhique.drip.ui.HideTabBarWhileShown()
        Box(Modifier.fillMaxSize().background(Color.Black).imePadding()) {
            Box(Modifier.fillMaxSize().clipToBounds()) {
                com.mariomanhique.drip.ui.TrimPlayer(media.uri, startMs, endMs, playing && !busy, Modifier.fillMaxSize().graphicsLayer {
                    crop?.let { c ->
                        val s = minOf(1f / (c.r - c.l).coerceAtLeast(0.05f), 1f / (c.b - c.t).coerceAtLeast(0.05f))
                        val cx = (c.l + c.r) / 2; val cy = (c.t + c.b) / 2
                        scaleX = s; scaleY = s
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(cx, cy)
                        translationX = (0.5f - cx) * size.width; translationY = (0.5f - cy) * size.height
                    }
                }, mute, seekTo, seekNonce, onTap = { if (!busy) playing = !playing }) { playhead = it }
                if (!playing) Box(Modifier.align(Alignment.Center).size(72.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(40.dp))
                }
            }
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).clickable(enabled = !busy) { onCancel() }, contentAlignment = Alignment.Center) {
                        androidx.compose.material3.Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (mute) DripCoral else Color.Black.copy(alpha = 0.5f)).clickable(enabled = !busy) { mute = !mute },
                        contentAlignment = Alignment.Center,
                    ) { androidx.compose.material3.Icon(if (mute) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, null, tint = if (mute) Color.Black else Color.White, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (crop != null) DripCoral else Color.Black.copy(alpha = 0.5f))
                            .clickable(enabled = !busy && media.thumbUri != null) { playing = false; showCrop = true },
                        contentAlignment = Alignment.Center,
                    ) { androidx.compose.material3.Icon(Icons.Filled.Crop, stringResource(Res.string.video_crop), tint = if (crop != null) Color.Black else Color.White, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${fmt(endMs - startMs)} · ${fmt(startMs)} – ${fmt(endMs)}",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                val density = androidx.compose.ui.platform.LocalDensity.current
                Box(Modifier.fillMaxWidth().height(48.dp).onSizeChanged { barWidth = it.width.toFloat() }) {
                    Row(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(Color.DarkGray)) {
                        frames.forEach { AsyncImage(it, null, Modifier.weight(1f).fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                    val startPx = barWidth * startMs / total
                    val endPx = barWidth * endMs / total
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).let { it })
                    Box(
                        Modifier
                            .offset { androidx.compose.ui.unit.IntOffset(startPx.toInt(), 0) }
                            .width(with(density) { (endPx - startPx).toDp() })
                            .fillMaxSize()
                            .border(3.dp, Color.White, RoundedCornerShape(6.dp))
                            .pointerInput(total, barWidth) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val delta = (drag.x / barWidth * total).toLong()
                                    val len = endMs - startMs
                                    val ns = (startMs + delta).coerceIn(0L, total - len)
                                    startMs = ns; endMs = ns + len
                                }
                            },
                    )
                    val headPx = (barWidth * playhead.coerceIn(startMs, endMs) / total)
                    Box(
                        Modifier
                            .offset { androidx.compose.ui.unit.IntOffset(headPx.toInt() - 14.dp.roundToPx(), 0) }
                            .width(28.dp).fillMaxSize()
                            .pointerInput(total, barWidth, startMs, endMs) {
                                var pos = 0f
                                var wasPlaying = false
                                detectDragGestures(onDragStart = { wasPlaying = playing; playing = false; pos = headPx }, onDragEnd = { playing = wasPlaying }, onDragCancel = { playing = wasPlaying }) { change, drag ->
                                    change.consume()
                                    pos = (pos + drag.x).coerceIn(barWidth * startMs / total, barWidth * endMs / total)
                                    val ms = (pos / barWidth * total).toLong()
                                    playhead = ms; seekTo = ms; seekNonce++
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) { Box(Modifier.width(5.dp).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Color.White)) }
                    Box(
                        Modifier
                            .offset { androidx.compose.ui.unit.IntOffset(startPx.toInt() - handle.roundToPx() / 2, 0) }
                            .width(handle).fillMaxSize().clip(RoundedCornerShape(6.dp)).background(Color.White)
                            .pointerInput(total, barWidth) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val ns = (startMs + (drag.x / barWidth * total).toLong())
                                    startMs = ns.coerceIn(maxOf(0L, endMs - maxMs), endMs - MIN_TRIM_MS)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) { androidx.compose.material3.Icon(Icons.Filled.ChevronLeft, null, tint = Color.Black) }
                    Box(
                        Modifier
                            .offset { androidx.compose.ui.unit.IntOffset(endPx.toInt() - handle.roundToPx() / 2, 0) }
                            .width(handle).fillMaxSize().clip(RoundedCornerShape(6.dp)).background(Color.White)
                            .pointerInput(total, barWidth) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val ne = (endMs + (drag.x / barWidth * total).toLong())
                                    endMs = ne.coerceIn(startMs + MIN_TRIM_MS, minOf(total, startMs + maxMs))
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) { androidx.compose.material3.Icon(Icons.Filled.ChevronRight, null, tint = Color.Black) }
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(Res.string.trim_hint, fmt(total)), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
            if (state != null && audience != null) AudienceChip(state, audience, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp))
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                androidx.compose.foundation.text.BasicTextField(
                    value = caption,
                    onValueChange = { caption = it.take(200) },
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 16.dp, vertical = 12.dp),
                    decorationBox = { inner ->
                        if (caption.isEmpty()) Text(stringResource(Res.string.story_caption_hint), color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp)
                        inner()
                    },
                )
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(DripCoral)
                        .clickable(enabled = !busy) { onConfirm(startMs, endMs, crop, caption, mute) }
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                ) {
                    Text(stringResource(if (busy) Res.string.trim_working else Res.string.trim_confirm), color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun CaptionDialog(
    initial: com.mariomanhique.drip.ui.PickedMedia,
    onCancel: () -> Unit,
    onConfirm: (String, com.mariomanhique.drip.ui.PickedMedia) -> Unit,
    state: DripState? = null,
    audience: androidx.compose.runtime.MutableState<com.mariomanhique.drip.domain.StoryAudience>? = null,
    myStickers: List<String> = state?.stickers?.map { it.url }.orEmpty(),
    recentStickers: List<String> = org.koin.compose.koinInject<com.mariomanhique.drip.data.local.SettingsStore>().recentStickers.collectAsState(emptyList()).value,
) {
    var text by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var media by remember { mutableStateOf(initial) }
    var cropping by remember { mutableStateOf(false) }
    val anno = remember { com.mariomanhique.drip.ui.AnnoState() }
    var pickingSticker by remember { mutableStateOf(false) }
    var addingText by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf("") }
    val blurrer = com.mariomanhique.drip.ui.LocalFaceBlurrer.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val tooBig = media.isVideo && (media.durationMs > com.mariomanhique.drip.ui.MAX_VIDEO_MS || media.sizeBytes > com.mariomanhique.drip.ui.MAX_VIDEO_BYTES)
    com.mariomanhique.drip.ui.FullscreenOverlay(onCancel) {
        com.mariomanhique.drip.ui.HideTabBarWhileShown()
        Box(Modifier.fillMaxSize().background(Color.Black).imePadding()) {
            if (media.isVideo) {
                Box(Modifier.fillMaxSize()) {
                    com.mariomanhique.drip.ui.TrimPlayer(media.uri, 0L, media.durationMs.coerceAtLeast(1L), playing, Modifier.fillMaxSize(), onTap = { playing = !playing })
                    if (!playing) Box(Modifier.align(Alignment.Center).size(72.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(40.dp))
                    }
                }
                val secs = media.durationMs / 1000
                Text(
                    "${secs / 60}:${(secs % 60).toString().padStart(2, '0')} · ${(media.sizeBytes / 1024 / 102.4).toLong() / 10.0} MB" + if (tooBig) " — " + stringResource(Res.string.video_too_long) else "",
                    color = if (tooBig) Color(0xFFFF6B6B) else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 20.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 12.dp, vertical = 8.dp),
                )
            } else if (blurrer != null) com.mariomanhique.drip.ui.AnnotatedPhoto(media.uri, anno, Modifier.fillMaxSize())
            else AsyncImage(media.thumbUri ?: media.uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(
                Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp).size(40.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f)).clickable { onCancel() },
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
            if (!media.isVideo && blurrer != null) Column(
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = if (audience != null) 72.dp else 16.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                @Composable
                fun Tool(icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean = false, onClick: () -> Unit) = Box(
                    Modifier.size(40.dp).clip(CircleShape).background(if (active) DripCoral else Color.Black.copy(alpha = 0.5f)).clickable { onClick() },
                    contentAlignment = Alignment.Center,
                ) { androidx.compose.material3.Icon(icon, null, tint = if (active) Color.Black else Color.White, modifier = Modifier.size(20.dp)) }
                Tool(Icons.Filled.Crop) {
                    if (anno.isEmpty) cropping = true
                    else scope.launch {
                        blurrer.annotate(media.uri, anno.strokes.toList(), anno.texts.toList())?.let { media = media.copy(uri = it, thumbUri = null); anno.clear() }
                        cropping = true
                    }
                }
                Tool(Icons.Filled.Edit, anno.drawing) { anno.drawing = !anno.drawing }
                Tool(Icons.Filled.TextFields) { textDraft = ""; addingText = true }
                Tool(Icons.Filled.EmojiEmotions) { pickingSticker = true }
                if (!anno.isEmpty) Tool(Icons.AutoMirrored.Filled.Undo) { anno.undo() }
            }
            if (!media.isVideo && blurrer != null && (anno.drawing || !anno.isEmpty)) Row(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 76.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                com.mariomanhique.drip.ui.AnnoColors.forEach { c ->
                    Box(Modifier.size(if (anno.color == c) 28.dp else 22.dp).clip(CircleShape).background(c).clickable { anno.color = c })
                }
            }
            if (cropping) com.mariomanhique.drip.ui.CropDialog(media.uri, { cropping = false }) { l, t, r, b ->
                cropping = false
                scope.launch { blurrer?.crop(media.uri, l, t, r, b)?.let { anno.clear(); media = media.copy(uri = it, thumbUri = null) } }
            }
            if (state != null && audience != null) AudienceChip(state, audience, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp))
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                androidx.compose.foundation.text.BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(200) },
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 16.dp, vertical = 12.dp),
                    decorationBox = { inner ->
                        if (text.isEmpty()) Text(stringResource(Res.string.story_caption_hint), color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp)
                        inner()
                    },
                )
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(if (tooBig) Color.Gray else DripCoral).clickable(enabled = !tooBig) {
                        if (anno.isEmpty || blurrer == null) onConfirm(text, media)
                        else scope.launch {
                            val u = blurrer.annotate(media.uri, anno.strokes.toList(), anno.texts.toList())
                            onConfirm(text, if (u != null) media.copy(uri = u, thumbUri = null) else media)
                        }
                    }.padding(horizontal = 22.dp, vertical = 14.dp),
                ) { Text(stringResource(Res.string.trim_confirm), color = Color.Black, fontWeight = FontWeight.Bold) }
            }
            if (pickingSticker) {
                val emojiList = remember { listOf("😀","😂","😍","🥹","😎","🤩","😭","😡","🥳","🤯","🙈","💀","🔥","✨","💯","❤️","💔","👍","🙏","👏","💪","👀","🎉","🍕","🍔","☕","🌹","🌈","⭐","💎","👑","🎧") }
                val stickerList = remember(myStickers, recentStickers) { (recentStickers + myStickers).distinct().filter { it.startsWith("http") || it.startsWith("file") } }
                var emojiTab by remember { mutableStateOf(stickerList.isEmpty()) }
                val items = if (emojiTab) emojiList else stickerList
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)).clickable { pickingSticker = false }, contentAlignment = Alignment.BottomCenter) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Color(0xFF1C1C1E)).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {}.navigationBarsPadding().padding(12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            listOf(false, true).forEach { isEmojiTab ->
                                Box(
                                    Modifier.clip(RoundedCornerShape(50)).background(if (emojiTab == isEmojiTab) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                                        .clickable { emojiTab = isEmojiTab }.padding(horizontal = 28.dp, vertical = 8.dp),
                                ) {
                                    val tint = if (emojiTab == isEmojiTab) Color.White else Color.White.copy(alpha = 0.55f)
                                    if (isEmojiTab) androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.EmojiEmotions, null, Modifier.size(26.dp), tint = tint)
                                    else Box(Modifier.size(26.dp)) { SmileyIcon(tint) }
                                }
                            }
                        }
                        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(if (emojiTab) 6 else 4),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 360.dp),
                        ) {
                            items(items.size) { i ->
                                val item = items[i]
                                Box(Modifier.aspectRatio(1f).padding(2.dp).clickable {
                                    if (emojiTab) anno.addSticker(item) else anno.addStickerImage(item)
                                    pickingSticker = false
                                }, contentAlignment = Alignment.Center) {
                                    if (emojiTab) Text(item, fontSize = 30.sp)
                                    else coil3.compose.AsyncImage(item, null, Modifier.fillMaxSize().padding(4.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                                }
                            }
                        }
                    }
                }
            }
            if (addingText) {
                val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                val commit = { if (textDraft.isNotBlank()) anno.addText(textDraft.trim()); addingText = false }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { commit() }.imePadding(), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = textDraft,
                        onValueChange = { textDraft = it.take(60) },
                        textStyle = androidx.compose.ui.text.TextStyle(color = anno.color, fontSize = (anno.textSize / 0.06f * 30f).sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { commit() }),
                        modifier = Modifier.padding(32.dp).focusRequester(focus),
                    )
                    androidx.compose.material3.Slider(
                        value = anno.textSize,
                        onValueChange = { anno.textSize = it },
                        valueRange = 0.03f..0.15f,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(start = 40.dp, end = 40.dp, bottom = 64.dp),
                    )
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        com.mariomanhique.drip.ui.AnnoColors.forEach { c ->
                            Box(Modifier.size(if (anno.color == c) 28.dp else 22.dp).clip(CircleShape).background(c).clickable { anno.color = c })
                        }
                    }
                    Text(stringResource(Res.string.done), color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp).clickable { commit() })
                }
            }
        }
    }
}
