package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomanhique.drip.domain.Sticker

const val EMOJI_STICKER_PREFIX = "emoji:"

/** An emoji sticker and the words (English and Portuguese) it can be found by. */
private class Emo(val e: String, val words: String)

private class Pack(val icon: String, val name: String, val items: List<Emo>)

private val packs = listOf(
    Pack("🔥", "Hype", listOf(
        Emo("🔥", "fire hot lit fogo"), Emo("💯", "hundred perfect 100 cem"), Emo("👑", "crown king queen rei"), Emo("💎", "diamond gem diamante"),
        Emo("⚡", "lightning fast energy raio"), Emo("🚀", "rocket launch foguete"), Emo("🏆", "trophy win winner trofeu"), Emo("🥇", "gold first medal ouro"),
        Emo("💥", "boom explosion"), Emo("🎉", "party celebrate festa"), Emo("🥳", "party celebrate festa"), Emo("🎯", "target goal bullseye"),
        Emo("🐐", "goat greatest cabra"), Emo("📈", "up growth chart"), Emo("🤑", "money rich dinheiro"), Emo("✨", "sparkle shine brilho"),
    )),
    Pack("👕", "Fashion", listOf(
        Emo("👕", "tshirt shirt tee camisa"), Emo("👖", "jeans pants calcas"), Emo("🧥", "coat jacket casaco"), Emo("🧢", "cap hat bone"),
        Emo("👟", "sneakers shoes trainers tenis"), Emo("👠", "heels shoes sapato"), Emo("👗", "dress vestido"), Emo("🕶️", "sunglasses shades oculos"),
        Emo("👜", "bag handbag mala"), Emo("🎒", "backpack mochila"), Emo("⌚", "watch relogio"), Emo("💍", "ring anel"),
        Emo("🧣", "scarf cachecol"), Emo("🧤", "gloves luvas"), Emo("🩳", "shorts calcoes"), Emo("🥾", "boots botas"),
        Emo("💄", "lipstick makeup batom"), Emo("💅", "nails unhas"), Emo("🪞", "mirror espelho"), Emo("🛍️", "shopping compras"),
    )),
    Pack("😍", "Love", listOf(
        Emo("😍", "love heart eyes amor"), Emo("🥰", "love adore amor"), Emo("😘", "kiss beijo"), Emo("❤️", "heart red love coracao"),
        Emo("🖤", "black heart preto"), Emo("💜", "purple heart roxo"), Emo("🤍", "white heart branco"), Emo("💙", "blue heart azul"),
        Emo("💖", "sparkle heart"), Emo("💘", "cupid arrow"), Emo("🫶", "heart hands"), Emo("🥹", "touched grateful"),
        Emo("🤩", "starstruck wow"), Emo("😳", "blush shy"), Emo("💋", "kiss lips"), Emo("💕", "hearts love"),
    )),
    Pack("😂", "Mood", listOf(
        Emo("😂", "laugh lol funny rir"), Emo("🤣", "rofl laugh"), Emo("😎", "cool sunglasses fixe"), Emo("😏", "smirk"),
        Emo("🥶", "cold freezing frio"), Emo("🥵", "hot sweaty calor"), Emo("🤯", "mind blown"), Emo("😮‍💨", "sigh relief"),
        Emo("😭", "cry sad chorar"), Emo("🥺", "pleading please"), Emo("😤", "angry mad"), Emo("🙄", "eyeroll"),
        Emo("🤔", "thinking hmm"), Emo("😴", "sleep tired sono"), Emo("🤡", "clown palhaco"), Emo("💀", "skull dead morto"),
        Emo("😈", "devil evil"), Emo("🤝", "deal handshake"), Emo("👀", "eyes look olhar"), Emo("🫡", "salute"),
    )),
    Pack("👏", "Hands", listOf(
        Emo("👏", "clap applause palmas"), Emo("🙌", "praise celebrate"), Emo("💪", "strong muscle forte"), Emo("👍", "thumbs up like gosto"),
        Emo("👎", "thumbs down dislike"), Emo("🤌", "chef kiss italian"), Emo("✌️", "peace victory paz"), Emo("🤞", "fingers crossed sorte"),
        Emo("🙏", "pray please thanks obrigado"), Emo("👋", "wave hello ola"), Emo("🤙", "call me shaka"), Emo("🫰", "snap money"),
    )),
)

private val allEmoji = packs.flatMap { it.items }.distinctBy { it.e }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickerPanel(
    favourites: List<Sticker>,
    recents: List<String>,
    onSend: (String) -> Unit,
    onCreate: () -> Unit,
    onRemove: (Sticker) -> Unit,
) {
    // 0 = recents, 1 = mine, 2.. = packs
    var tab by remember { mutableStateOf(if (recents.isEmpty()) 1 else 0) }
    var query by remember { mutableStateOf("") }
    val searching = query.isNotBlank()
    Column(Modifier.fillMaxWidth().height(320.dp).background(MaterialTheme.colorScheme.surface)) {
        Box(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            BasicTextField(
                query, { query = it }, singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("🔍 Search stickers", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                    inner()
                },
            )
        }
        if (!searching) Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val labels = listOf("🕘 Recent", "⭐ Mine") + packs.map { "${it.icon} ${it.name}" }
            labels.forEachIndexed { i, label ->
                Text(
                    label, Modifier.clickable { tab = i }.padding(vertical = 4.dp),
                    fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                    color = if (tab == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when {
            searching -> {
                val words = query.trim().lowercase().split(' ').filter { it.isNotBlank() }
                val hits = allEmoji.filter { emo -> words.all { w -> emo.words.split(' ').any { it.startsWith(w) } } }
                if (hits.isEmpty()) Text("No stickers match “${query.trim()}”.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else EmojiGrid(hits.map { it.e }, onSend)
            }
            tab == 0 -> {
                if (recents.isEmpty()) Text("Stickers you send show up here.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else LazyVerticalGrid(
                    GridCells.Fixed(4), Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(recents) { r ->
                        Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).clickable { onSend(r) }, contentAlignment = Alignment.Center) {
                            if (r.startsWith(EMOJI_STICKER_PREFIX)) Text(r.removePrefix(EMOJI_STICKER_PREFIX), fontSize = 36.sp)
                            else coil3.compose.AsyncImage(r, null, Modifier.aspectRatio(1f), contentScale = ContentScale.Fit)
                        }
                    }
                }
            }
            tab == 1 -> {
                LazyVerticalGrid(
                    GridCells.Fixed(4), Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Box(
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable { onCreate() },
                            contentAlignment = Alignment.Center,
                        ) { androidx.compose.material3.Icon(Icons.Filled.Add, null, modifier = Modifier.size(28.dp)) }
                    }
                    items(favourites, key = { it.id }) { s ->
                        coil3.compose.AsyncImage(
                            s.url, null,
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = { onSend(s.url) }, onLongClick = { onRemove(s) }),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
                if (favourites.isEmpty()) Text(
                    "Tap ＋ to make a sticker from a photo, or tap a sticker in a chat to save it. Long-press to remove.",
                    Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> EmojiGrid(packs[tab - 2].items.map { it.e }, onSend)
        }
    }
}

@Composable
private fun EmojiGrid(emojis: List<String>, onSend: (String) -> Unit) {
    LazyVerticalGrid(GridCells.Fixed(6), Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp)) {
        items(emojis) { e ->
            Text(e, Modifier.clickable { onSend(EMOJI_STICKER_PREFIX + e) }.padding(6.dp), fontSize = 30.sp)
        }
    }
}
