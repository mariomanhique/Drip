package com.mariomanhique.drip

import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.localizeMessage
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.CompositionLocalProvider
import com.mariomanhique.drip.ui.LocalPhotoPicker
import com.mariomanhique.drip.ui.LocalSharer
import com.mariomanhique.drip.ui.PhotoPicker
import com.mariomanhique.drip.ui.Sharer
import com.mariomanhique.drip.ui.NativeTabBar
import com.mariomanhique.drip.ui.DripTheme
import com.mariomanhique.drip.presentation.AppViewModel
import com.mariomanhique.drip.presentation.navigation.Screen
import com.mariomanhique.drip.presentation.navigation.Tab
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import com.mariomanhique.drip.ui.screens.AuthScreen
import com.mariomanhique.drip.ui.screens.StoryViewerHost
import com.mariomanhique.drip.ui.screens.BattlesScreen
import com.mariomanhique.drip.ui.screens.ChallengeDetailScreen
import com.mariomanhique.drip.ui.screens.ChallengesScreen
import com.mariomanhique.drip.ui.screens.CreateOutfitScreen
import com.mariomanhique.drip.ui.screens.EditProfileScreen
import com.mariomanhique.drip.ui.screens.FeedScreen
import com.mariomanhique.drip.ui.screens.OutfitDetailScreen
import com.mariomanhique.drip.ui.screens.ProfileScreen
import com.mariomanhique.drip.ui.screens.RanksScreen
import com.mariomanhique.drip.ui.screens.RulesScreen
import com.mariomanhique.drip.ui.screens.SettingsScreen
import com.mariomanhique.drip.ui.screens.SavedScreen
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(
    sharer: Sharer = Sharer { _, _ -> false },
    photoPicker: PhotoPicker = PhotoPicker { it(null) },
    faceBlurrer: com.mariomanhique.drip.ui.FaceBlurrer? = null,
    subjectCutter: com.mariomanhique.drip.ui.SubjectCutter? = null,
    avatarChecker: com.mariomanhique.drip.ui.AvatarChecker? = null,
    voiceTools: com.mariomanhique.drip.ui.VoiceTools = object : com.mariomanhique.drip.ui.VoiceTools {},
    iosStyle: Boolean = false,
    nativeTabBar: NativeTabBar? = null,
) {
    CompositionLocalProvider(
        LocalSharer provides sharer,
        LocalPhotoPicker provides photoPicker,
        com.mariomanhique.drip.ui.LocalVoiceTools provides voiceTools,
        com.mariomanhique.drip.ui.LocalFaceBlurrer provides faceBlurrer,
        com.mariomanhique.drip.ui.LocalSubjectCutter provides subjectCutter,
        com.mariomanhique.drip.ui.LocalAvatarChecker provides avatarChecker,
        com.mariomanhique.drip.ui.LocalIosStyle provides iosStyle,
        com.mariomanhique.drip.ui.LocalNativeTabBar provides nativeTabBar,
    ) {
        val settings = org.koin.compose.koinInject<com.mariomanhique.drip.data.local.SettingsStore>()
        val language by settings.language.collectAsStateWithLifecycle(null)
        language?.let { lang ->
            // Re-create the tree so every string resource resolves in the new locale.
            key(lang) {
                com.mariomanhique.drip.data.local.applyPlatformLanguage(lang.tag)
                Box(Modifier.dismissKeyboardOnOutsideInteraction()) { AppContent() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun AppContent() {
    DripTheme {
        val vm = koinViewModel<AppViewModel>()
        val state by vm.state.collectAsStateWithLifecycle()
        if (state.currentUserId == null) {
            val restoring = org.koin.compose.koinInject<com.mariomanhique.drip.domain.usecase.GetCurrentAuthUser>()() != null
            if (restoring) {
                Box(Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.background))
                return@DripTheme
            }
            AuthHost()
            return@DripTheme
        }
        if (state.needsProfileSetup) {
            androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                com.mariomanhique.drip.ui.screens.ProfileSetupScreen(vm::finishProfile)
            }
            return@DripTheme
        }
        val badge = state.unreadMessages + state.unreadNotifications
        LaunchedEffect(badge) { com.mariomanhique.drip.ui.setAppBadge(badge) }
        val pendingChat by com.mariomanhique.drip.presentation.navigation.DeepLink.chatUserId.collectAsStateWithLifecycle()
        LaunchedEffect(pendingChat) {
            pendingChat?.let {
                com.mariomanhique.drip.presentation.navigation.DeepLink.chatUserId.value = null
                vm.selectTab(vm.tab)
                vm.stack.add(Screen.Inbox)
                vm.stack.add(Screen.Chat(it))
            }
        }
        val pendingBattle by com.mariomanhique.drip.presentation.navigation.DeepLink.battleId.collectAsStateWithLifecycle()
        LaunchedEffect(pendingBattle) {
            if (pendingBattle != null) {
                com.mariomanhique.drip.presentation.navigation.DeepLink.battleId.value = null
                vm.selectTab(com.mariomanhique.drip.presentation.navigation.Tab.BATTLES)
                vm.stack.add(Screen.BattleDetail(pendingBattle!!))
            }
        }
        val snackbar = remember { SnackbarHostState() }
        val message = vm.message
        val shown = message?.let { localizeMessage(it) }
        LaunchedEffect(message) {
            if (shown != null) {
                snackbar.showSnackbar(shown)
                vm.consumeMessage()
            }
        }
        val screen = vm.stack.lastOrNull()
        LaunchedEffect(screen) { vm.instantNav = false }
        BackHandler(enabled = screen != null) { vm.back() }
        val feedListState = androidx.compose.foundation.lazy.rememberLazyListState()
        val tabScope = androidx.compose.runtime.rememberCoroutineScope()
        var refreshTick by androidx.compose.runtime.mutableIntStateOf(0)
        val onTab: (com.mariomanhique.drip.presentation.navigation.Tab) -> Unit = { t ->
            if (t == com.mariomanhique.drip.presentation.navigation.Tab.FEED && vm.tab == t && screen == null) {
                tabScope.launch { feedListState.animateScrollToItem(0) }
                refreshTick++
            } else vm.selectTab(t)
        }
        val nativeBar = com.mariomanhique.drip.ui.LocalNativeTabBar.current != null
        val floating = nativeBar || !com.mariomanhique.drip.ui.LocalIosStyle.current
        val inChat = screen is Screen.Chat
        val hideBar = inChat || screen == Screen.Paywall || screen == Screen.CustomerCenter || screen == Screen.NewGroup || screen == Screen.Inbox || screen is Screen.GroupInfo
        val barInset = if (hideBar) androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        else if (nativeBar) 49.dp + androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        else if (floating) com.mariomanhique.drip.ui.FloatingBarHeight + androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else 0.dp
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(com.mariomanhique.drip.ui.LocalBottomBarInset provides barInset) {
                Scaffold(
                    topBar = {
                        if (screen != null && screen !is Screen.Chat) BackBar(onBack = { vm.back() }, title = if (screen == Screen.Inbox) stringResource(Res.string.messages) else (screen as? Screen.ChallengeDetail)?.let { d -> state.challenges.firstOrNull { it.id == d.challengeId }?.title }) {
                            if (screen == Screen.Inbox) Text(stringResource(Res.string.group_new), Modifier.clickable { vm.stack.add(Screen.NewGroup) }.padding(vertical = 12.dp), fontSize = 15.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.primary, maxLines = 1)
                            if (screen is Screen.UserProfile && screen.userId != state.currentUserId) {
                                val pvm = koinViewModel<com.mariomanhique.drip.presentation.profile.ProfileViewModel>()
                                var menu by remember { mutableStateOf(false) }
                                var reporting by remember { mutableStateOf(false) }
                                Box {
                                    androidx.compose.material3.IconButton({ menu = true }) {
                                        val c = androidx.compose.material3.MaterialTheme.colorScheme.onBackground
                                        androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
                                            val sw = 2.dp.toPx()
                                            listOf(0.22f to 1f, 0.5f to 0.72f, 0.78f to 0.44f).forEach { (y, w) ->
                                                drawLine(c, androidx.compose.ui.geometry.Offset(size.width * (1 - w), size.height * y), androidx.compose.ui.geometry.Offset(size.width, size.height * y), sw, androidx.compose.ui.graphics.StrokeCap.Round)
                                            }
                                        }
                                    }
                                    androidx.compose.material3.DropdownMenu(menu, { menu = false }) {
                                        androidx.compose.material3.DropdownMenuItem({ Text(stringResource(if (state.isBlocked(screen.userId)) Res.string.unblock else Res.string.block)) }, { menu = false; pvm.block(screen.userId) })
                                        androidx.compose.material3.DropdownMenuItem({ Text(stringResource(Res.string.report)) }, { menu = false; reporting = true })
                                    }
                                }
                                if (reporting) com.mariomanhique.drip.ui.screens.ReportDialog({ reporting = false }) {
                                    pvm.report(com.mariomanhique.drip.domain.ReportTarget.USER, screen.userId, it); reporting = false
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!floating && !hideBar) com.mariomanhique.drip.ui.DripBottomBar(if (screen == null) vm.tab else null, onTab)
                    },
                    snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = barInset)) },
                ) { padding ->
                    Box(if (floating) Modifier.padding(top = padding.calculateTopPadding()) else Modifier.padding(padding)) {
                        androidx.compose.animation.AnimatedContent(
                            targetState = screen to vm.tab,
                            transitionSpec = {
                                if (vm.instantNav) return@AnimatedContent androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                                val push = targetState.first != null && initialState.first == null
                                val pop = targetState.first == null && initialState.first != null
                                val enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220, delayMillis = 60)) +
                                    androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(220, delayMillis = 60), initialScale = if (pop) 1.03f else 0.96f)
                                val exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) +
                                    if (push) androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(120), targetScale = 0.98f)
                                    else androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(120), targetScale = 0.99f)
                                val fromS = initialState.first
                                val toS = targetState.first
                                if (toS == Screen.Settings || fromS == Screen.Settings) {
                                    val forward = toS != null && (fromS == null || fromS != Screen.Settings)
                                    val spec = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(280)
                                    if (forward) androidx.compose.animation.slideInHorizontally(spec) { it } togetherWith androidx.compose.animation.slideOutHorizontally(spec) { -it / 3 }
                                    else androidx.compose.animation.slideInHorizontally(spec) { -it / 3 } togetherWith androidx.compose.animation.slideOutHorizontally(spec) { it }
                                } else enter togetherWith exit
                            },
                            label = "content",
                        ) { (screen, tab) ->
                        when (screen) {
                            null -> when (tab) {
                                Tab.FEED -> FeedScreen(state, listState = feedListState, refreshTick = refreshTick)
                                Tab.BATTLES -> BattlesScreen(state)
                                Tab.CHALLENGES -> ChallengesScreen(state)
                                Tab.RANKS -> RanksScreen(state)
                                Tab.PROFILE -> ProfileScreen(state, state.currentUserId!!)
                            }
                            is Screen.OutfitDetail -> OutfitDetailScreen(state, screen.outfitId)
                            is Screen.BattleDetail -> com.mariomanhique.drip.ui.screens.BattleDetailScreen(state, screen.battleId)
                            is Screen.ChallengeDetail -> ChallengeDetailScreen(state, screen.challengeId)
                            is Screen.UserProfile -> ProfileScreen(state, screen.userId)
                            is Screen.Create -> CreateOutfitScreen(state, screen.challengeId, screen.duelTargetId, screen.photoUri)
                            Screen.EditProfile -> EditProfileScreen(state)
                            is Screen.EditPost -> com.mariomanhique.drip.ui.screens.EditPostScreen(state, screen.outfitId)
                            Screen.Settings -> SettingsScreen()
                            Screen.Search -> com.mariomanhique.drip.ui.screens.SearchScreen(state)
            Screen.Saved -> SavedScreen(state)
                            Screen.Avatars -> com.mariomanhique.drip.ui.screens.AvatarsScreen(state)
                            Screen.Closet -> com.mariomanhique.drip.ui.screens.ClosetScreen(state)
                            Screen.Inbox -> com.mariomanhique.drip.ui.screens.InboxScreen(state)
                            is Screen.Chat -> com.mariomanhique.drip.ui.screens.ChatScreen(state, screen.userId)
                            Screen.NewGroup -> com.mariomanhique.drip.ui.screens.NewGroupScreen(state)
                            is Screen.GroupInfo -> com.mariomanhique.drip.ui.screens.GroupInfoScreen(state, screen.gid)
                            Screen.Notifications -> com.mariomanhique.drip.ui.screens.NotificationsScreen(state)
                            Screen.Rules -> RulesScreen()
                            Screen.Paywall -> com.mariomanhique.drip.ui.screens.PaywallScreen()
                            Screen.CustomerCenter -> com.mariomanhique.drip.ui.screens.CustomerCenterScreen()
                        }
                        }
                    }
                }
            }
            StoryViewerHost(state)
            val viewingStory = koinViewModel<com.mariomanhique.drip.presentation.feed.StoriesViewModel>().viewingAuthor.value != null
            if (floating && !viewingStory && !hideBar) {
                Box(Modifier.align(Alignment.BottomCenter)) {
                    com.mariomanhique.drip.ui.DripBottomBar(if (screen == null) vm.tab else null, onTab)
                }
            }
            com.mariomanhique.drip.ui.FullscreenOverlayHost()
            if (state.currentUserId != null) com.mariomanhique.drip.ui.DripLocker(org.koin.compose.koinInject())
        }
    }
}

@Composable
private fun AuthHost() = androidx.compose.material3.Surface(
    color = androidx.compose.material3.MaterialTheme.colorScheme.background,
    modifier = Modifier.fillMaxSize(),
) { AuthScreen() }

/** Taps on empty space and scrolling both close the keyboard. */
@Composable
private fun Modifier.dismissKeyboardOnOutsideInteraction(): Modifier {
    val focus = LocalFocusManager.current
    val connection = remember(focus) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                focus.clearFocus()
                return Offset.Zero
            }
        }
    }
    return this
        .nestedScroll(connection)
        .pointerInput(focus) { detectTapGestures { focus.clearFocus() } }
}

@Composable
private fun BackBar(onBack: () -> Unit, title: String? = null, trailing: @Composable () -> Unit = {}) {
    androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).height(48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).fillMaxHeight().clickable(onClick = onBack), contentAlignment = Alignment.CenterStart) {
                Text(stringResource(Res.string.back), fontSize = 16.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground)
            }
            if (title != null) Text(
                title, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(2f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
            )
            Row(Modifier.weight(1f), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End, verticalAlignment = Alignment.CenterVertically) { trailing() }
        }
    }
}