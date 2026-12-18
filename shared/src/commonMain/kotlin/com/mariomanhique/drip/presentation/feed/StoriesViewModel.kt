package com.mariomanhique.drip.presentation.feed

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.mariomanhique.drip.domain.usecase.DeleteStory
import com.mariomanhique.drip.ui.MAX_VIDEO_BYTES
import com.mariomanhique.drip.ui.MAX_VIDEO_MS
import com.mariomanhique.drip.ui.PickedMedia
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
    fun post(media: PickedMedia, caption: String = "", audience: com.mariomanhique.drip.domain.StoryAudience = com.mariomanhique.drip.domain.StoryAudience()) {
        when {
            media.isVideo && media.durationMs > MAX_VIDEO_MS -> return toast("Videos can be up to 30 seconds")
            media.isVideo && media.sizeBytes > MAX_VIDEO_BYTES -> return toast("Video is too large (max 50 MB)")
        }
        postStory(media.uri, media.isVideo, media.durationMs, media.thumbUri, caption, audience)
        toast("Posting your story…")
    }
    fun viewed(storyId: String) = markViewed(storyId)
    fun delete(storyId: String) = deleteStory(storyId)
}
