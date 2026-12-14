package com.barcraft.app.repository

import com.barcraft.app.R
import com.barcraft.app.data.remote.Collections
import com.barcraft.app.data.remote.uidFlow
import com.barcraft.app.model.Role
import com.barcraft.app.utils.Txt
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

/** Campo del formulario de login/registro al que se refiere un error (#193). */
enum class AuthInput { NAME, EMAIL, PASSWORD, CONFIRM }

/**
 * Error de cuenta con un mensaje para mostrar. [wrongCredentials] = email o contraseña ya no valen.
 * [field] = campo del formulario bajo el que se enseña el aviso (null: bajo el botón principal).
 */
class AuthException(
    message: String,
    val wrongCredentials: Boolean = false,
    val field: AuthInput? = null
) : Exception(message)

/** Cuentas de usuario con Firebase Authentication (email + contraseña o Google). */
class AuthRepository(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {
    val currentUid: String? get() = auth.currentUser?.uid

    /** Email de la sesión actual (viene de Firebase Auth, no del perfil público). */
    val currentEmail: String get() = auth.currentUser?.email.orEmpty()

    fun observeUid(): Flow<String?> = auth.uidFlow()

    /** ¿La cuenta actual tiene contraseña? (las creadas con Google no tienen). */
    val hasPasswordLogin: Boolean
        get() = auth.currentUser?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true

    /** Mientras se crea el perfil al registrarse, [ensureProfile] no debe crearlo por su cuenta. */
    @Volatile
    private var creatingProfile = false

    suspend fun login(email: String, password: String): Result<Unit> = runCatching {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        Unit
    }.mapError()

    suspend fun register(name: String, email: String, password: String): Result<Unit> = runCatching {
        creatingProfile = true
        try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = requireNotNull(result.user)
            user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).await()
            createProfile(user.uid, name.trim(), email.trim())
        } finally {
            creatingProfile = false
        }
    }.mapError()

    /**
     * Entra (o crea la cuenta) con Google. Si es la primera vez, se crea el perfil (como Comensal)
     * con el nombre de la cuenta de Google.
     */
    suspend fun signInWithGoogle(idToken: String): Result<Unit> = runCatching {
        creatingProfile = true
        try {
            val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            val user = requireNotNull(result.user)
            val exists = db.collection(Collections.USERS).document(user.uid).get().await().exists()
            if (!exists) {
                val email = user.email.orEmpty()
                val name = user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore('@').ifBlank { Txt.get(R.string.user_fallback_name) }
                createProfile(user.uid, name, email)
            }
        } finally {
            creatingProfile = false
        }
    }.mapError(google = true)

    /** Crea el documento del usuario si no existe (por ejemplo, cuentas creadas desde la consola). */
    suspend fun ensureProfile(uid: String) {
        if (creatingProfile) return
        val user = auth.currentUser ?: return
        if (user.uid != uid) return
        val doc = db.collection(Collections.USERS).document(uid).get().await()
        if (!doc.exists()) {
            createProfile(uid, user.displayName ?: user.email?.substringBefore('@') ?: Txt.get(R.string.user_fallback_name), user.email.orEmpty())
        }
    }

    /**
     * Toda cuenta nueva empieza como Comensal (#125): el rol Barman lo da un Admin tras revisar
     * una solicitud, y las reglas de Firestore no dejan crear el perfil con otro rol.
     */
    private suspend fun createProfile(uid: String, name: String, email: String) {
        // El email no va en el perfil público (lo leería cualquier usuario): se guarda aparte en emails/{uid}.
        // Si falla (p. ej. reglas aún sin publicar) no se bloquea el registro: se reintenta al entrar.
        if (email.isNotBlank()) {
            runCatching { db.collection(Collections.EMAILS).document(uid).set(mapOf("email" to email)).await() }
        }
        db.collection(Collections.USERS).document(uid).set(
            mapOf(
                "name" to name,
                "role" to Role.CLIENTE.id,
                "banned" to false,
                "bio" to "",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /**
     * Firebase envía el correo con el enlace para elegir otra contraseña (gratis y sin servidor).
     * Si el email no tiene cuenta se responde igual que si la tuviera, para no revelar qué emails
     * están registrados. Con la protección de enumeración de Firebase activada ya pasa así.
     */
    suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        try {
            auth.sendPasswordResetEmail(email.trim()).await()
        } catch (e: FirebaseAuthInvalidUserException) {
            // Sin cuenta: se calla a propósito.
        }
        Unit
    }.fold({ Result.success(it) }, { Result.failure(AuthException(resetMessage(it))) })

    private fun resetMessage(e: Throwable): String = when (e) {
        is FirebaseAuthInvalidCredentialsException -> Txt.get(R.string.auth_error_invalid_email)
        is FirebaseTooManyRequestsException -> Txt.get(R.string.auth_error_too_many_requests)
        is FirebaseNetworkException -> Txt.get(R.string.error_no_connection)
        else -> Txt.get(R.string.error_generic)
    }

    fun logout() = auth.signOut()

    /** Comprueba la contraseña de la cuenta (para recuperar el PIN de bloqueo). */
    suspend fun verifyPassword(password: String): Result<Unit> = runCatching {
        val user = requireNotNull(auth.currentUser)
        val email = requireNotNull(user.email)
        user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
        Unit
    }.mapError()

    /** Recuperar el PIN en cuentas de Google: se confirma la misma cuenta de Google. */
    suspend fun verifyGoogle(idToken: String): Result<Unit> = runCatching {
        val user = requireNotNull(auth.currentUser)
        user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
        Unit
    }.mapError(google = true)

    private fun <T> Result<T>.mapError(google: Boolean = false): Result<T> =
        fold({ Result.success(it) }, {
            Result.failure(
                AuthException(
                    friendlyMessage(it, google),
                    wrongCredentials = !google && (it is FirebaseAuthInvalidCredentialsException || it is FirebaseAuthInvalidUserException),
                    field = if (google) null else fieldOf(it)
                )
            )
        })

    private fun friendlyMessage(e: Throwable, google: Boolean): String = when {
        google && e is FirebaseAuthUserCollisionException ->
            Txt.get(R.string.auth_error_google_collision)
        google && e is FirebaseAuthInvalidUserException ->
            Txt.get(R.string.auth_error_google_wrong_account)
        google && e is FirebaseAuthInvalidCredentialsException ->
            Txt.get(R.string.auth_error_google_invalid)
        else -> friendlyMessage(e)
    }

    /** Campo al que apunta cada error de Firebase (email repetido o sin cuenta, contraseña débil). */
    private fun fieldOf(e: Throwable): AuthInput? = when (e) {
        is FirebaseAuthUserCollisionException, is FirebaseAuthInvalidUserException -> AuthInput.EMAIL
        is FirebaseAuthWeakPasswordException -> AuthInput.PASSWORD
        else -> null
    }

    private fun friendlyMessage(e: Throwable): String = when (e) {
        is FirebaseTooManyRequestsException -> Txt.get(R.string.auth_error_too_many_requests)
        is FirebaseAuthWeakPasswordException -> Txt.get(R.string.auth_error_short_password)
        is FirebaseAuthUserCollisionException -> Txt.get(R.string.auth_error_email_in_use)
        is FirebaseAuthInvalidUserException -> Txt.get(R.string.auth_error_no_account)
        is FirebaseAuthInvalidCredentialsException -> Txt.get(R.string.auth_error_wrong_credentials)
        is FirebaseNetworkException -> Txt.get(R.string.error_no_connection)
        else -> e.message ?: Txt.get(R.string.error_generic)
    }
}
