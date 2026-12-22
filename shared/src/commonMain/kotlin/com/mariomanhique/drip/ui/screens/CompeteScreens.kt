package com.mariomanhique.drip.ui.screens

import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.mariomanhique.drip.ui.DripAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.Constraint
import com.mariomanhique.drip.domain.challengeShare
import com.mariomanhique.drip.ui.ShareRow
import com.mariomanhique.drip.domain.Rules
import com.mariomanhique.drip.domain.challengeStandings
import com.mariomanhique.drip.domain.nextChallengePair
import com.mariomanhique.drip.domain.rankChallenge
import com.mariomanhique.drip.domain.Challenge
import com.mariomanhique.drip.domain.statsFor
import com.mariomanhique.drip.ui.Avatar
import com.mariomanhique.drip.ui.DripCoral
import com.mariomanhique.drip.presentation.challenges.ChallengesViewModel
import org.koin.compose.viewmodel.koinViewModel
import com.mariomanhique.drip.ui.EmptyState
import com.mariomanhique.drip.ui.OutfitArt
import com.mariomanhique.drip.ui.PhotoViewer
import com.mariomanhique.drip.ui.Pill
import com.mariomanhique.drip.presentation.navigation.Screen
import com.mariomanhique.drip.ui.SectionTitle
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.localizedLabel
import com.mariomanhique.drip.ui.localizedPledge
import org.jetbrains.compose.resources.stringResource

@Composable
fun ChallengesScreen(state: DripState, vm: ChallengesViewModel = koinViewModel()) {
    LazyColumn(contentPadding = com.mariomanhique.drip.ui.bottomBarListPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PrivateChallengeBar(state, vm) }
        items(state.challenges.sortedBy { it.closed }, key = { it.id }) { c ->
            Card(
                Modifier.fillMaxWidth().clickable { vm.open(Screen.ChallengeDetail(c.id)) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (c.isPrivate) Pill(stringResource(Res.string.private_pill))
                        Pill(stringResource(if (c.closed) Res.string.challenge_ended else Res.string.challenge_open))
                        if (c.constraint != Constraint.OPEN) Pill("🎯 ${c.constraint.localizedLabel()}")
                        c.category?.let { Pill("${it.emoji} ${it.localizedLabel()}") }
                        c.sponsor?.let { Pill(stringResource(Res.string.challenge_sponsored, it)) }
                    }
                    Text(c.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(c.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(Res.string.challenge_entries, state.rankChallenge(c.id).size), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PrivateChallengeBar(state: DripState, vm: ChallengesViewModel) {
    var code by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                code, { code = it.uppercase().take(6) }, Modifier.weight(1f), singleLine = true,
                placeholder = { Text(stringResource(Res.string.private_code_hint)) },
            )
            Button({ if (vm.joinPrivate(code)) code = "" }, enabled = code.length >= 4) { Text(stringResource(Res.string.private_join)) }
        }
        OutlinedButton({ creating = true }, Modifier.fillMaxWidth()) { Text(stringResource(Res.string.private_create)) }
    }
    if (creating) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var rules by remember { mutableStateOf("") }
        var query by remember { mutableStateOf("") }
        var invited by remember { mutableStateOf(listOf<String>()) }
        val me = state.currentUserId
        val matches = if (query.isBlank()) emptyList() else state.users.filter {
            it.id != me && it.id !in invited && !state.isBlocked(it.id) &&
                (it.displayName.contains(query, true) || it.handle.contains(query.removePrefix("@"), true))
        }.take(5)
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { creating = false },
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                Modifier.fillMaxWidth().imePadding()
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(Res.string.private_create), Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium,
                )
                OutlinedTextField(title, { title = it.take(60) }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.private_title)) }, singleLine = true)
                OutlinedTextField(desc, { desc = it.take(200) }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.private_description)) })
                OutlinedTextField(rules, { rules = it.take(200) }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.private_rules)) })
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.private_invite)) }, singleLine = true)
                matches.forEach { u ->
                    Row(Modifier.fillMaxWidth().clickable { invited = invited + u.id; query = "" }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Avatar(u, 28.dp)
                        Text("${u.displayName}  @${u.handle}")
                    }
                }
                invited.forEach { id ->
                    val u = state.users.firstOrNull { it.id == id }
                    Row(Modifier.fillMaxWidth().clickable { invited = invited - id }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (u != null) Avatar(u, 28.dp)
                        Text((u?.displayName ?: id) + "  ✕")
                    }
                }
                Button(
                    { if (vm.createPrivate(title, desc, rules, invited)) creating = false },
                    Modifier.fillMaxWidth(), enabled = title.isNotBlank(),
                ) { Text(stringResource(Res.string.private_create_confirm)) }
                TextButton({ creating = false }, Modifier.fillMaxWidth()) { Text(stringResource(Res.string.cancel)) }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AddPeopleButton(state: DripState, c: Challenge, vm: ChallengesViewModel) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = true }) { Text(stringResource(Res.string.private_add_people)) }
    if (!open) return
    var query by remember { mutableStateOf("") }
    val me = state.currentUserId
    val matches = if (query.isBlank()) emptyList() else state.users.filter {
        it.id != me && it.id !in c.memberIds && !state.isBlocked(it.id) &&
            (it.displayName.contains(query, true) || it.handle.contains(query.removePrefix("@"), true))
    }.take(6)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = { open = false },
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(Res.string.private_add_people), Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium,
            )
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.private_invite)) }, singleLine = true)
            matches.forEach { u ->
                Row(
                    Modifier.fillMaxWidth().clickable { if (vm.addMembers(c.id, listOf(u.id))) query = "" }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Avatar(u, 28.dp)
                    Text("${u.displayName}  @${u.handle}  ＋")
                }
            }
            TextButton({ open = false }, Modifier.fillMaxWidth()) { Text(stringResource(Res.string.done)) }
        }
    }
}

@Composable
fun ChallengeDetailScreen(state: DripState, challengeId: String, vm: ChallengesViewModel = koinViewModel()) {
    val c = state.challenges.firstOrNull { it.id == challengeId }
    if (c == null) {
        val waited by produceState(false) { kotlinx.coroutines.delay(4000); value = true }
        if (waited) EmptyState(stringResource(Res.string.challenge_not_found))
        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val standings = state.challengeStandings(c.id).filter { !state.isBlocked(it.outfit.authorId) }
    val ranked = standings.map { it.outfit }
    val me = state.currentUserId
    val pair = if (me != null && !c.closed) state.nextChallengePair(me, c.id, vm.nowMs()) else null
    val entered = ranked.any { it.authorId == state.currentUserId }
    LazyColumn(contentPadding = com.mariomanhique.drip.ui.bottomBarListPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(c.description)
                Text(stringResource(Res.string.challenge_rules, c.rules), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (c.constraint != Constraint.OPEN) Pill("🎯 ${c.constraint.localizedLabel()}: ${c.constraint.localizedPledge()}")
                if (c.isPrivate) {
                    c.code?.let { code ->
                        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                        var copied by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                        androidx.compose.runtime.LaunchedEffect(copied) {
                            if (copied) { kotlinx.coroutines.delay(1500); copied = false }
                        }
                        Pill(
                            if (copied) stringResource(Res.string.private_code_copied) else stringResource(Res.string.private_code_label, code) + " 📋",
                            Modifier.clickable { clipboard.setText(androidx.compose.ui.text.AnnotatedString(code)); copied = true },
                        )
                    }
                    Text(stringResource(Res.string.private_explain), style = MaterialTheme.typography.bodySmall)
                    SectionTitle(stringResource(Res.string.private_members, c.memberIds.size.coerceAtLeast(c.memberCount)))
                    val isOwner = (c.ownerId != null && c.ownerId == me) || (c.ownerId == null && c.code != null)
                    var removing by remember { mutableStateOf<String?>(null) }
                    c.memberIds.forEach { id ->
                        val u = state.users.firstOrNull { it.id == id }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (u != null) Avatar(u, 28.dp)
                            Text((u?.displayName ?: stringResource(Res.string.private_member_unknown)) + if (id == c.ownerId) " 👑" else "", Modifier.weight(1f))
                            if (isOwner && !c.closed && id != me) TextButton({ removing = id }) {
                                Text(stringResource(Res.string.private_remove), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    removing?.let { rid ->
                        DripAlertDialog(
                            onDismissRequest = { removing = null },
                            title = { Text(stringResource(Res.string.private_remove)) },
                            text = { Text(stringResource(Res.string.private_remove_confirm, state.users.firstOrNull { it.id == rid }?.displayName ?: "")) },
                            confirmButton = { TextButton({ removing = null; vm.removeMember(c.id, rid) }) { Text(stringResource(Res.string.private_remove), color = MaterialTheme.colorScheme.error) } },
                            dismissButton = { TextButton({ removing = null }) { Text(stringResource(Res.string.cancel)) } },
                        )
                    }
                    var confirm by remember { mutableStateOf(false) }
                    if (isOwner && !c.closed) AddPeopleButton(state, c, vm)
                    TextButton({ confirm = true }) {
                        Text(stringResource(if (isOwner) Res.string.private_delete else Res.string.private_leave), color = MaterialTheme.colorScheme.error)
                    }
                    if (confirm) DripAlertDialog(
                        onDismissRequest = { confirm = false },
                        title = { Text(stringResource(if (isOwner) Res.string.private_delete else Res.string.private_leave)) },
                        text = { Text(stringResource(if (isOwner) Res.string.private_delete_confirm else Res.string.private_leave_confirm)) },
                        confirmButton = {
                            TextButton({ confirm = false; if (isOwner) vm.deletePrivate(c.id) else vm.leavePrivate(c.id) }) {
                                Text(stringResource(if (isOwner) Res.string.private_delete else Res.string.private_leave), color = MaterialTheme.colorScheme.error)
                            }
                        },
                        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(Res.string.cancel)) } },
                    )
                } else Text(
                    stringResource(Res.string.challenge_ranking_explain, Rules.QUORUM, Rules.PODIUM_POINTS.joinToString("/"), Rules.CHALLENGE_ENTRY_POINTS),
                    style = MaterialTheme.typography.bodySmall,
                )
                val left = c.endsAt?.let { it - vm.nowMs() }
                if (!c.closed && left != null && left > 0) {
                    val h = (left / 3_600_000).toInt(); val m = ((left / 60_000) % 60).toInt()
                    Pill(stringResource(Res.string.challenge_ends_in, if (h > 0) "${h}h ${m}m" else "${m}m"))
                }
                if (!c.closed) {
                    Button({ vm.open(Screen.Create(c.id)) }, enabled = !entered) {
                        Text(stringResource(if (entered) Res.string.challenge_in else Res.string.challenge_enter))
                    }
                }
                if (pair != null) {
                    SectionTitle(stringResource(Res.string.challenge_who_on_fire))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(stringResource(Res.string.battles_look_a) to pair.first, stringResource(Res.string.battles_look_b) to pair.second).forEach { (label, o) ->
                            val other = if (o == pair.first) pair.second else pair.first
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                var viewing by remember { mutableStateOf(false) }
                                if (viewing) PhotoViewer(o) { viewing = false }
                                OutfitArt(o, Modifier.height(160.dp).fillMaxWidth().clickable { viewing = true }, 56)
                                Button({ vm.voteChallenge(c.id, o.id, other.id) }, Modifier.fillMaxWidth()) { Text(label) }
                            }
                        }
                    }
                    Text(stringResource(Res.string.challenge_vote_hint), style = MaterialTheme.typography.bodySmall)
                }
                if (c.closed && me != null) state.challengeShare(c.id, me)?.let { ShareRow(it) { m -> vm.toast(m) } }
                SectionTitle(stringResource(if (c.closed) Res.string.challenge_final else Res.string.challenge_entries_title))
            }
        }
        if (ranked.isEmpty()) item { EmptyState(stringResource(Res.string.challenge_no_fits)) }
        items(standings.withIndex().toList(), key = { it.value.outfit.id }) { (i, st) ->
            val o = st.outfit
            Row(
                Modifier.fillMaxWidth().clickable { vm.open(Screen.OutfitDetail(o.id)) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (c.closed) Text(
                    when { !st.ranked -> "–"; i == 0 -> "🥇"; i == 1 -> "🥈"; i == 2 -> "🥉"; else -> "${i + 1}" },
                    Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium,
                )
                OutfitArt(o, Modifier.height(64.dp).fillMaxWidth(0.2f), 28)
                Column(Modifier.weight(1f)) {
                    Text("@${state.user(o.authorId)?.handle}", fontWeight = FontWeight.SemiBold)
                    Text(o.caption, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                }
                if (c.closed) Text(if (st.ranked) stringResource(Res.string.challenge_win_rate, (st.winRate * 100).toInt()) else stringResource(Res.string.challenge_not_enough_votes), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun RanksScreen(state: DripState, vm: ChallengesViewModel = koinViewModel()) {
    var mode by remember { mutableStateOf(0) }
    val me = state.currentUserId
    val users = state.users.filter { !state.isBlocked(it.id) }.filter {
        when (mode) {
            1 -> it.joinedOrder >= 4
            2 -> it.id == me || state.isFollowing(it.id)
            else -> true
        }
    }.sortedByDescending { state.points(it.id) }
    LazyColumn(contentPadding = com.mariomanhique.drip.ui.bottomBarListPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(stringResource(Res.string.ranks_global), stringResource(Res.string.ranks_newcomers), stringResource(Res.string.ranks_friends)).forEachIndexed { i, l ->
                        FilterChip(mode == i, { mode = i }, { Text(l) })
                    }
                }
                Text(
                    stringResource(Res.string.ranks_explain),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (users.isEmpty()) item { EmptyState(stringResource(Res.string.ranks_empty)) }
        items(users.withIndex().toList(), key = { it.value.id }) { (i, u) ->
            val stats = state.statsFor(u.id)
            Row(
                Modifier.fillMaxWidth().clickable { vm.openProfile(u.id) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("${i + 1}", Modifier.padding(end = 4.dp), fontWeight = FontWeight.Bold)
                Avatar(u)
                Column(Modifier.weight(1f)) {
                    Text(u.displayName + if (u.id == me) stringResource(Res.string.ranks_you) else "", fontWeight = FontWeight.SemiBold)
                    Text(stringResource(Res.string.ranks_score_line, stats.dripScore?.toString() ?: "–", stats.battleWins, stats.battleLosses), style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(Res.string.ranks_pts, stats.points), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}
