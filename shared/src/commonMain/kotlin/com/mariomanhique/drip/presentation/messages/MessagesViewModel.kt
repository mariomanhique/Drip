package com.mariomanhique.drip.presentation.messages

import com.mariomanhique.drip.domain.usecase.CloseChat
import com.mariomanhique.drip.domain.usecase.MarkConversationRead
import com.mariomanhique.drip.domain.usecase.OpenChat
import com.mariomanhique.drip.domain.usecase.SendMessage
import com.mariomanhique.drip.domain.usecase.SendPhotoMessage
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

class MessagesViewModel(
    private val openChat: OpenChat,
    private val closeChat: CloseChat,
    private val sendMessage: SendMessage,
    private val sendPhoto: SendPhotoMessage,
    private val markRead: MarkConversationRead,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun open(userId: String) = openChat(userId)
    fun close() = closeChat()
    fun send(userId: String, text: String) = sendMessage(userId, text)
    fun sendPhoto(userId: String, uri: String) = sendPhoto.invoke(userId, uri)
    fun read(userId: String) = markRead(userId)
}
