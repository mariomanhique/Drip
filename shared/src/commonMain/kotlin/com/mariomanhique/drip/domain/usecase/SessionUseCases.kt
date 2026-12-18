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

class CompleteProfile(private val repo: DripRepository, private val auth: com.mariomanhique.drip.auth.AuthService) {
    operator fun invoke(name: String, handle: String, email: String, password: String, onDone: (String?) -> Unit) {
        if (email.isBlank() && password.isEmpty()) return repo.completeProfile(name, handle, onDone)
        when {
            !Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(email.trim()) -> return onDone("That email address looks invalid")
            password.length < 6 -> return onDone("Password must be at least 6 characters")
        }
        auth.linkEmailPassword(email.trim(), password) { error ->
            if (error != null) onDone(error) else repo.completeProfile(name, handle, onDone)
        }
    }
}

class LogoutUser(private val repo: DripRepository) {
    operator fun invoke() = repo.logout()
}

class UpdateProfile(private val repo: DripRepository) {
    operator fun invoke(name: String, bio: String, interests: Set<Category>, photoUri: String?): String? =
        repo.updateProfile(name, bio, interests, photoUri)
}
