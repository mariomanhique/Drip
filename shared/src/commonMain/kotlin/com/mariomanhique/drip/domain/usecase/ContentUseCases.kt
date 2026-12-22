package com.mariomanhique.drip.domain.usecase

import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.ReportTarget
import com.mariomanhique.drip.domain.repository.DripRepository

class ToggleFollow(private val repo: DripRepository) {
    operator fun invoke(userId: String) = repo.toggleFollow(userId)
}

class ToggleBlock(private val repo: DripRepository) {
    operator fun invoke(userId: String) = repo.toggleBlock(userId)
}

class ToggleProps(private val repo: DripRepository) {
    operator fun invoke(outfitId: String) = repo.toggleProps(outfitId)
}

class ToggleSave(private val repo: DripRepository) {
    operator fun invoke(outfitId: String) = repo.toggleSave(outfitId)
}

class AddComment(private val repo: DripRepository) {
    operator fun invoke(outfitId: String, text: String, replyTo: String? = null) = repo.addComment(outfitId, text, replyTo)
}

class EditComment(private val repo: DripRepository) {
    operator fun invoke(outfitId: String, commentId: String, text: String) = repo.editComment(outfitId, commentId, text)
}

class DeleteComment(private val repo: DripRepository) {
    operator fun invoke(outfitId: String, commentId: String) = repo.deleteComment(outfitId, commentId)
}

class ToggleCommentLike(private val repo: DripRepository) {
    operator fun invoke(outfitId: String, commentId: String) = repo.toggleCommentLike(outfitId, commentId)
}

class DeleteOutfit(private val repo: DripRepository) {
    operator fun invoke(outfitId: String) = repo.deleteOutfit(outfitId)
}

class SetOutfitArchived(private val repo: DripRepository) {
    operator fun invoke(outfitId: String, archived: Boolean) = repo.setArchived(outfitId, archived)
}

class SetCommentsDisabled(private val repo: DripRepository) {
    operator fun invoke(outfitId: String, disabled: Boolean) = repo.setCommentsDisabled(outfitId, disabled)
}

class PostStory(private val repo: DripRepository) {
    operator fun invoke(mediaUri: String, isVideo: Boolean, durationMs: Long, thumbUri: String?, caption: String, audience: com.mariomanhique.drip.domain.StoryAudience = com.mariomanhique.drip.domain.StoryAudience()) = repo.postStory(mediaUri, isVideo, durationMs, thumbUri, caption, audience)
}

class MarkStoryViewed(private val repo: DripRepository) {
    operator fun invoke(storyId: String) = repo.markStoryViewed(storyId)
}

class DeleteStory(private val repo: DripRepository) {
    operator fun invoke(storyId: String) = repo.deleteStory(storyId)
}

class OpenChat(private val repo: DripRepository) { operator fun invoke(userId: String) = repo.openChat(userId) }
class CloseChat(private val repo: DripRepository) { operator fun invoke() = repo.closeChat() }
class SendVideoMessage(private val repo: DripRepository) { operator fun invoke(userId: String, videoUri: String, thumbUri: String, durationMs: Long, caption: String, onDone: () -> Unit) = repo.sendVideoMessage(userId, videoUri, thumbUri, durationMs, caption, onDone) }
class RetryPhotoMessage(private val repo: DripRepository) { operator fun invoke(messageId: String) = repo.retryPhotoMessage(messageId) }

class SendPhotoMessage(private val repo: DripRepository) { operator fun invoke(userId: String, photoUri: String, caption: String, onDone: () -> Unit) = repo.sendPhotoMessage(userId, photoUri, caption, onDone) }
class SendVoiceMessage(private val repo: DripRepository) { operator fun invoke(userId: String, audioUri: String, durationMs: Long, onDone: () -> Unit) = repo.sendVoiceMessage(userId, audioUri, durationMs, onDone) }
class ChatActions(private val repo: DripRepository) {
    fun edit(userId: String, messageId: String, text: String) = repo.editMessage(userId, messageId, text)
    fun deleteForMe(userId: String, ids: List<String>) = repo.deleteMessagesForMe(userId, ids)
    fun deleteForEveryone(userId: String, ids: List<String>) = repo.deleteMessagesForEveryone(userId, ids)
    fun forward(toUserIds: List<String>, ids: List<String>) = repo.forwardMessages(toUserIds, ids)
    fun clear(userId: String) = repo.clearChat(userId)
    fun createGroup(name: String, memberIds: List<String>, onDone: (String) -> Unit) = repo.createGroup(name, memberIds, onDone)
    fun updateGroup(gid: String, name: String? = null, add: List<String> = emptyList(), remove: List<String> = emptyList(), leave: Boolean = false, promote: List<String> = emptyList()) = repo.updateGroup(gid, name, add, remove, leave, promote)
    fun typing(userId: String, typing: Boolean) = repo.setTyping(userId, typing)
    fun translate(text: String, target: String, onDone: (String?, String?) -> Unit) = repo.translate(text, target, onDone)
}
class ReactToMessage(private val repo: DripRepository) { operator fun invoke(userId: String, messageId: String, emoji: String) = repo.reactToMessage(userId, messageId, emoji) }
class SendSticker(private val repo: DripRepository) { operator fun invoke(userId: String, stickerUri: String) = repo.sendSticker(userId, stickerUri) }
class AddSticker(private val repo: DripRepository) { operator fun invoke(source: String, onDone: () -> Unit) = repo.addSticker(source, onDone) }
class AddGarment(private val repo: DripRepository) { operator fun invoke(source: String, slot: String, onDone: () -> Unit) = repo.addGarment(source, slot, onDone) }
class RemoveGarment(private val repo: DripRepository) { operator fun invoke(id: String) = repo.removeGarment(id) }
class RemoveSticker(private val repo: DripRepository) { operator fun invoke(id: String) = repo.removeSticker(id) }
class SendMessage(private val repo: DripRepository) { operator fun invoke(userId: String, text: String, replyText: String? = null, replyFrom: String? = null) = repo.sendMessage(userId, text, replyText, replyFrom) }
class SetActivityHidden(private val repo: DripRepository) { operator fun invoke(hidden: Boolean) = repo.setActivityHidden(hidden) }
class MarkConversationRead(private val repo: DripRepository) { operator fun invoke(userId: String) = repo.markConversationRead(userId) }

class MarkNotificationsRead(private val repo: DripRepository) {
    operator fun invoke() = repo.markNotificationsRead()
}

class EditCaption(private val repo: DripRepository) {
    operator fun invoke(outfitId: String, caption: String) = repo.editCaption(outfitId, caption)
}

class EditPhoto(private val repo: DripRepository) {
    operator fun invoke(outfitId: String, photoUri: String) = repo.editPhoto(outfitId, photoUri)
}

class PublishOutfit(private val repo: DripRepository) {
    operator fun invoke(
        caption: String,
        category: Category,
        palette: List<Long>,
        emoji: String,
        challengeId: String?,
        constraintOk: Boolean,
        photoUri: String?,
        duelTargetId: String? = null,
    ): String? = repo.publish(caption, category, palette, emoji, challengeId, constraintOk, photoUri, duelTargetId)
}

class StartBattle(private val repo: DripRepository) {
    operator fun invoke(myOutfitId: String, sameCategory: Boolean = false): String? = repo.startBattle(myOutfitId, sameCategory)
}

class SendDuel(private val repo: DripRepository) {
    operator fun invoke(mine: String, theirs: String): String? = repo.sendDuel(mine, theirs)
}

class RespondDuel(private val repo: DripRepository) {
    operator fun invoke(requestId: String, accept: Boolean): String? = repo.respondDuel(requestId, accept)
}

class VoteBattle(private val repo: DripRepository) {
    operator fun invoke(battleId: String, outfitId: String): String? = repo.vote(battleId, outfitId)
}

class CreatePrivateChallenge(private val repo: DripRepository) {
    operator fun invoke(title: String, description: String, rules: String, invitees: List<String> = emptyList(), onDone: (String) -> Unit = {}): String? = repo.createPrivateChallenge(title, description, rules, invitees, onDone)
}

class RemovePrivateMember(private val repo: DripRepository) {
    operator fun invoke(id: String, userId: String): String? = repo.removePrivateMember(id, userId)
}

class AddPrivateMembers(private val repo: DripRepository) {
    operator fun invoke(id: String, invitees: List<String>): String? = repo.addPrivateMembers(id, invitees)
}

class LeavePrivateChallenge(private val repo: DripRepository) {
    operator fun invoke(id: String): String? = repo.leavePrivateChallenge(id)
}

class DeletePrivateChallenge(private val repo: DripRepository) {
    operator fun invoke(id: String): String? = repo.deletePrivateChallenge(id)
}

class JoinPrivateChallenge(private val repo: DripRepository) {
    operator fun invoke(code: String, onDone: (String) -> Unit = {}): String? = repo.joinPrivateChallenge(code, onDone)
}

class VoteChallenge(private val repo: DripRepository) {
    operator fun invoke(challengeId: String, winnerId: String, loserId: String): String? =
        repo.voteChallenge(challengeId, winnerId, loserId)
}

class ReportContent(private val repo: DripRepository) {
    operator fun invoke(type: ReportTarget, targetId: String, reason: String): String? =
        repo.report(type, targetId, reason)
}

class ResolveReport(private val repo: DripRepository) {
    operator fun invoke(reportId: String, actioned: Boolean) = repo.resolveReport(reportId, actioned)
}
