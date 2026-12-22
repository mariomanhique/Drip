package com.mariomanhique.drip.di

import com.mariomanhique.drip.auth.AuthService
import com.mariomanhique.drip.data.Backend
import com.mariomanhique.drip.data.local.DripDatabase
import com.mariomanhique.drip.data.local.LocalCache
import com.mariomanhique.drip.data.local.RoomLocalCache
import com.mariomanhique.drip.data.local.buildDripDatabase
import com.mariomanhique.drip.data.local.platformDatabaseBuilder
import com.mariomanhique.drip.data.local.settingsStore
import com.mariomanhique.drip.data.repository.InMemoryDripRepository
import com.mariomanhique.drip.data.repository.RemoteDripRepository
import com.mariomanhique.drip.domain.repository.DripRepository
import com.mariomanhique.drip.domain.usecase.*
import com.mariomanhique.drip.presentation.AppViewModel
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.auth.AuthViewModel
import com.mariomanhique.drip.presentation.battles.BattlesViewModel
import com.mariomanhique.drip.presentation.challenges.ChallengesViewModel
import com.mariomanhique.drip.presentation.create.CreateOutfitViewModel
import com.mariomanhique.drip.presentation.feed.FeedViewModel
import com.mariomanhique.drip.presentation.feed.SearchViewModel
import com.mariomanhique.drip.presentation.feed.StoriesViewModel
import com.mariomanhique.drip.presentation.messages.MessagesViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator
import com.mariomanhique.drip.presentation.profile.ProfileViewModel
import com.mariomanhique.drip.presentation.profile.SettingsViewModel
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

val dataModule = module {
    single { buildDripDatabase(platformDatabaseBuilder(this)) }
    single { settingsStore() }
    single { get<DripDatabase>().snapshotDao() }
    single { get<DripDatabase>().recentSearchDao() }
    single { com.mariomanhique.drip.data.local.RecentSearches(get()) }
    single<LocalCache> { RoomLocalCache(get()) }
    single<DripRepository> { getOrNull<Backend>()?.let { RemoteDripRepository(it, get()) } ?: InMemoryDripRepository() }
}

val useCaseModule = module {
    factoryOf(::ObserveDripState)
    factoryOf(::ObserveMessages)
    factoryOf(::GetNowMs)
    factoryOf(::RefreshClock)
    factoryOf(::RegisterUser)
    factoryOf(::LoginUser)
    factoryOf(::LinkAccount)
    factoryOf(::LogoutUser)
    factoryOf(::UpdateProfile)

    factoryOf(::ToggleFollow)
    factoryOf(::ToggleBlock)
    factoryOf(::ToggleProps)
    factoryOf(::ToggleSave)
    factoryOf(::AddComment)
    factoryOf(::EditComment)
    factoryOf(::DeleteComment)
    factoryOf(::ToggleCommentLike)
    factoryOf(::DeleteOutfit)
    factoryOf(::SetOutfitArchived)
    factoryOf(::PostStory)
    factoryOf(::MarkStoryViewed)
    factoryOf(::DeleteStory)
    factoryOf(::OpenChat)
    factoryOf(::CloseChat)
    factoryOf(::SendMessage)
    factoryOf(::SendPhotoMessage)
    factoryOf(::RetryPhotoMessage)
    factoryOf(::SendVideoMessage)
    factoryOf(::SendVoiceMessage)
    factoryOf(::SendSticker)
    factoryOf(::ReactToMessage)
    factoryOf(::ChatActions)
    factoryOf(::AddSticker)
    factoryOf(::RemoveSticker)
    factoryOf(::AddGarment)
    factoryOf(::RemoveGarment)
    factoryOf(::MarkConversationRead)
    factoryOf(::SetActivityHidden)
    factoryOf(::SetCommentsDisabled)
    factoryOf(::MarkNotificationsRead)
    factoryOf(::EditCaption)
    factoryOf(::EditPhoto)
    factoryOf(::PublishOutfit)
    factoryOf(::StartBattle)
    factoryOf(::VoteBattle)
    factoryOf(::SendDuel)
    factoryOf(::RespondDuel)
    factoryOf(::VoteChallenge)
    factoryOf(::CreatePrivateChallenge)
    factoryOf(::JoinPrivateChallenge)
    factoryOf(::LeavePrivateChallenge)
    factoryOf(::AddPrivateMembers)
    factoryOf(::RemovePrivateMember)
    factoryOf(::DeletePrivateChallenge)
    factoryOf(::ReportContent)
    factoryOf(::ResolveReport)

    factoryOf(::SignUpWithEmail)
    factoryOf(::SignInWithEmail)
    factoryOf(::SignInWithGoogle)
    factoryOf(::SignInWithApple)
    factoryOf(::SendPhoneCode)
    factoryOf(::CompleteProfile)
    factoryOf(::VerifyPhoneCode)
    factoryOf(::SupportsApple)
    factoryOf(::GetCurrentAuthUser)
    factoryOf(::SignOut)
}

val presentationModule = module {
    // Shared by every ViewModel so navigation and snackbars stay in one place.
    singleOf(::Messenger)
    singleOf(::Navigator)

    viewModelOf(::AppViewModel)
    viewModelOf(::AuthViewModel)
    viewModelOf(::FeedViewModel)
    viewModelOf(::StoriesViewModel)
    viewModelOf(::MessagesViewModel)
    viewModelOf(::SearchViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::CreateOutfitViewModel)
    viewModelOf(::BattlesViewModel)
    viewModelOf(::ChallengesViewModel)
}

val appModules = listOf(dataModule, useCaseModule, presentationModule)

/** [auth] is the platform AuthService; Android registers its own via [config]. */
fun initKoin(auth: AuthService? = null, backend: Backend? = null, config: KoinAppDeclaration? = null): KoinApplication = startKoin {
    com.mariomanhique.drip.billing.Subscriptions.configure()
    config?.invoke(this)
    if (auth != null) modules(module { single<AuthService> { auth } })
    if (backend != null) modules(module { single<Backend> { backend } })
    modules(appModules)
}
