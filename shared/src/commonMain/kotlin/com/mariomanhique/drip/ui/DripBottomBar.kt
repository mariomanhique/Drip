package com.mariomanhique.drip.ui

import com.mariomanhique.drip.presentation.navigation.Tab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** True on iOS, where the bar follows the Instagram style: icon-only, hairline divider, filled when selected. */
val LocalIosStyle = staticCompositionLocalOf { false }

/** Platform-native tab bar supplied by the host (UITabBar on iOS). */
typealias NativeTabBar = @Composable (selected: Tab?, onSelect: (Tab) -> Unit) -> Unit

val LocalNativeTabBar = staticCompositionLocalOf<NativeTabBar?> { null }

/** Space screens must leave at the bottom when the tab bar floats over the content. */
val LocalBottomBarInset = androidx.compose.runtime.compositionLocalOf { 0.dp }

@Composable
fun bottomBarListPadding() = androidx.compose.foundation.layout.PaddingValues(16.dp, 16.dp, 16.dp, 16.dp + LocalBottomBarInset.current)

/** Number of full-screen dialogs currently shown; the native tab bar is an overlay and must hide meanwhile. */
private val fullscreenOverlays = androidx.compose.runtime.mutableStateOf(0)

@Composable
fun HideTabBarWhileShown() {
    androidx.compose.runtime.DisposableEffect(Unit) {
        fullscreenOverlays.value++
        onDispose { fullscreenOverlays.value-- }
    }
}

@Composable
fun DripBottomBar(selected: Tab?, onSelect: (Tab) -> Unit) {
    val native = LocalNativeTabBar.current
    if (native != null && fullscreenOverlays.value > 0) return
    if (native != null) native(selected, onSelect)
    else if (LocalIosStyle.current) IosBottomBar(selected, onSelect) else AndroidBottomBar(selected, onSelect)
}

/** Height of the floating pill plus its gap above the system navigation bar. */
val FloatingBarHeight = 56.dp + 12.dp

@Composable
private fun AndroidBottomBar(selected: Tab?, onSelect: (Tab) -> Unit) {
    Box(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(56.dp)
                .shadow(8.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { tab ->
                val isSelected = tab == selected
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(interactionSource = null, indication = null) { onSelect(tab) },
                    contentAlignment = Alignment.Center,
                ) {
                    val scale by androidx.compose.animation.core.animateFloatAsState(
                        if (isSelected) 1.18f else 1f,
                        androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f),
                        label = "tabScale",
                    )
                    val alpha by androidx.compose.animation.core.animateFloatAsState(if (isSelected) 1f else 0.6f, label = "tabAlpha")
                    Icon(
                        TabIcons.of(tab, isSelected),
                        contentDescription = tab.localizedLabel(),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                        modifier = Modifier.size(26.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                    )
                }
            }
        }
    }
}

@Composable
private fun IosBottomBar(selected: Tab?, onSelect: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).height(49.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { tab ->
                val isSelected = tab == selected
                Box(
                    Modifier.weight(1f).fillMaxWidth().height(49.dp).clickable(
                        interactionSource = null, indication = null,
                    ) { onSelect(tab) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        TabIcons.of(tab, isSelected),
                        contentDescription = tab.localizedLabel(),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}
