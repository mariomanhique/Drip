package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomanhique.drip.domain.Sticker

const val EMOJI_STICKER_PREFIX = "emoji:"

private val emojiPack = listOf(
    "🔥", "😎", "💯", "🥶", "👑", "💎", "🧢", "👟", "🕶️", "🧥", "👖", "👕",
    "😍", "🤩", "😂", "🥹", "😭", "🙌", "👏", "💪", "🤝", "✨", "💫", "⭐",
    "❤️", "🖤", "💜", "🤍", "👀", "🫶", "😮‍💨", "🤌", "🤯", "😏", "🥳", "🎉",
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickerPanel(
    favourites: List<Sticker>,
    onSend: (String) -> Unit,
    onCreate: () -> Unit,
    onRemove: (Sticker) -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxWidth().height(260.dp).background(MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf("⭐ Favourites", "😀 Emoji").forEachIndexed { i, label ->
                Text(
                    label, Modifier.clickable { tab = i }.padding(vertical = 4.dp),
                    fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                    color = if (tab == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (tab == 0) {
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Box(
                        Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable { onCreate() },
                        contentAlignment = Alignment.Center,
                    ) { Text("＋", fontSize = 28.sp) }
                }
                items(favourites, key = { it.id }) { s ->
                    coil3.compose.AsyncImage(
                        s.url, null,
                        Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = { onSend(s.url) }, onLongClick = { onRemove(s) }),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            if (favourites.isEmpty()) Text(
                "Tap ＋ to make a sticker from a photo, or tap a sticker in a chat to save it. Long-press to remove.",
                Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyVerticalGrid(GridCells.Fixed(6), Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
                items(emojiPack) { e ->
                    Text(e, Modifier.clickable { onSend(EMOJI_STICKER_PREFIX + e) }.padding(6.dp), fontSize = 30.sp)
                }
            }
        }
    }
}
