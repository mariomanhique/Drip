package com.mariomanhique.drip.presentation.challenges

import com.mariomanhique.drip.domain.usecase.GetNowMs
import com.mariomanhique.drip.domain.usecase.VoteChallenge
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

/** Challenges list/detail and the ranks board. */
class ChallengesViewModel(
    private val voteChallenge: VoteChallenge,
    private val getNowMs: GetNowMs,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun nowMs() = getNowMs()

    fun voteChallenge(challengeId: String, winnerId: String, loserId: String) =
        notify(voteChallenge.invoke(challengeId, winnerId, loserId), "Vote locked in")
}
