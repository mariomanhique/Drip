package com.mariomanhique.drip.presentation.feed

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.mariomanhique.drip.domain.usecase.DeleteStory
import com.mariomanhique.drip.domain.usecase.MarkStoryViewed
import com.mariomanhique.drip.domain.usecase.PostStory
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

/** Stories row and full-screen viewer. [viewingAuthor] non-null means the viewer is open. */
class StoriesViewModel(
    private val postStory: PostStory,
    private val markViewed: MarkStoryViewed,
    private val deleteStory: DeleteStory,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    val viewingAuthor: MutableState<String?> = mutableStateOf(null)

    fun view(authorId: String) { viewingAuthor.value = authorId }
    fun close() { viewingAuthor.value = null }
    fun post(photoUri: String) {
        postStory(photoUri)
        toast("Posting your story…")
    }
    fun viewed(storyId: String) = markViewed(storyId)
    fun delete(storyId: String) = deleteStory(storyId)
}
