package com.barcraft.app.ui.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barcraft.app.AppContainer
import com.barcraft.app.R
import com.barcraft.app.model.Follow
import com.barcraft.app.model.NotificationPrefs
import com.barcraft.app.model.ProfileLinks
import com.barcraft.app.model.UserProfile
import com.barcraft.app.repository.AvatarCrop
import com.barcraft.app.ui.social.launchSafely
import com.barcraft.app.ui.theme.AppTheme
import com.barcraft.app.utils.Txt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ProfileViewModel(private val container: AppContainer) : ViewModel() {

    val theme: StateFlow<AppTheme> = container.settings.theme

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    fun setTheme(theme: AppTheme) = container.settings.setTheme(theme)

    /** Control de solidez de los temas (0 = transparente, 1 = sólido). */
    val solidity: StateFlow<Float> = container.settings.solidity

    fun setSolidity(value: Float, persist: Boolean) = container.settings.setSolidity(value, persist)

    val solidityEnabled: StateFlow<Boolean> = container.settings.solidityEnabled

    fun setSolidityEnabled(enabled: Boolean) = container.settings.setSolidityEnabled(enabled)

    /** "Perfil dinámico" (animaciones en la Vista Barman). */
    val dynamicProfile: StateFlow<Boolean> = container.settings.dynamicProfile

    fun setDynamicProfile(enabled: Boolean) = container.settings.setDynamicProfile(enabled)

    /** Publicaciones, seguidores y seguidos del usuario, para los contadores de la cabecera. */
    fun stats(uid: String): Flow<ProfileStats> = combine(
        container.socialRepository.observeByAuthor(uid),
        container.friendsRepository.observeFollowers(uid),
        container.friendsRepository.observeFollowing(uid)
    ) { posts, followers, following -> profileStatsOf(posts.size, followers, following) }.catch { emit(ProfileStats()) }

    /** Barman o Admin: ver la app como Cliente (#123). */
    fun setClientView(enabled: Boolean) = container.settings.setClientView(enabled)

    fun updateProfile(uid: String, name: String, bio: String) {
        if (name.trim().length < 2) {
            viewModelScope.launch { _messages.emit(Txt.get(R.string.msg_name_too_short)) }
            return
        }
        launchSafely(_messages, Txt.get(R.string.msg_profile_save_failed)) {
            container.userRepository.updateProfile(uid, name, bio)
            _messages.emit(Txt.get(R.string.msg_profile_updated))
        }
    }

    // ── Foto de perfil ───────────────────────────────────────────────
    private val _uploadingPhoto = MutableStateFlow(false)
    val uploadingPhoto: StateFlow<Boolean> = _uploadingPhoto

    /** Sube la foto elegida (con el recorte [crop]), la pone en el perfil y borra la anterior. */
    fun setPhoto(me: UserProfile, source: Uri, crop: AvatarCrop? = null) {
        if (_uploadingPhoto.value) return
        _uploadingPhoto.value = true
        viewModelScope.launch {
            val media = container.mediaRepository
            var newId: String? = null
            runCatching {
                val id = media.uploadAvatar(me.uid, source, crop).also { newId = it }
                container.userRepository.setPhoto(me.uid, id)
                container.avatarCache.set(me.uid, id)
                if (me.photoId.isNotBlank() && me.photoId != id) media.delete(me.photoId)
            }.onSuccess {
                _messages.emit(Txt.get(R.string.msg_profile_photo_updated))
            }.onFailure {
                newId?.let { media.delete(it) } // no dejar la foto subida sin usar
                _messages.emit(Txt.get(R.string.msg_profile_photo_failed))
            }
            _uploadingPhoto.value = false
        }
    }

    fun removePhoto(me: UserProfile) {
        if (me.photoId.isBlank()) return
        launchSafely(_messages, Txt.get(R.string.msg_profile_photo_failed)) {
            container.userRepository.setPhoto(me.uid, "")
            container.avatarCache.set(me.uid, "")
            container.mediaRepository.delete(me.photoId)
            _messages.emit(Txt.get(R.string.msg_profile_photo_removed))
        }
    }

    fun updateLinks(uid: String, links: ProfileLinks) {
        launchSafely(_messages, Txt.get(R.string.msg_links_save_failed)) {
            container.userRepository.updateLinks(uid, links)
            _messages.emit(Txt.get(R.string.msg_saved))
        }
    }

    // ── Configuración de la cuenta ───────────────────────────────────
    fun setPrivateAccount(uid: String, private: Boolean) {
        launchSafely(_messages, Txt.get(R.string.msg_privacy_failed)) {
            container.userRepository.setPrivateAccount(uid, private)
            _messages.emit(if (private) Txt.get(R.string.msg_account_private) else Txt.get(R.string.msg_account_public))
        }
    }

    fun notificationPrefs(uid: String): Flow<NotificationPrefs> =
        container.userRepository.observeNotificationPrefs(uid)

    fun setNotificationPref(uid: String, key: String, enabled: Boolean) {
        launchSafely(_messages, Txt.get(R.string.msg_notice_save_failed)) {
            container.userRepository.setNotificationPref(uid, key, enabled)
        }
    }

    // ── Seguridad (solo con cuenta) ──────────────────────────────────
    fun isBiometricEnabled(uid: String) = container.lockStore.isBiometricEnabled(uid)
    fun setBiometric(uid: String, enabled: Boolean) = container.lockStore.setBiometricEnabled(uid, enabled)

    /** Borra el PIN y bloquea: al instante se pide crear uno nuevo. */
    fun changePin(uid: String) {
        container.lockStore.clear(uid)
        container.appLock.lock()
    }

    fun lockNow() = container.appLock.lock()

    // ── Descargas de fotos y audios ──────────────────────────────────
    fun downloadsBytes(): Long =
        if (container.firebaseEnabled) container.mediaRepository.downloadedBytes() else 0L

    fun clearDownloads() {
        if (container.firebaseEnabled) container.mediaRepository.clearDownloads()
        viewModelScope.launch { _messages.emit(Txt.get(R.string.msg_downloads_cleared)) }
    }

    /** Importa recetas de un archivo JSON exportado por la app (#75). */
    fun importJson(context: android.content.Context, uri: Uri) = viewModelScope.launch {
        val message = runCatching {
            val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    // Límite de 5 MB: una copia de 1000 recetas ocupa mucho menos.
                    val bytes = input.readBytes()
                    require(bytes.size <= 5 * 1024 * 1024) { "Archivo demasiado grande" }
                    bytes.toString(Charsets.UTF_8)
                } ?: error("No se pudo abrir")
            }
            container.cocktailRepository.importJson(text)
        }.fold(
            onSuccess = { r ->
                when {
                    r.imported == 0 && r.skipped > 0 -> Txt.get(R.string.msg_import_nothing_new, r.skipped)
                    r.skipped > 0 -> Txt.get(R.string.msg_import_done_skipped, r.imported, r.skipped)
                    else -> Txt.get(R.string.msg_import_done, r.imported)
                }
            },
            onFailure = { Txt.get(R.string.msg_import_invalid) }
        )
        _messages.emit(message)
    }

    fun exportJson(onReady: (String) -> Unit) = viewModelScope.launch {
        onReady(container.cocktailRepository.exportJson())
    }
}

data class ProfileStats(val posts: Int = 0, val followers: Int = 0, val following: Int = 0)

/** Solo cuentan los seguimientos aceptados: las solicitudes pendientes a cuentas privadas no. */
internal fun profileStatsOf(posts: Int, followers: List<Follow>, following: List<Follow>) = ProfileStats(
    posts = posts,
    followers = followers.count { it.accepted },
    following = following.count { it.accepted }
)
