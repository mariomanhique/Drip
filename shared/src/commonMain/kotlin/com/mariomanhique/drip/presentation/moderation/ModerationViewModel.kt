package com.mariomanhique.drip.presentation.moderation

import com.mariomanhique.drip.domain.usecase.CloseChallenge
import com.mariomanhique.drip.domain.usecase.ResolveReport
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

class ModerationViewModel(
    private val resolveReport: ResolveReport,
    private val closeChallenge: CloseChallenge,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun resolveReport(reportId: String, actioned: Boolean) = resolveReport.invoke(reportId, actioned)
    fun closeChallenge(id: String) = notify(closeChallenge.invoke(id), "Challenge wrapped, points paid out")
}
