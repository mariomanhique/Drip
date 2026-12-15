package com.mariomanhique.drip.presentation.challenges

import com.mariomanhique.drip.domain.usecase.AddPrivateMembers
import com.mariomanhique.drip.domain.usecase.CreatePrivateChallenge
import com.mariomanhique.drip.domain.usecase.GetNowMs
import com.mariomanhique.drip.domain.usecase.DeletePrivateChallenge
import com.mariomanhique.drip.domain.usecase.JoinPrivateChallenge
import com.mariomanhique.drip.domain.usecase.LeavePrivateChallenge
import com.mariomanhique.drip.domain.usecase.VoteChallenge
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

/** Challenges list/detail and the ranks board. */
class ChallengesViewModel(
    private val voteChallenge: VoteChallenge,
    private val createPrivate: CreatePrivateChallenge,
    private val joinPrivate: JoinPrivateChallenge,
    private val leavePrivate: LeavePrivateChallenge,
    private val addMembers: AddPrivateMembers,
    private val deletePrivate: DeletePrivateChallenge,
    private val getNowMs: GetNowMs,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun nowMs() = getNowMs()

    fun createPrivate(title: String, description: String, rules: String, invitees: List<String> = emptyList()) =
        notify(createPrivate.invoke(title, description, rules, invitees))

    fun joinPrivate(code: String) = notify(joinPrivate.invoke(code))

    fun addMembers(id: String, invitees: List<String>) = notify(addMembers.invoke(id, invitees))

    fun leavePrivate(id: String) {
        if (notify(leavePrivate.invoke(id))) back()
    }

    fun deletePrivate(id: String) {
        if (notify(deletePrivate.invoke(id))) back()
    }

    fun voteChallenge(challengeId: String, winnerId: String, loserId: String) =
        notify(voteChallenge.invoke(challengeId, winnerId, loserId), "Vote locked in")
}
