package com.mariomanhique.drip.presentation.messages

import com.mariomanhique.drip.domain.usecase.ChatActions
import com.mariomanhique.drip.domain.usecase.CloseChat
import com.mariomanhique.drip.domain.usecase.MarkConversationRead
import com.mariomanhique.drip.domain.usecase.OpenChat
import com.mariomanhique.drip.domain.usecase.SendMessage
import com.mariomanhique.drip.domain.usecase.SendPhotoMessage
import com.mariomanhique.drip.domain.usecase.SendVideoMessage
import com.mariomanhique.drip.domain.usecase.SendVoiceMessage
import com.mariomanhique.drip.domain.usecase.SendSticker
import com.mariomanhique.drip.domain.usecase.ReactToMessage
import com.mariomanhique.drip.domain.usecase.AddSticker
import com.mariomanhique.drip.domain.usecase.RemoveSticker
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Screen
import com.mariomanhique.drip.presentation.navigation.Navigator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class MessagesViewModel(
    private val openChat: OpenChat,
    private val closeChat: CloseChat,
    private val sendMessage: SendMessage,
    private val sendPhotoMessage: SendPhotoMessage,
    private val retryPhotoMessage: com.mariomanhique.drip.domain.usecase.RetryPhotoMessage,
    private val sendVideoMessage: SendVideoMessage,
    private val sendVoiceMessage: SendVoiceMessage,
    private val sendStickerUc: SendSticker,
    private val reactUc: ReactToMessage,
    private val addStickerUc: AddSticker,
    private val removeStickerUc: RemoveSticker,
    private val markRead: MarkConversationRead,
    private val chatActions: ChatActions,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun open(userId: String) = openChat(userId)
    fun close() = closeChat()
    fun send(userId: String, text: String, replyText: String? = null, replyFrom: String? = null) = sendMessage(userId, text, replyText, replyFrom)
    var sendingPhoto by androidx.compose.runtime.mutableStateOf(false)
        private set
    fun sendPhoto(userId: String, uri: String, caption: String) = sendPhotoMessage(userId, uri, caption) {}
    fun retryPhoto(messageId: String) = retryPhotoMessage(messageId)
    fun sendVideo(userId: String, media: com.mariomanhique.drip.ui.PickedMedia, caption: String) {
        val thumb = media.thumbUri ?: return
        sendingPhoto = true
        sendVideoMessage(userId, media.uri, thumb, media.durationMs, caption) { sendingPhoto = false }
    }
    fun sendVoice(userId: String, uri: String, durationMs: Long) {
        sendingPhoto = true
        sendVoiceMessage(userId, uri, durationMs) { sendingPhoto = false }
    }
    fun react(userId: String, messageId: String, emoji: String) = reactUc(userId, messageId, emoji)
    fun sendSticker(userId: String, uri: String) = sendStickerUc(userId, uri)
    fun addSticker(source: String) {
        sendingPhoto = true
        addStickerUc(source) { sendingPhoto = false }
    }
    fun removeSticker(id: String) = removeStickerUc(id)
    fun read(userId: String) = markRead(userId)
    fun deleteForMe(userId: String, ids: List<String>) = chatActions.deleteForMe(userId, ids)
    fun edit(userId: String, messageId: String, text: String) = chatActions.edit(userId, messageId, text)
    fun deleteForEveryone(userId: String, ids: List<String>) = chatActions.deleteForEveryone(userId, ids)
    fun forward(toUserIds: List<String>, ids: List<String>) = chatActions.forward(toUserIds, ids)
    fun setTyping(userId: String, typing: Boolean) = chatActions.typing(userId, typing)
    fun clearChat(userId: String) = chatActions.clear(userId)
    fun createGroup(name: String, memberIds: List<String>) = chatActions.createGroup(name, memberIds) { gid -> back(); open(Screen.Chat(gid)) }
    fun updateGroup(gid: String, name: String? = null, add: List<String> = emptyList(), remove: List<String> = emptyList(), leave: Boolean = false, promote: List<String> = emptyList()) {
        chatActions.updateGroup(gid, name, add, remove, leave, promote)
        if (leave) { back(); back() }
    }
    fun translate(text: String, target: String, onDone: (String?, String?) -> Unit) = chatActions.translate(text, target, onDone)
}
