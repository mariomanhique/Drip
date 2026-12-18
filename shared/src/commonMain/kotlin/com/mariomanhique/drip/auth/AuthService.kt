package com.mariomanhique.drip.auth

class AuthUser(val uid: String, val email: String, val displayName: String)

/** Either [user] or [error] is set. */
class AuthResult(val user: AuthUser?, val error: String?)

/**
 * Callback-based so Swift can implement it without Kotlin suspend/value-class interop.
 * Android implements it with the Firebase Android SDK, iOS with the Firebase iOS SDK in Swift.
 */
interface AuthService {
    fun currentUser(): AuthUser?
    fun signUp(email: String, password: String, displayName: String, onResult: (AuthResult) -> Unit)
    fun signIn(email: String, password: String, onResult: (AuthResult) -> Unit)
    fun signInWithGoogle(onResult: (AuthResult) -> Unit)
    fun supportsApple(): Boolean
    fun signInWithApple(onResult: (AuthResult) -> Unit)
    /** Texts an SMS code to [phone] (E.164). [onResult] gets null once sent, or an error. */
    fun sendPhoneCode(phone: String, onResult: (String?) -> Unit)
    /** Completes the sign-in started by [sendPhoneCode]. Android may also finish it automatically via SMS retrieval. */
    fun verifyPhoneCode(code: String, onResult: (AuthResult) -> Unit)
    /** Attaches email and password to the signed-in (phone) account so it can also log in with them. */
    fun linkEmailPassword(email: String, password: String, onResult: (String?) -> Unit)
    fun signOut()
}

/** Used in previews and tests; accepts nothing. */
object NoAuthService : AuthService {
    override fun currentUser(): AuthUser? = null
    override fun signUp(email: String, password: String, displayName: String, onResult: (AuthResult) -> Unit) =
        onResult(AuthResult(null, "Sign-in unavailable"))
    override fun signIn(email: String, password: String, onResult: (AuthResult) -> Unit) =
        onResult(AuthResult(null, "Sign-in unavailable"))
    override fun signInWithGoogle(onResult: (AuthResult) -> Unit) = onResult(AuthResult(null, "Sign-in unavailable"))
    override fun supportsApple() = false
    override fun signInWithApple(onResult: (AuthResult) -> Unit) = onResult(AuthResult(null, "Sign-in unavailable"))
    override fun sendPhoneCode(phone: String, onResult: (String?) -> Unit) = onResult("Sign-in unavailable")
    override fun verifyPhoneCode(code: String, onResult: (AuthResult) -> Unit) = onResult(AuthResult(null, "Sign-in unavailable"))
    override fun linkEmailPassword(email: String, password: String, onResult: (String?) -> Unit) = onResult("Sign-in unavailable")
    override fun signOut() {}
}
