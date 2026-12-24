package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Crop
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import com.mariomanhique.drip.domain.Constraint
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.appendInlineContent
import com.mariomanhique.drip.domain.Badge
import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.Outfit
import com.mariomanhique.drip.domain.ReportStatus
import com.mariomanhique.drip.domain.ReportTarget
import com.mariomanhique.drip.domain.Rules
import com.mariomanhique.drip.domain.badgesFor
import com.mariomanhique.drip.domain.statsFor
import com.mariomanhique.drip.ui.Avatar
import com.mariomanhique.drip.ui.BadgeChip
import com.mariomanhique.drip.ui.CategoryChips
import com.mariomanhique.drip.ui.DripCoral
import com.mariomanhique.drip.presentation.create.CreateOutfitViewModel
import com.mariomanhique.drip.presentation.profile.ProfileViewModel
import com.mariomanhique.drip.presentation.profile.SettingsViewModel
import org.koin.compose.viewmodel.koinViewModel
import com.mariomanhique.drip.ui.EmptyState
import com.mariomanhique.drip.ui.OutfitArt
import com.mariomanhique.drip.ui.Pill
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.domain.BattleStatus
import com.mariomanhique.drip.domain.participantsOf
import com.mariomanhique.drip.ui.localizedLabel
import com.mariomanhique.drip.ui.reportReasonLabel
import com.mariomanhique.drip.ui.localizedPledge
import com.mariomanhique.drip.ui.localizedTitle
import com.mariomanhique.drip.ui.localizedCriteria
import com.mariomanhique.drip.ui.localizedCommunityRules
import org.jetbrains.compose.resources.stringResource
import com.mariomanhique.drip.presentation.navigation.Screen
import com.mariomanhique.drip.ui.SectionTitle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(state: DripState, userId: String, vm: ProfileViewModel = koinViewModel()) {
    val user = state.user(userId)
    if (user == null) { EmptyState(stringResource(Res.string.user_not_found)); return }
    val isMe = userId == state.currentUserId
    val stats = state.statsFor(userId)
    val badges = state.badgesFor(userId)
    val mine = state.outfits.filter { it.authorId == userId && !it.hidden && !state.isPrivateEntry(it) }
    val outfits = mine.filter { !it.archived }
    val battleIds = state.battles.flatMap { listOfNotNull(it.outfitAId, it.outfitBId) }.toSet()
    var tab by remember { mutableStateOf(0) }
    var showLedger by remember { mutableStateOf(false) }
    var showAllBadges by remember { mutableStateOf(false) }
    val mutual = !isMe && state.isFollowing(userId) && state.currentUserId?.let { (userId to it) in state.follows } == true
    var showViewers by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(userId) { if (!isMe) vm.viewProfile(userId) }
    androidx.compose.runtime.DisposableEffect(userId, mutual) {
        vm.watchPresence(if (mutual) userId else null)
        onDispose { vm.watchPresence(null) }
    }

    val scroll = rememberScrollState()
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(16.dp).padding(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Avatar(user, 72.dp)
            Column(Modifier.weight(1f)) {
                val badgeId = "premium"
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        append(user.displayName)
                        if (user.premium) { append(" "); appendInlineContent(badgeId, "✓") }
                    },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    inlineContent = mapOf(badgeId to androidx.compose.foundation.text.InlineTextContent(
                        androidx.compose.ui.text.Placeholder(20.sp, 20.sp, androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter),
                    ) { PremiumBadge(20.dp) }),
                )
                Text("@${user.handle}${if (user.country.isNotBlank()) " · ${user.country}" else ""}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (mutual) PresenceLine(state.presence[userId], state.activityHidden)
            }
            if (isMe) androidx.compose.material3.IconButton({ vm.open(Screen.Settings) }) {
                val c = MaterialTheme.colorScheme.onBackground
                androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
                    val sw = 2.dp.toPx()
                    listOf(0.22f to 1f, 0.5f to 0.72f, 0.78f to 0.44f).forEach { (y, w) ->
                        drawLine(c, androidx.compose.ui.geometry.Offset(size.width * (1 - w), size.height * y), androidx.compose.ui.geometry.Offset(size.width, size.height * y), sw, androidx.compose.ui.graphics.StrokeCap.Round)
                    }
                }
            }
        }
        if (user.bio.isNotBlank()) Text(user.bio)
        if (user.interests.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            user.interests.forEach { Pill("${it.emoji} ${it.localizedLabel()}") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("${outfits.size}", stringResource(Res.string.stat_looks))
            Stat("${state.followers(userId)}", stringResource(Res.string.stat_followers))
            Stat("${state.following(userId)}", stringResource(Res.string.stat_following))
            Stat("${stats.points}", stringResource(Res.string.stat_points))
            Stat(stats.dripScore?.toString() ?: "–", stringResource(Res.string.stat_score))
        }
        if (isMe) {
            ProfileViewsCard(user.profileViewCount, user.premium) { if (user.premium) showViewers = true else vm.open(Screen.Paywall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val pad = PaddingValues(horizontal = 14.dp)
                Button({ vm.open(Screen.Create()) }, contentPadding = pad) { Text(stringResource(Res.string.drop_a_fit), maxLines = 1, softWrap = false) }
                OutlinedButton({ vm.open(Screen.Closet) }, contentPadding = pad) { Text(stringResource(Res.string.closet_title), maxLines = 1, softWrap = false) }
                OutlinedButton({ vm.open(Screen.EditProfile) }, contentPadding = pad) { Text(stringResource(Res.string.edit), maxLines = 1, softWrap = false) }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ vm.toggleFollow(userId) }) { Text(stringResource(if (state.isFollowing(userId)) Res.string.stat_following else Res.string.follow)) }
                if (!state.isBlocked(userId)) OutlinedButton({ vm.open(Screen.Chat(userId)) }) { Text(stringResource(Res.string.message)) }
            }
        }

        if (showViewers) com.mariomanhique.drip.ui.DripAlertDialog(
            onDismissRequest = { showViewers = false },
            title = { Text(stringResource(Res.string.profile_viewers)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.profileViews.isEmpty()) Text(stringResource(Res.string.no_profile_views))
                    state.profileViews.take(50).forEach { v ->
                        val u = state.user(v.viewerId) ?: return@forEach
                        Row(Modifier.fillMaxWidth().clickable { showViewers = false; vm.open(Screen.UserProfile(u.id)) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Avatar(u, 36.dp)
                            Column {
                                Text(u.displayName, fontWeight = FontWeight.SemiBold)
                                Text("@${u.handle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ showViewers = false }) { Text(stringResource(Res.string.done)) } },
        )

        SectionTitle(stringResource(Res.string.badges))
        FlowRow(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (isMe) Badge.entries.filter { showAllBadges || it in badges }.forEach { BadgeChip(it, it in badges) }
            else if (badges.isEmpty()) Text(stringResource(Res.string.no_badges), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else badges.forEach { BadgeChip(it) }
        }
        if (isMe) {
            val nextBadge = Badge.entries.firstOrNull { it !in badges }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (nextBadge != null) stringResource(Res.string.next_up, nextBadge.localizedTitle(), nextBadge.localizedCriteria())
                    else stringResource(Res.string.next_up_all),
                    Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton({ showAllBadges = !showAllBadges }) { Text(stringResource(if (showAllBadges) Res.string.hide_locked_badges else Res.string.show_locked_badges), fontSize = 12.sp) }
            }
            TextButton({ showLedger = !showLedger }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text(stringResource(if (showLedger) Res.string.hide_history else Res.string.show_history), fontSize = 12.sp) }
            if (showLedger) {
                val events = state.ledger.filter { it.userId == userId }.reversed()
                if (events.isEmpty()) Text(stringResource(Res.string.no_points))
                events.forEach {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(it.reason, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Text("+${it.points}", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        val tabs = listOfNotNull(
            stringResource(Res.string.fits),
            stringResource(Res.string.tab_arena),
            if (isMe) stringResource(Res.string.tab_archived) else null,
        )
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { i, glyph ->
                val selected = tab == i
                Column(
                    Modifier.weight(1f).clickable { tab = i }.padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(glyph, style = MaterialTheme.typography.titleSmall,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(2.dp)
                        .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent))
                }
            }
        }
        val shown = when (tab) {
            1 -> outfits.filter { it.challengeId != null || it.id in battleIds }
            2 -> mine.filter { it.archived }
            else -> outfits
        }
        if (shown.isEmpty() && !state.feedLoaded) com.mariomanhique.drip.ui.GridSkeleton()
        else if (shown.isEmpty()) EmptyState(stringResource(when (tab) {
            1 -> Res.string.no_compete_fits
            2 -> Res.string.no_archived_fits
            else -> if (isMe) Res.string.no_fits_mine else Res.string.no_fits_dropped
        }))
        var gridCount by remember(tab) { mutableStateOf(GRID_PAGE_SIZE) }
        shown.sortedByDescending { it.createdAt }.take(gridCount).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { o -> OutfitThumb(o, Modifier.weight(1f)) { vm.open(Screen.OutfitDetail(o.id)) } }
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        if (shown.size > gridCount) androidx.compose.runtime.LaunchedEffect(gridCount, shown.size) {
            androidx.compose.runtime.snapshotFlow { scroll.maxValue - scroll.value < 800 }.first { it }
            gridCount += GRID_PAGE_SIZE
        }
    }
}

@Composable
private fun OutfitThumb(o: Outfit, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick)) {
        OutfitArt(o, Modifier.fillMaxWidth().height(110.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)), 40)
        Text("🔥 ${o.props}", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EditProfileScreen(state: DripState, vm: ProfileViewModel = koinViewModel()) {
    val me = state.currentUser ?: return
    var name by remember { mutableStateOf(me.displayName) }
    var bio by remember { mutableStateOf(me.bio) }
    var interests by remember { mutableStateOf(me.interests) }
    var photoUri by remember { mutableStateOf<String?>(null) }
    val picker = com.mariomanhique.drip.ui.LocalPhotoPicker.current
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(me.copy(photoUri = photoUri ?: me.photoUri), 96.dp)
            OutlinedButton({ picker.pick { if (it != null) photoUri = it } }) { Text(stringResource(if (me.photoUri == null && photoUri == null) Res.string.add_photo else Res.string.change_photo)) }
        }
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.display_name)) }, singleLine = true)
        OutlinedTextField(bio, { bio = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.bio)) })
        SectionTitle(stringResource(Res.string.style_interests))
        Text(stringResource(Res.string.interests_hint), style = MaterialTheme.typography.bodySmall)
        InterestPicker(interests) { interests = it }
        Button({ vm.saveProfile(name, bio, interests, photoUri) }, Modifier.fillMaxWidth()) { Text(stringResource(Res.string.save)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InterestPicker(selected: Set<Category>, onChange: (Set<Category>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Category.entries.forEach { c ->
            androidx.compose.material3.FilterChip(
                c in selected,
                { onChange(if (c in selected) selected - c else selected + c) },
                { Text("${c.emoji} ${c.localizedLabel()}") },
            )
        }
    }
}

private val palettes = listOf(
    listOf(0xFF1F1B3A, 0xFF8B5CF6), listOf(0xFF111827, 0xFF374151), listOf(0xFFF59E0B, 0xFFEF4444),
    listOf(0xFF065F46, 0xFF34D399), listOf(0xFF0EA5E9, 0xFF1E3A8A), listOf(0xFFF9A8D4, 0xFFFDE68A),
)
private val emojis = listOf("🧥", "👟", "👗", "🕶️", "👔", "🧢", "👜", "⌚", "🧣", "👖", "👕", "🩳", "🏋️", "💼")

@Composable
fun CreateOutfitScreen(state: DripState, challengeId: String?, duelTargetId: String? = null, initialPhoto: String? = null, vm: CreateOutfitViewModel = koinViewModel()) {
    var caption by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(state.challenges.firstOrNull { it.id == challengeId }?.category ?: Category.STREETWEAR) }
    val palette = palettes.first()
    var emoji by remember { mutableStateOf(emojis.first()) }
    val challenge = state.challenges.firstOrNull { it.id == challengeId }
    var originalUri by remember { mutableStateOf(initialPhoto) }
    var blurred by remember { mutableStateOf<com.mariomanhique.drip.ui.BlurResult?>(null) }
    var hideFace by remember { mutableStateOf(true) }
    var blurring by remember { mutableStateOf(false) }
    var cropping by remember { mutableStateOf<String?>(null) }
    val picker = com.mariomanhique.drip.ui.LocalPhotoPicker.current
    val blurrer = com.mariomanhique.drip.ui.LocalFaceBlurrer.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val photoUri = if (hideFace && blurred != null) blurred!!.uri else originalUri
    val preview = Outfit("preview", "", caption, category, palette, emoji, 0, photoUri = photoUri)

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        challenge?.let { Pill(stringResource(Res.string.entering, it.title)) }
        Box(Modifier.fillMaxWidth().then(if (photoUri != null) Modifier.aspectRatio(4f / 5f) else Modifier.height(320.dp)).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))) {
            OutfitArt(preview, Modifier.matchParentSize())
        }
        val applyPhoto: (String) -> Unit = { uri ->
            originalUri = uri
            blurred = null
            if (blurrer != null) scope.launch {
                blurring = true
                blurred = blurrer.blur(uri)
                blurring = false
            }
        }
        val onPhoto: (String?) -> Unit = { uri -> if (uri != null) applyPhoto(uri) }
        cropping?.let { src ->
            com.mariomanhique.drip.ui.CropDialog(src, { cropping = null }) { l, t, r, b ->
                cropping = null
                scope.launch { applyPhoto(blurrer?.crop(src, l, t, r, b) ?: src) }
            }
        }
        var photoMenu by remember { mutableStateOf(false) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Button({ photoMenu = true }) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.PhotoCamera, null)
                }
                androidx.compose.material3.DropdownMenu(photoMenu, { photoMenu = false }) {
                    androidx.compose.material3.DropdownMenuItem({ Text(stringResource(Res.string.choose_gallery)) }, { photoMenu = false; picker.pick(onPhoto) })
                    androidx.compose.material3.DropdownMenuItem({ Text(stringResource(Res.string.take_photo)) }, { photoMenu = false; picker.capture(onPhoto) })
                }
            }
            if (photoUri != null && blurrer != null) androidx.compose.material3.OutlinedButton({ cropping = originalUri }) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Crop, null) }
            if (photoUri != null) androidx.compose.material3.OutlinedButton({ originalUri = null; blurred = null }) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Delete, null) }
        }
        if (blurrer != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.hide_my_face))
                    val note = when {
                        blurring -> Res.string.blurring
                        originalUri != null && blurred?.faces == 0 -> Res.string.no_face_found
                        blurred != null && hideFace -> Res.string.faces_blurred
                        else -> Res.string.hide_my_face_hint
                    }
                    Text(stringResource(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                com.mariomanhique.drip.ui.DripSwitch(hideFace, { hideFace = it })
            }
        }
        OutlinedTextField(caption, { caption = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.caption)) })
        SectionTitle(stringResource(Res.string.category))
        CategoryChips(category, { it?.let { c -> category = c } }, allowAll = false)
        SectionTitle(stringResource(Res.string.hero_piece))
        FlowRow2(emojis, emoji) { emoji = it }
        val pledged = challenge != null && challenge.constraint != Constraint.OPEN
        var pledgeOk by remember { mutableStateOf(false) }
        if (pledged) {
            Row(Modifier.clickable { pledgeOk = !pledgeOk }, verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Checkbox(pledgeOk, { pledgeOk = it })
                Text("${challenge!!.constraint.localizedLabel()}: ${challenge.constraint.localizedPledge()}", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Button({ vm.publish(caption, category, palette, emoji, challengeId, pledgeOk, photoUri, duelTargetId) }, Modifier.fillMaxWidth(), enabled = !blurring && (!pledged || pledgeOk)) {
            Text(stringResource(Res.string.drop_it))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRow2(items: List<String>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach {
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(if (it == selected) 2.dp else 0.dp, DripCoral, CircleShape)
                    .clickable { onSelect(it) },
                Alignment.Center,
            ) { Text(it, fontSize = 24.sp) }
        }
    }
}

@Composable
fun SettingsScreen(vm: SettingsViewModel = koinViewModel()) {
    val language by vm.language.collectAsStateWithLifecycle()
    var langOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var deleteFailed by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 8.dp + com.mariomanhique.drip.ui.LocalBottomBarInset.current)) {
        val isPro by com.mariomanhique.drip.billing.Subscriptions.isPro.collectAsStateWithLifecycle()
        if (!isPro) Row(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primary)
                .clickable { vm.open(Screen.Paywall) }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.upgrade_pro), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                Text(stringResource(Res.string.plus_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimary)
            }
            Text("›", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleLarge)
        }
        MenuRow(stringResource(Res.string.language), trailing = if (langOpen) "▴" else "▾") { langOpen = !langOpen }
        if (langOpen) FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.mariomanhique.drip.data.local.AppLanguage.entries.forEach { option ->
                androidx.compose.material3.FilterChip(
                    selected = option == language,
                    onClick = { vm.setLanguage(option) },
                    label = {
                        Text(
                            when (option) {
                                com.mariomanhique.drip.data.local.AppLanguage.SYSTEM -> stringResource(Res.string.language_system)
                                com.mariomanhique.drip.data.local.AppLanguage.ENGLISH -> "English"
                                com.mariomanhique.drip.data.local.AppLanguage.PORTUGUESE -> "Português"
                            },
                        )
                    },
                )
            }
        }
        val hidden by vm.activityHidden.collectAsStateWithLifecycle()
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.hide_activity), fontSize = 16.sp)
                Text(stringResource(Res.string.hide_activity_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            com.mariomanhique.drip.ui.DripSwitch(hidden, { vm.setActivityHidden(it) })
        }
        val voteMuted by vm.muteBattleVotes.collectAsStateWithLifecycle()
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.battle_vote_alerts), fontSize = 16.sp)
                Text(stringResource(Res.string.battle_vote_alerts_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            com.mariomanhique.drip.ui.DripSwitch(!voteMuted, { vm.setMuteBattleVotes(!it) })
        }
        val storiesOn by vm.storiesEnabled.collectAsStateWithLifecycle()
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.stories_show), fontSize = 16.sp)
                Text(stringResource(Res.string.stories_show_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            com.mariomanhique.drip.ui.DripSwitch(storiesOn, { vm.setStoriesEnabled(it) })
        }
        val lockerLimit by vm.lockerLimit.collectAsStateWithLifecycle()
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(stringResource(Res.string.locker_setting), fontSize = 16.sp)
            Text(stringResource(Res.string.locker_setting_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 15, 30, 60, 120).forEach { m ->
                    androidx.compose.material3.FilterChip(
                        selected = lockerLimit == m,
                        onClick = { vm.setLockerLimit(m) },
                        label = { Text(if (m == 0) stringResource(Res.string.locker_off) else "${m}m") },
                    )
                }
            }
        }
        val paused by vm.paused.collectAsStateWithLifecycle()
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.pause_account), fontSize = 16.sp)
                Text(stringResource(Res.string.pause_account_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            com.mariomanhique.drip.ui.DripSwitch(paused, { vm.setPaused(it) })
        }
        MenuRow(stringResource(Res.string.saved)) { vm.open(Screen.Saved) }
        MenuRow(stringResource(Res.string.closet_title)) { vm.open(Screen.Closet) }
        if (isPro) MenuRow(stringResource(Res.string.manage_subscription)) { vm.open(Screen.CustomerCenter) }
        MenuRow(stringResource(Res.string.rules_and_points)) { vm.open(Screen.Rules) }
        val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
        MenuRow(stringResource(Res.string.privacy_policy)) { uriHandler.openUri("https://drip-ae9a5.web.app/privacy") }
        MenuRow(stringResource(Res.string.terms_of_use)) { uriHandler.openUri("https://drip-ae9a5.web.app/terms") }
        MenuRow(stringResource(Res.string.contact_support)) { uriHandler.openUri("https://drip-ae9a5.web.app/support") }
        MenuRow(stringResource(Res.string.log_out), destructive = true) { vm.logout() }
        MenuRow(stringResource(Res.string.delete_account), destructive = true) { confirmDelete = true }
        if (confirmDelete) com.mariomanhique.drip.ui.DripAlertDialog(
            onDismissRequest = { if (!deleting) confirmDelete = false },
            title = { Text(stringResource(Res.string.delete_account)) },
            text = { Text(stringResource(if (deleteFailed) Res.string.delete_account_failed else Res.string.delete_account_confirm)) },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    enabled = !deleting,
                    onClick = {
                        deleting = true
                        deleteFailed = false
                        vm.deleteAccount { deleting = false; deleteFailed = true }
                    },
                ) { Text(stringResource(Res.string.delete_account_action), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(enabled = !deleting, onClick = { confirmDelete = false; deleteFailed = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}

private const val GRID_PAGE_SIZE = 18

@Composable
fun SavedScreen(state: DripState, vm: ProfileViewModel = koinViewModel()) {
    val me = state.currentUser ?: return
    val saved = state.outfits.filter { me.id in it.savedBy && !it.hidden && !it.archived && !state.isPrivateEntry(it) }
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(16.dp).padding(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(stringResource(Res.string.saved))
        if (saved.isEmpty()) Text(stringResource(Res.string.saved_empty))
        var gridCount by remember { mutableStateOf(GRID_PAGE_SIZE) }
        saved.sortedByDescending { it.createdAt }.take(gridCount).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { o -> OutfitThumb(o, Modifier.weight(1f)) { vm.open(Screen.OutfitDetail(o.id)) } }
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        if (saved.size > gridCount) androidx.compose.runtime.LaunchedEffect(gridCount, saved.size) {
            androidx.compose.runtime.snapshotFlow { scroll.maxValue - scroll.value < 800 }.first { it }
            gridCount += GRID_PAGE_SIZE
        }
    }
}

@Composable
fun RulesScreen() {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(Res.string.rules_title))
        localizedCommunityRules().forEach { Text("• $it") }
        SectionTitle(stringResource(Res.string.points_title))
        Text("• " + stringResource(Res.string.points_showdown, Rules.BATTLE_WIN_POINTS, Rules.BATTLE_DRAW_POINTS, Rules.BATTLE_LOSS_POINTS))
        Text("• " + stringResource(Res.string.points_podium, Rules.PODIUM_POINTS.joinToString(" / ") { "+$it" }, Rules.CHALLENGE_ENTRY_POINTS))
        Text("• " + stringResource(Res.string.points_voting, Rules.DAILY_POINTS_CAP))
        Text("• " + stringResource(Res.string.points_score, Rules.MIN_RATED_BATTLES_FOR_SCORE))
        Text("• " + stringResource(Res.string.points_quorum, Rules.QUORUM))
        Text("• " + stringResource(Res.string.points_reports, Rules.REPORTS_TO_AUTO_HIDE))
    }
}

@Composable
private fun MenuRow(title: String, trailing: String = "›", destructive: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 16.sp, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground)
        Text(trailing, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PremiumBadge(size: androidx.compose.ui.unit.Dp = 18.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xFF1D9BF0)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(size * 0.55f)) {
            val w = this.size.width
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.08f, w * 0.55f); lineTo(w * 0.38f, w * 0.85f); lineTo(w * 0.95f, w * 0.18f)
            }
            drawPath(path, androidx.compose.ui.graphics.Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.2f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

@Composable
private fun ProfileViewsCard(count: Int, premium: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("👀", style = MaterialTheme.typography.titleLarge)
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.profile_views_count, count), fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(if (premium) Res.string.see_who_viewed else Res.string.premium_see_who),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!premium) Text("🔒")
    }
}

@Composable
fun PaywallScreen() {
    val navigator: com.mariomanhique.drip.presentation.navigation.Navigator = org.koin.compose.koinInject()
    val options = remember {
        com.revenuecat.purchases.kmp.ui.revenuecatui.PaywallOptions(dismissRequest = { navigator.closePaywall() }) {
            shouldDisplayDismissButton = true
            listener = object : com.revenuecat.purchases.kmp.ui.revenuecatui.PaywallListener {
                override fun onPurchaseCompleted(
                    customerInfo: com.revenuecat.purchases.kmp.models.CustomerInfo,
                    storeTransaction: com.revenuecat.purchases.kmp.models.StoreTransaction,
                ) {
                    com.mariomanhique.drip.billing.Subscriptions.apply(customerInfo)
                    navigator.closePaywall()
                }

                override fun onRestoreCompleted(customerInfo: com.revenuecat.purchases.kmp.models.CustomerInfo) {
                    com.mariomanhique.drip.billing.Subscriptions.apply(customerInfo)
                    if (com.mariomanhique.drip.billing.Subscriptions.isPro.value) navigator.closePaywall()
                }
            }
        }
    }
    com.revenuecat.purchases.kmp.ui.revenuecatui.Paywall(options)
}

@Composable
fun CustomerCenterScreen() {
    val navigator: com.mariomanhique.drip.presentation.navigation.Navigator = org.koin.compose.koinInject()
    com.revenuecat.purchases.kmp.ui.revenuecatui.CustomerCenter(onDismiss = {
        com.mariomanhique.drip.billing.Subscriptions.refresh()
        navigator.goBack()
    })
}
