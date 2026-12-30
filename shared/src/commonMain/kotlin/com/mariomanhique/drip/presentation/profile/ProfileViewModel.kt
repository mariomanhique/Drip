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
    private val addGarmentUc: com.mariomanhique.drip.domain.usecase.AddGarment,
    private val removeGarmentUc: com.mariomanhique.drip.domain.usecase.RemoveGarment,
    private val repo: com.mariomanhique.drip.domain.repository.DripRepository,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun viewProfile(userId: String) = repo.viewProfile(userId)
    fun watchPresence(userId: String?) = if (userId != null) repo.watchPresence(userId) else repo.unwatchPresence()

    fun addGarment(source: String, slot: String, onDone: () -> Unit) = addGarmentUc(source, slot, onDone)

    fun removeGarment(id: String) = removeGarmentUc(id)

    fun addAvatar(source: String, face: com.mariomanhique.drip.domain.HeadBox?, onDone: () -> Unit) = repo.addAvatar(source, face, onDone)
    fun selectAvatar(avatar: com.mariomanhique.drip.domain.Avatar) = repo.selectAvatar(avatar)
    fun removeAvatar(id: String, wasActive: Boolean) = repo.removeAvatar(id, wasActive)

    fun saveFit(url: String) = repo.saveFit(url)
    fun saveBoard(uri: String, layout: String) = repo.saveBoard(uri, layout)
    fun removeFit(id: String) = removeGarmentUc(id)
    fun tryOn(ids: List<String>, engine: String = "google", onDone: (String?, String?) -> Unit) = repo.tryOn(ids, engine, onDone)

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