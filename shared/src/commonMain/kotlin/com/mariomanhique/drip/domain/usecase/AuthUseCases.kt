package com.mariomanhique.drip.domain.usecase

import com.mariomanhique.drip.auth.AuthResult
import com.mariomanhique.drip.auth.AuthService
import com.mariomanhique.drip.auth.AuthUser
import com.mariomanhique.drip.domain.Rules

private fun ageError() = "You must be ${Rules.MIN_AGE} or older to use Drip"

/** Returns a validation error without calling the provider, or null once [onResult] is pending. */
class SignUpWithEmail(private val auth: AuthService) {
    operator fun invoke(
        name: String,
        email: String,
        password: String,
        ageConfirmed: Boolean,
        onResult: (AuthResult) -> Unit,
    ): String? {
        val error = when {
            name.isBlank() -> "Enter your name"
            !ageConfirmed -> ageError()
            else -> null
        }
        if (error == null) auth.signUp(email.trim(), password, name.trim(), onResult)
        return error
    }
}

class SignInWithEmail(private val auth: AuthService) {
    operator fun invoke(email: String, password: String, onResult: (AuthResult) -> Unit) =
        auth.signIn(email.trim(), password, onResult)
}

class SignInWithGoogle(private val auth: AuthService) {
    operator fun invoke(registering: Boolean, ageConfirmed: Boolean, onResult: (AuthResult) -> Unit): String? {
        if (registering && !ageConfirmed) return ageError()
        auth.signInWithGoogle(onResult)
        return null
    }
}

class SignInWithApple(private val auth: AuthService) {
    operator fun invoke(registering: Boolean, ageConfirmed: Boolean, onResult: (AuthResult) -> Unit): String? {
        if (registering && !ageConfirmed) return ageError()
        auth.signInWithApple(onResult)
        return null
    }
}

class SendPhoneCode(private val auth: AuthService) {
    operator fun invoke(phone: String, onResult: (String?) -> Unit): String? {
        val p = phone.filter { it.isDigit() || it == '+' }
        if (!p.startsWith("+") || p.count { it.isDigit() } < 8) return "Enter your number with country code, e.g. +351912345678"
        auth.sendPhoneCode(p, onResult)
        return null
    }
}

class VerifyPhoneCode(private val auth: AuthService) {
    operator fun invoke(code: String, onResult: (AuthResult) -> Unit): String? {
        if (code.trim().length < 6) return "Enter the 6-digit code"
        auth.verifyPhoneCode(code.trim(), onResult)
        return null
    }
}

class SupportsApple(private val auth: AuthService) {
    operator fun invoke(): Boolean = auth.supportsApple()
}

class GetCurrentAuthUser(private val auth: AuthService) {
    operator fun invoke(): AuthUser? = auth.currentUser()
}

class SignOut(private val auth: AuthService) {
    operator fun invoke() = auth.signOut()
}
