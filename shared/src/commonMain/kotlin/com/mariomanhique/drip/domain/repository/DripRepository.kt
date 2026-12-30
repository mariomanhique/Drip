package com.mariomanhique.drip.domain.repository

import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.ReportTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * What the UI needs from a data source. Mutators return an error message, or null on success.
 * The in-memory implementation answers synchronously; the remote one is optimistic and
 * reports server rejections later through [messages].
 */
interface DripRepository {
    val state: StateFlow<DripState>
    val messages: Flow<String> get() = emptyFlow()

    fun nowMs(): Long
    fun tick()

    fun register(displayName: String, handle: String, password: String, ageConfirmed: Boolean): String?
    fun login(handle: String, password: String): String?
    fun linkAccount(uid: String, email: String, displayName: String): String?
    fun logout()
    fun completeProfile(displayName: String, handle: String, onDone: (String?) -> Unit)
    fun updateProfile(displayName: String, bio: String, interests: Set<Category>, photoUri: String? = null): String?

    fun toggleFollow(userId: String)
    fun toggleBlock(userId: String)

    fun publish(
        caption: String,
        category: Category,
        palette: List<Long>,
        emoji: String,
        challengeId: String?,
        constraintOk: Boolean = false,
        photoUri: String? = null,
        duelTargetId: String? = null,
    ): String?

    fun toggleProps(outfitId: String)
    fun toggleSave(outfitId: String)
    fun addComment(outfitId: String, text: String, replyTo: String? = null)
    fun editComment(outfitId: String, commentId: String, text: String)
    fun deleteComment(outfitId: String, commentId: String)
    fun toggleCommentLike(outfitId: String, commentId: String)
    fun deleteOutfit(outfitId: String)
    fun setArchived(outfitId: String, archived: Boolean)
    fun setCommentsDisabled(outfitId: String, disabled: Boolean)
    fun markNotificationsRead()
    fun openChat(userId: String)
    fun viewProfile(userId: String)
    fun watchPresence(userId: String)
    fun unwatchPresence()
    fun closeChat()
    fun sendMessage(userId: String, text: String, replyText: String? = null, replyFrom: String? = null)
    fun sendVoiceMessage(userId: String, audioUri: String, durationMs: Long, onDone: () -> Unit)
    fun reactToMessage(userId: String, messageId: String, emoji: String)
    fun editMessage(userId: String, messageId: String, text: String)
    fun deleteMessagesForMe(userId: String, ids: List<String>)
    fun deleteMessagesForEveryone(userId: String, ids: List<String>)
    fun forwardMessages(toUserIds: List<String>, ids: List<String>)
    fun clearChat(userId: String)
    fun createGroup(name: String, memberIds: List<String>, onDone: (String) -> Unit)
    fun updateGroup(gid: String, name: String? = null, add: List<String> = emptyList(), remove: List<String> = emptyList(), leave: Boolean = false, promote: List<String> = emptyList())
    fun setTyping(userId: String, typing: Boolean)
    fun translate(text: String, target: String, onDone: (String?, String?) -> Unit)
    fun deleteAccount(onDone: (Boolean) -> Unit)
    fun sendSticker(userId: String, stickerUri: String)
    /** Makes a favourite from a local photo (uploaded) or from an https URL (a received sticker). */
    fun addSticker(source: String, onDone: () -> Unit)
    fun removeSticker(stickerId: String)
    /** Uploads a cut-out garment photo into the closet under [slot]. */
    fun addGarment(source: String, slot: String, onDone: () -> Unit)
    fun removeGarment(garmentId: String)
    /** Adds a (background-removed) full-body photo of the user to their avatars. [face] is the on-device face box, used to keep the face unchanged in try-on. */
    fun addAvatar(source: String, face: com.mariomanhique.drip.domain.HeadBox? = null, onDone: () -> Unit)
    /** Makes [avatar] the one used for AI try-on. */
    fun selectAvatar(avatar: com.mariomanhique.drip.domain.Avatar)
    fun removeAvatar(avatarId: String, wasActive: Boolean)
    /** Generates an image of the user wearing [garmentIds]; returns (url, error). */
    fun tryOn(garmentIds: List<String>, engine: String = "google", onDone: (String?, String?) -> Unit)
    /** Persists a generated try-on result into the user's saved fits. */
    fun saveFit(url: String)
    /** Uploads a closet board image (local [uri]) into the user's saved fits. */
    fun saveBoard(uri: String, layout: String)
    fun sendVideoMessage(userId: String, videoUri: String, thumbUri: String, durationMs: Long, caption: String, onDone: () -> Unit)
    fun sendPhotoMessage(userId: String, photoUri: String, caption: String, onDone: () -> Unit)
    fun retryPhotoMessage(messageId: String)
    fun markConversationRead(userId: String)
    fun setActivityHidden(hidden: Boolean)
    fun setPaused(paused: Boolean)
    fun setMuteBattleVotes(mute: Boolean)
    fun refresh()
    fun postStory(mediaUri: String, isVideo: Boolean, durationMs: Long, thumbUri: String?, caption: String, audience: com.mariomanhique.drip.domain.StoryAudience = com.mariomanhique.drip.domain.StoryAudience())
    fun markStoryViewed(storyId: String)
    fun deleteStory(storyId: String)
    fun editCaption(outfitId: String, caption: String)
    fun editPhoto(outfitId: String, photoUri: String)

    fun startBattle(myOutfitId: String, sameCategory: Boolean = false): String?
    fun sendDuel(myOutfitId: String, theirOutfitId: String): String?
    fun respondDuel(requestId: String, accept: Boolean): String?
    fun vote(battleId: String, outfitId: String): String?
    fun voteChallenge(challengeId: String, winnerId: String, loserId: String): String?
    fun resolveBattleReview(battleId: String, valid: Boolean)

    fun closeChallenge(challengeId: String): String?
    fun createPrivateChallenge(title: String, description: String, rules: String, invitees: List<String> = emptyList(), onDone: (String) -> Unit = {}): String?
    fun joinPrivateChallenge(code: String, onDone: (String) -> Unit = {}): String?
    fun removePrivateMember(challengeId: String, userId: String): String?
    fun addPrivateMembers(challengeId: String, invitees: List<String>): String?
    fun leavePrivateChallenge(challengeId: String): String?
    fun deletePrivateChallenge(challengeId: String): String?

    fun report(targetType: ReportTarget, targetId: String, reason: String): String?
    fun resolveReport(reportId: String, actioned: Boolean)
}