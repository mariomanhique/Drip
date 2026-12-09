package com.mariomanhique.drip.presentation.battles

import com.mariomanhique.drip.domain.usecase.GetNowMs
import com.mariomanhique.drip.domain.usecase.RespondDuel
import com.mariomanhique.drip.domain.usecase.VoteBattle
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

class BattlesViewModel(
    private val voteBattle: VoteBattle,
    private val respondDuel: RespondDuel,
    private val getNowMs: GetNowMs,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun respond(id: String, accept: Boolean) = notify(respondDuel(id, accept), if (accept) "Duel on! Voting started" else "Duel declined")
    fun nowMs() = getNowMs()
    fun vote(battleId: String, outfitId: String) = notify(voteBattle(battleId, outfitId), "Vote locked in")
}
