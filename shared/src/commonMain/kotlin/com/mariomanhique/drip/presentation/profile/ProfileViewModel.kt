package com.mariomanhique.drip.presentation.profile

import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.ReportTarget
import com.mariomanhique.drip.domain.usecase.ReportContent
import com.mariomanhique.drip.domain.usecase.ToggleBlock
import com.mariomanhique.drip.domain.usecase.ToggleFollow
import com.mariomanhique.drip.domain.usecase.UpdateProfile
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

/** Profile, edit profile and saved posts. */
class ProfileViewModel(
    private val toggleFollow: ToggleFollow,
    private val toggleBlock: ToggleBlock,
    private val reportContent: ReportContent,
    private val updateProfile: UpdateProfile,
    private val repo: com.mariomanhique.drip.domain.repository.DripRepository,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun watchPresence(userId: String?) = if (userId != null) repo.watchPresence(userId) else repo.unwatchPresence()

    fun toggleFollow(userId: String) = toggleFollow.invoke(userId)

    fun block(userId: String) {
        toggleBlock(userId)
        notify(null, "Block updated")
    }

    fun report(type: ReportTarget, id: String, reason: String) =
        notify(reportContent(type, id, reason), "Thanks — our moderators will review this")

    fun saveProfile(name: String, bio: String, interests: Set<Category>, photoUri: String? = null) {
        if (notify(updateProfile(name, bio, interests, photoUri), "Profile saved")) back()
    }
}
