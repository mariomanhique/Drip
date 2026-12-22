package com.mariomanhique.drip.presentation.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mariomanhique.drip.auth.AuthResult
import com.mariomanhique.drip.domain.usecase.LinkAccount
import com.mariomanhique.drip.domain.usecase.LoginUser
import com.mariomanhique.drip.domain.usecase.RegisterUser
import com.mariomanhique.drip.domain.usecase.SendPhoneCode
import com.mariomanhique.drip.domain.usecase.VerifyPhoneCode
import com.mariomanhique.drip.domain.usecase.SignInWithApple
import com.mariomanhique.drip.domain.usecase.SignInWithEmail
import com.mariomanhique.drip.domain.usecase.SignInWithGoogle
import com.mariomanhique.drip.domain.usecase.SignUpWithEmail
import com.mariomanhique.drip.domain.usecase.SupportsApple
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

class AuthViewModel(
    private val signUpWithEmail: SignUpWithEmail,
    private val signInWithEmail: SignInWithEmail,
    private val signInWithGoogle: SignInWithGoogle,
    private val signInWithApple: SignInWithApple,
    private val sendPhoneCode: SendPhoneCode,
    private val verifyPhoneCode: VerifyPhoneCode,
    private val linkAccount: LinkAccount,
    private val registerUser: RegisterUser,
    private val loginUser: LoginUser,
    supportsApple: SupportsApple,
    private val messenger: Messenger,
    navigator: Navigator,
) : ScreenViewModel(navigator, messenger) {
    var busy by mutableStateOf(false)
        private set

    val message get() = messenger.message
    val appleSupported = supportsApple()

    fun consumeMessage() = messenger.consume()

    private fun onAuth(result: AuthResult) {
        busy = false
        val user = result.user
        if (user == null) toast(result.error ?: "Sign-in failed")
        else notify(linkAccount(user.uid, user.email, user.displayName))
    }

    fun signUpEmail(name: String, email: String, password: String, ageConfirmed: Boolean) {
        // The use case invokes the callback later, so flag busy first and undo on a validation error.
        busy = true
        val error = signUpWithEmail(name, email, password, ageConfirmed, ::onAuth)
        if (error != null) { busy = false; toast(error) }
    }

    fun signInEmail(email: String, password: String) {
        busy = true
        signInWithEmail(email, password, ::onAuth)
    }

    fun signInGoogle(registering: Boolean, ageConfirmed: Boolean) {
        busy = true
        val error = signInWithGoogle(registering, ageConfirmed, ::onAuth)
        if (error != null) { busy = false; toast(error) }
    }

    fun signInApple(registering: Boolean, ageConfirmed: Boolean) {
        busy = true
        val error = signInWithApple(registering, ageConfirmed, ::onAuth)
        if (error != null) { busy = false; toast(error) }
    }

    var codeSent by mutableStateOf(false)
        private set

    fun sendCode(phone: String, registering: Boolean, ageConfirmed: Boolean) {
        if (registering && !ageConfirmed) { toast("You must be ${com.mariomanhique.drip.domain.Rules.MIN_AGE} or older to use Drip"); return }
        busy = true
        val error = sendPhoneCode(phone) { err ->
            busy = false
            if (err == null) codeSent = true else toast(err)
        }
        if (error != null) { busy = false; toast(error) }
    }

    fun verifyCode(code: String) {
        busy = true
        val error = verifyPhoneCode(code, ::onAuth)
        if (error != null) { busy = false; toast(error) }
    }

    fun changeNumber() { codeSent = false }

    fun register(name: String, handle: String, password: String, ageConfirmed: Boolean) =
        notify(registerUser(name, handle, password, ageConfirmed))

    fun login(handle: String, password: String) = notify(loginUser(handle, password))
}
