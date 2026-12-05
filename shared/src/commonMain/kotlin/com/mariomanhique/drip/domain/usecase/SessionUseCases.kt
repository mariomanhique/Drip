package com.mariomanhique.drip.domain.usecase

import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.repository.DripRepository

class ObserveDripState(private val repo: DripRepository) {
    operator fun invoke() = repo.state
}

class ObserveMessages(private val repo: DripRepository) {
    operator fun invoke() = repo.messages
}

class GetNowMs(private val repo: DripRepository) {
    operator fun invoke(): Long = repo.nowMs()
}

class RefreshClock(private val repo: DripRepository) {
    operator fun invoke() = repo.tick()
}

class RegisterUser(private val repo: DripRepository) {
    operator fun invoke(name: String, handle: String, password: String, ageConfirmed: Boolean): String? =
        repo.register(name, handle, password, ageConfirmed)
}

class LoginUser(private val repo: DripRepository) {
    operator fun invoke(handle: String, password: String): String? = repo.login(handle, password)
}

class LinkAccount(private val repo: DripRepository) {
    operator fun invoke(uid: String, email: String, displayName: String): String? =
        repo.linkAccount(uid, email, displayName)
}

class LogoutUser(private val repo: DripRepository) {
    operator fun invoke() = repo.logout()
}

class UpdateProfile(private val repo: DripRepository) {
    operator fun invoke(name: String, bio: String, interests: Set<Category>, photoUri: String?): String? =
        repo.updateProfile(name, bio, interests, photoUri)
}
