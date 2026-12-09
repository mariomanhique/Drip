package com.mariomanhique.drip.presentation.create

import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.usecase.PublishOutfit
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

class CreateOutfitViewModel(
    private val publishOutfit: PublishOutfit,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun publish(
        caption: String,
        category: Category,
        palette: List<Long>,
        emoji: String,
        challengeId: String?,
        constraintOk: Boolean = false,
        photoUri: String? = null,
        duelTargetId: String? = null,
    ) {
        val ok = if (duelTargetId != null) "Duel request sent" else "Fit dropped 🔥"
        if (notify(publishOutfit(caption, category, palette, emoji, challengeId, constraintOk, photoUri, duelTargetId), ok)) back()
    }
}
