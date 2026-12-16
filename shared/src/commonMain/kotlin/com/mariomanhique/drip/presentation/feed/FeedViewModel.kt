package com.mariomanhique.drip.presentation.feed

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.ReportTarget
import com.mariomanhique.drip.domain.usecase.AddComment
import com.mariomanhique.drip.domain.usecase.DeleteComment
import com.mariomanhique.drip.domain.usecase.EditComment
import com.mariomanhique.drip.domain.usecase.ToggleCommentLike
import com.mariomanhique.drip.domain.usecase.SendDuel
import com.mariomanhique.drip.domain.usecase.DeleteOutfit
import com.mariomanhique.drip.domain.usecase.MarkNotificationsRead
import com.mariomanhique.drip.domain.usecase.EditCaption
import com.mariomanhique.drip.domain.usecase.ReportContent
import com.mariomanhique.drip.domain.usecase.SetCommentsDisabled
import com.mariomanhique.drip.domain.usecase.SetOutfitArchived
import com.mariomanhique.drip.domain.usecase.StartBattle
import com.mariomanhique.drip.domain.usecase.ToggleBlock
import com.mariomanhique.drip.domain.usecase.ToggleProps
import com.mariomanhique.drip.domain.usecase.ToggleSave
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

/** Feed, outfit cards, comments sheet and outfit detail. */
class FeedViewModel(
    private val toggleProps: ToggleProps,
    private val toggleSave: ToggleSave,
    private val addComment: AddComment,
    private val editComment: EditComment,
    private val deleteComment: DeleteComment,
    private val toggleCommentLike: ToggleCommentLike,
    private val startBattle: StartBattle,
    private val sendDuel: SendDuel,
    private val deleteOutfit: DeleteOutfit,
    private val setArchived: SetOutfitArchived,
    private val setCommentsDisabled: SetCommentsDisabled,
    private val editCaption: EditCaption,
    private val editPhoto: com.mariomanhique.drip.domain.usecase.EditPhoto,
    private val toggleBlock: ToggleBlock,
    private val reportContent: ReportContent,
    private val markNotificationsRead: MarkNotificationsRead,
    private val voteBattle: com.mariomanhique.drip.domain.usecase.VoteBattle,
    private val getNowMs: com.mariomanhique.drip.domain.usecase.GetNowMs,
    private val chatActions: com.mariomanhique.drip.domain.usecase.ChatActions,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    val feedCategory: MutableState<Category?> = mutableStateOf(null)
    val feedFollowingOnly: MutableState<Boolean> = mutableStateOf(false)

    fun markNotificationsRead() = markNotificationsRead.invoke()
    fun toggleProps(outfitId: String) = toggleProps.invoke(outfitId)
    fun toggleSave(outfitId: String) = toggleSave.invoke(outfitId)
    fun addComment(outfitId: String, text: String, replyTo: String? = null) = addComment.invoke(outfitId, text, replyTo)
    fun editComment(outfitId: String, commentId: String, text: String) = editComment.invoke(outfitId, commentId, text)
    fun deleteComment(outfitId: String, commentId: String) = deleteComment.invoke(outfitId, commentId)
    fun toggleCommentLike(outfitId: String, commentId: String) = toggleCommentLike.invoke(outfitId, commentId)

    fun delete(outfitId: String) = deleteOutfit.invoke(outfitId)
    fun setArchived(outfitId: String, archived: Boolean) = setArchived.invoke(outfitId, archived)
    fun setCommentsDisabled(outfitId: String, disabled: Boolean) = setCommentsDisabled.invoke(outfitId, disabled)
    fun editCaption(outfitId: String, caption: String) = editCaption.invoke(outfitId, caption)
    fun editPhoto(outfitId: String, photoUri: String) = editPhoto.invoke(outfitId, photoUri)

    fun nowMs() = getNowMs()
    fun translate(text: String, target: String, onDone: (String?, String?) -> Unit) = chatActions.translate(text, target, onDone)
    fun vote(battleId: String, outfitId: String) = notify(voteBattle(battleId, outfitId), "Vote locked in")

    fun startBattle(mine: String, sameCategory: Boolean = false) =
        notify(startBattle.invoke(mine, sameCategory), "Looking for an opponent — we'll match you with someone fair")

    fun duel(mine: String, theirs: String) = notify(sendDuel(mine, theirs), "Duel request sent")

    fun report(type: ReportTarget, id: String, reason: String) =
        notify(reportContent(type, id, reason), "Thanks — our moderators will review this")

    fun block(userId: String) {
        toggleBlock(userId)
        notify(null, "Block updated")
    }
}
