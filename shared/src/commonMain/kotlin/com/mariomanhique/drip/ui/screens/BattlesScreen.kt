package com.mariomanhique.drip.ui.screens

import androidx.compose.ui.draw.clip
import org.koin.compose.viewmodel.koinViewModel
import com.mariomanhique.drip.presentation.battles.BattlesViewModel
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.material3.Button
import com.mariomanhique.drip.domain.voteShare
import com.mariomanhique.drip.resources.battle_share_for_votes
import com.mariomanhique.drip.resources.share_unavailable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.mariomanhique.drip.ui.PhotoViewer
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.Battle
import com.mariomanhique.drip.domain.battleShare
import com.mariomanhique.drip.ui.ShareRow
import androidx.compose.foundation.layout.Box
import com.mariomanhique.drip.domain.BattleStatus
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.Outfit
import com.mariomanhique.drip.domain.Rules
import com.mariomanhique.drip.domain.participantsOf
import com.mariomanhique.drip.domain.votableBattles
import com.mariomanhique.drip.resources.drop_a_fit
import com.mariomanhique.drip.resources.battles_intro
import com.mariomanhique.drip.resources.battle_vote_count
import com.mariomanhique.drip.resources.battles_tab_vote
import com.mariomanhique.drip.resources.battles_tab_mine
import com.mariomanhique.drip.resources.battles_status_none
import com.mariomanhique.drip.resources.battles_start_hint
import com.mariomanhique.drip.ui.OutfitArt
import com.mariomanhique.drip.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * Anonymous, randomised voting (RULES.md section 3). Voters see "Look A / Look B" with no names, no live counts
 * and only battles they are eligible for. Participants see a read-only status card for their own showdowns.
 */
@Composable
fun BattlesScreen(state: DripState, vm: BattlesViewModel = koinViewModel()) {
    val me = state.currentUserId ?: return
    val now = vm.nowMs()
    val toVote = state.votableBattles(me, now)
    val mine = state.battles.filter { me in state.participantsOf(it) || (it.status == BattleStatus.WAITING && it.creatorId == me) }.reversed()
    val duels = state.duels.filter { it.status == "PENDING" && it.expiresAt > now }
    var tab by remember { mutableIntStateOf(0) }
    var voteLimit by remember { mutableIntStateOf(10) }
    var mineLimit by remember { mutableIntStateOf(10) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(listState, tab) {
        androidx.compose.runtime.snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index to listState.layoutInfo.totalItemsCount }.collect { (last, total) ->
            if (last != null && last >= total - 3) { if (tab == 0) voteLimit += 10 else mineLimit += 10 }
        }
    }
    Column(Modifier.fillMaxSize()) {
        TabRow(tab, containerColor = androidx.compose.ui.graphics.Color.Transparent) {
            Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(Res.string.battles_tab_vote)) })
            Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(Res.string.battles_tab_mine)) })
        }
        LazyColumn(state = listState, contentPadding = com.mariomanhique.drip.ui.bottomBarListPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (tab == 0) {
                item {
                    Text(stringResource(Res.string.battles_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                if (toVote.isEmpty() && "battles" !in state.loaded) items(2) { com.mariomanhique.drip.ui.OutfitCardSkeleton() }
                else if (toVote.isEmpty()) item {
                    Text(stringResource(Res.string.battles_empty), Modifier.fillMaxWidth().padding(vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                items(toVote.take(voteLimit), key = { "v${it.id}" }) { VoteCard(state, it) { o -> vm.vote(it.id, o) } }
            } else {
                if (duels.isNotEmpty()) {
                    item { Text(stringResource(Res.string.duel_requests), style = MaterialTheme.typography.titleMedium) }
                    items(duels, key = { "d${it.id}" }) { DuelCard(state, it, me, vm) }
                }
                if (mine.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(Res.string.battles_status_none), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(Res.string.battles_start_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Button({ vm.open(com.mariomanhique.drip.presentation.navigation.Screen.Create()) }) { Text(stringResource(Res.string.drop_a_fit)) }
                    }
                }
                items(mine.take(mineLimit), key = { "m${it.id}" }) { OwnBattleCard(state, it, me) { m -> vm.toast(m) } }
            }
        }
    }
}

/** Landing screen for invite links: shows the shared showdown to vote on, or why it can't be voted on. */
@Composable
fun BattleDetailScreen(state: DripState, battleId: String, vm: BattlesViewModel = koinViewModel()) {
    val me = state.currentUserId ?: return
    val battle = state.battles.firstOrNull { it.id == battleId }
    val votable = battle != null && state.votableBattles(me, vm.nowMs()).any { it.id == battleId }
    val mine = battle != null && (me in state.participantsOf(battle) || battle.creatorId == me)
    LazyColumn(contentPadding = com.mariomanhique.drip.ui.bottomBarListPadding()) {
        item {
            when {
                battle == null && "battles" !in state.loaded -> com.mariomanhique.drip.ui.OutfitCardSkeleton()
                battle == null -> BattleNote(stringResource(Res.string.battle_link_missing))
                votable -> VoteCard(state, battle) { o -> vm.vote(battle.id, o) }
                mine -> OwnBattleCard(state, battle, me) { m -> vm.toast(m) }
                else -> BattleNote(stringResource(Res.string.battle_link_unavailable))
            }
        }
    }
}

@Composable
private fun BattleNote(text: String) =
    Text(text, Modifier.fillMaxWidth().padding(vertical = 32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)

@Composable
fun VoteCard(state: DripState, battle: Battle, onVote: (String) -> Unit) {
    val a = state.outfit(battle.outfitAId) ?: return
    val b = state.outfit(battle.outfitBId ?: return) ?: return
    Card(shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Text("⚔️ VS", Modifier.padding(start = 12.dp, top = 12.dp), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Side(stringResource(Res.string.battles_look_a), a, Modifier.weight(1f)) { onVote(a.id) }
            Side(stringResource(Res.string.battles_look_b), b, Modifier.weight(1f)) { onVote(b.id) }
        }
    }
}

@Composable
private fun Side(label: String, outfit: Outfit, modifier: Modifier, onVote: () -> Unit) {
    var viewing by remember { mutableStateOf(false) }
    if (viewing) PhotoViewer(outfit) { viewing = false }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutfitArt(outfit, Modifier.fillMaxWidth().height(180.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).clickable { viewing = true }, 56)
        Text(outfit.caption, maxLines = 2, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onVote, Modifier.fillMaxWidth()) { Text(stringResource(Res.string.battles_vote, label)) }
    }
}

@Composable
fun OwnBattleCard(state: DripState, battle: Battle, me: String, onToast: (String) -> Unit) {
    val mineId = listOf(battle.outfitAId, battle.outfitBId).firstOrNull { state.outfit(it ?: "")?.authorId == me }
        ?: if (battle.creatorId == me) battle.outfitAId else battle.outfitBId ?: battle.outfitAId
    val won = battle.winnerOutfitId == mineId
    val status = stringResource(when (battle.status) {
        BattleStatus.WAITING -> Res.string.battle_waiting
        BattleStatus.VOTING -> Res.string.battle_voting
        BattleStatus.UNDER_REVIEW -> Res.string.battle_review
        BattleStatus.VOID -> Res.string.battle_void
        BattleStatus.CLOSED -> when {
            battle.draw -> Res.string.battle_draw
            won -> Res.string.battle_won
            else -> Res.string.battle_lost
        }
    })
    val opponent = (listOf(battle.outfitAId, battle.outfitBId).firstOrNull { it != null && it != mineId })
        ?.let { state.outfit(it) }
    Card(shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            state.outfit(mineId)?.let { OutfitArt(it, Modifier.weight(1f).height(100.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)), 36) }
            if (opponent != null && battle.closed) OutfitArt(opponent, Modifier.weight(1f).height(100.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)), 36)
            val emoji = when (battle.status) {
                BattleStatus.WAITING -> "⏳"
                BattleStatus.VOTING -> "🗳️"
                BattleStatus.UNDER_REVIEW -> "🔍"
                BattleStatus.VOID -> "🚫"
                BattleStatus.CLOSED -> if (battle.draw) "🤝" else if (won) "🏆" else "💔"
            }
            Column(Modifier.weight(2f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$emoji $status", style = MaterialTheme.typography.titleSmall,
                    color = if (battle.closed && won && !battle.draw) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                if (battle.voteCount > 0 && !battle.closed) {
                    androidx.compose.animation.AnimatedContent(battle.voteCount, label = "votes") { n ->
                        Text(
                            stringResource(Res.string.battle_vote_count, n),
                            Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), androidx.compose.foundation.shape.RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        if (battle.status == BattleStatus.VOTING && battle.voteCount < 10) {
            val sharer = com.mariomanhique.drip.ui.LocalSharer.current
            val unavailable = stringResource(Res.string.share_unavailable, "More…")
            androidx.compose.material3.TextButton(
                onClick = { if (state.voteShare(battle, me)?.let { sharer.share(com.mariomanhique.drip.domain.ShareTarget.MORE, it) } != true) onToast(unavailable) },
                Modifier.padding(start = 4.dp, bottom = 4.dp),
            ) { Text(stringResource(Res.string.battle_share_for_votes)) }
        }
        state.battleShare(battle, me)?.let { Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) { ShareRow(it) { m -> onToast(m) } } }
    }
}

@Composable
private fun DuelCard(state: DripState, duel: com.mariomanhique.drip.domain.DuelRequest, me: String, vm: BattlesViewModel) {
    val incoming = duel.toId == me
    val other = state.user(if (incoming) duel.fromId else duel.toId)
    val name = other?.displayName?.ifBlank { other.handle }.orEmpty()
    val a = state.outfit(duel.fromOutfitId)
    val b = state.outfit(duel.toOutfitId)
    Card(shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (incoming) stringResource(Res.string.duel_incoming, name) else stringResource(Res.string.duel_outgoing, name),
                style = MaterialTheme.typography.bodyMedium,
            )
            var viewing by remember { mutableStateOf<Outfit?>(null) }
            viewing?.let { PhotoViewer(it) { viewing = null } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val (mineOutfit, theirOutfit) = if (incoming) b to a else a to b
                listOf(
                    theirOutfit to stringResource(Res.string.duel_theirs),
                    mineOutfit to stringResource(Res.string.duel_yours),
                ).forEach { (o, label) ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (o != null) OutfitArt(o, Modifier.fillMaxWidth().height(200.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).clickable { viewing = o })
                    }
                }
            }
            if (incoming) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ vm.respond(duel.id, true) }, Modifier.weight(1f)) { Text(stringResource(Res.string.duel_accept)) }
                androidx.compose.material3.OutlinedButton({ vm.respond(duel.id, false) }, Modifier.weight(1f)) { Text(stringResource(Res.string.duel_decline)) }
            }
        }
    }
}
