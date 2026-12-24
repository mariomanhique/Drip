package com.mariomanhique.drip.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mariomanhique.drip.domain.Badge
import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.Outfit
import com.mariomanhique.drip.domain.User
import com.mariomanhique.drip.resources.*
import org.jetbrains.compose.resources.stringResource

val DripCoral = Color(0xFFFF7A6B)
val DripCoralDark = Color(0xFFF0505F)
val DripCoralLight = Color(0xFFFFA397)
private val DripInk = Color(0xFF2B1D1B)

private val darkScheme: ColorScheme = darkColorScheme(
    primary = DripCoral,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A1F1C),
    onPrimaryContainer = DripCoralLight,
    secondary = DripCoral,
    onSecondary = Color.White,
    background = Color(0xFF1A1213),
    onBackground = Color(0xFFFBEDEA),
    surface = Color(0xFF251A1B),
    onSurface = Color(0xFFFBEDEA),
    surfaceVariant = Color(0xFF33282A),
    onSurfaceVariant = Color(0xFFB8A09C),
    outline = Color(0xFF4A3B3C),
    outlineVariant = Color(0xFF4A3B3C),
    error = Color(0xFFE5384F),
)

private val lightScheme: ColorScheme = lightColorScheme(
    primary = DripCoral,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E0),
    onPrimaryContainer = DripInk,
    secondary = DripCoral,
    onSecondary = Color.White,
    background = Color(0xFFFFF8F6),
    onBackground = DripInk,
    surface = Color(0xFFFFFFFF),
    onSurface = DripInk,
    surfaceVariant = Color(0xFFF3E6E3),
    onSurfaceVariant = Color(0xFF7A6663),
    outline = Color(0xFFE8D5D1),
    outlineVariant = Color(0xFFE8D5D1),
    error = Color(0xFFE5384F),
)

@Composable
fun DripTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkScheme else lightScheme,
        shapes = androidx.compose.material3.Shapes(
            extraSmall = RoundedCornerShape(0.dp), small = RoundedCornerShape(50),
            medium = RoundedCornerShape(0.dp), large = RoundedCornerShape(0.dp), extraLarge = RoundedCornerShape(0.dp),
        ),
        content = content,
    )
}

@Composable
fun OutfitArt(
    outfit: Outfit,
    modifier: Modifier = Modifier,
    emojiSize: Int = 72,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.BottomCenter,
) {
    val colors = outfit.palette.map { Color(it) }.ifEmpty { listOf(Color.DarkGray, Color.Gray) }
    Box(
        modifier.background(Brush.verticalGradient(if (colors.size == 1) colors + colors else colors)),
        contentAlignment = Alignment.Center,
    ) {
        if (outfit.photoUri != null) {
            var loading by androidx.compose.runtime.remember(outfit.photoUri) { androidx.compose.runtime.mutableStateOf(true) }
            // Bottom-aligned crop keeps the outfit and trims the top of the frame, where faces usually are.
            AsyncImage(
                model = outfit.photoUri, contentDescription = outfit.caption,
                modifier = Modifier.matchParentSize(), contentScale = contentScale, alignment = alignment,
                onState = { loading = it is coil3.compose.AsyncImagePainter.State.Loading },
            )
            if (loading) Box(Modifier.matchParentSize().shimmer())
        } else Text(outfit.emoji, fontSize = emojiSize.sp)
        if (outfit.hidden) {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.7f)), Alignment.Center) {
                Text(stringResource(Res.string.hidden_pending_review), color = Color.White)
            }
        }
    }
}

@Composable
fun Avatar(user: User, size: Dp = 36.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(DripCoralDark, DripCoral))),
        contentAlignment = Alignment.Center,
    ) {
        if (user.photoUri != null) {
            AsyncImage(user.photoUri, user.displayName, Modifier.matchParentSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        } else Text(
            user.displayName.take(1).uppercase(),
            color = Color.Black,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.45f).sp,
        )
    }
}

@Composable
fun UserRow(user: User, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Avatar(user)
        Column(Modifier.weight(1f)) {
            Text(user.displayName, fontWeight = FontWeight.SemiBold)
            Text("@${user.handle}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = modifier.padding(vertical = 8.dp))
}

@Composable
fun CategoryChips(selected: Category?, onSelect: (Category?) -> Unit, allowAll: Boolean = true) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allowAll) FilterChip(selected == null, { onSelect(null) }, { Text(stringResource(Res.string.all)) })
        Category.entries.forEach {
            val label = it.localizedLabel()
            FilterChip(selected == it, { onSelect(it) }, { Text("${it.emoji} $label") })
        }
    }
}

@Composable
fun BadgeChip(badge: Badge, earned: Boolean = true) {
    AssistChip(
        onClick = {},
        label = { Text("${badge.emoji} ${badge.localizedTitle()}") },
        modifier = Modifier.padding(end = 6.dp),
        enabled = earned,
    )
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 4.dp),
    ) { Text(text, fontSize = 12.sp) }
}

@Composable
fun EmptyState(text: String) {
    Box(Modifier.fillMaxWidth().height(160.dp), Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
