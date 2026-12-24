package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.AppNotification
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.NotificationType
import com.mariomanhique.drip.presentation.feed.FeedViewModel
import com.mariomanhique.drip.presentation.navigation.Screen
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.Avatar
import com.mariomanhique.drip.ui.SectionTitle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun NotificationsScreen(state: DripState, vm: FeedViewModel = koinViewModel()) {
    val all = state.notifications.filter { !state.isBlocked(it.actorId) }
    var shown by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(20) }
    val items = all.take(shown)
    // Mark as read on leave so the unread highlight is still visible while the screen is open.
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.markNotificationsRead() } }
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = com.mariomanhique.drip.ui.LocalBottomBarInset.current),
    ) {
        item { Column(Modifier.padding(16.dp)) { SectionTitle(stringResource(Res.string.notifications)) } }
        if (items.isEmpty() && "notifications" !in state.loaded) items(7) { com.mariomanhique.drip.ui.ListRowSkeleton() }
        else if (items.isEmpty()) item { Text(stringResource(Res.string.notifications_empty), Modifier.padding(16.dp)) }
        items(items, key = { it.id }) { n -> NotificationRow(state, n, vm) }
        if (all.size > shown) item(key = "notif-more-$shown") {
            androidx.compose.material3.TextButton({ shown += 20 }, Modifier.fillMaxWidth()) { androidx.compose.material3.Text(stringResource(Res.string.show_more)) }
        }
    }
}

@Composable
private fun NotificationRow(state: DripState, n: AppNotification, vm: FeedViewModel) {
    val actor = state.user(n.actorId)
    val name = actor?.displayName?.ifBlank { actor.handle } ?: stringResource(Res.string.unknown_user)
    val what = when (n.type) {
        NotificationType.PROPS -> stringResource(Res.string.notif_props)
        NotificationType.COMMENT -> stringResource(Res.string.notif_comment, n.text.orEmpty())
        NotificationType.REPLY -> stringResource(Res.string.notif_reply, n.text.orEmpty())
        NotificationType.COMMENT_FLAME -> stringResource(Res.string.notif_comment_flame)
        NotificationType.FOLLOW -> stringResource(Res.string.notif_follow)
        NotificationType.DUEL -> stringResource(Res.string.notif_duel)
        NotificationType.DUEL_ACCEPTED -> stringResource(Res.string.notif_duel_accepted)
        NotificationType.DUEL_DECLINED -> stringResource(Res.string.notif_duel_declined)
        NotificationType.PRIVATE_INVITE -> stringResource(Res.string.notif_private_invite, n.text.orEmpty())
        NotificationType.BATTLE_VOTE -> stringResource(Res.string.notif_battle_vote, n.text.orEmpty())
    }
    val bg = if (n.read) Color.Transparent else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    Row(
        Modifier.fillMaxWidth().clickable {
            if (n.type == NotificationType.PRIVATE_INVITE && n.challengeId != null) vm.open(Screen.ChallengeDetail(n.challengeId))
            else if (n.type == NotificationType.DUEL || n.type == NotificationType.BATTLE_VOTE) vm.openTab(com.mariomanhique.drip.presentation.navigation.Tab.BATTLES)
            else if (n.type == NotificationType.FOLLOW || n.outfitId == null) vm.openProfile(n.actorId)
            else vm.open(Screen.OutfitDetail(n.outfitId))
        }.background(bg).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val anon = n.type == NotificationType.BATTLE_VOTE
        if (anon) androidx.compose.foundation.layout.Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("🗳️") }
        else if (actor != null) Avatar(actor, 40.dp) else Spacer(Modifier.width(40.dp))
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                if (!anon) { pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append(name); pop(); append(" ") }
                append(what)
            },
            Modifier.weight(1f),
        )
    }
}


