package com.mariomanhique.drip.presentation.messages

import com.mariomanhique.drip.domain.usecase.CloseChat
import com.mariomanhique.drip.domain.usecase.MarkConversationRead
import com.mariomanhique.drip.domain.usecase.OpenChat
import com.mariomanhique.drip.domain.usecase.SendMessage
import com.mariomanhique.drip.domain.usecase.SendPhotoMessage
import com.mariomanhique.drip.domain.usecase.SendVoiceMessage
import com.mariomanhique.drip.domain.usecase.SendSticker
import com.mariomanhique.drip.domain.usecase.ReactToMessage
import com.mariomanhique.drip.domain.usecase.AddSticker
import com.mariomanhique.drip.domain.usecase.RemoveSticker
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class MessagesViewModel(
    private val openChat: OpenChat,
    private val closeChat: CloseChat,
    private val sendMessage: SendMessage,
    private val sendPhotoMessage: SendPhotoMessage,
    private val sendVoiceMessage: SendVoiceMessage,
    private val sendStickerUc: SendSticker,
    private val reactUc: ReactToMessage,
    private val addStickerUc: AddSticker,
    private val removeStickerUc: RemoveSticker,
    private val markRead: MarkConversationRead,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun open(userId: String) = openChat(userId)
    fun close() = closeChat()
    fun send(userId: String, text: String) = sendMessage(userId, text)
    var sendingPhoto by androidx.compose.runtime.mutableStateOf(false)
        private set
    fun sendPhoto(userId: String, uri: String, caption: String) {
        sendingPhoto = true
        sendPhotoMessage(userId, uri, caption) { sendingPhoto = false }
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
}
