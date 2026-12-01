package com.barcraft.app

import android.content.Context
import com.barcraft.app.data.local.AppDatabase
import com.barcraft.app.data.local.BiometricCredentialStore
import com.barcraft.app.data.local.LockStore
import com.barcraft.app.data.local.SavedChatRecipes
import com.barcraft.app.data.local.SettingsStore
import com.barcraft.app.data.remote.FirebaseProvider
import com.barcraft.app.notifications.NotificationWatcher
import com.barcraft.app.notifications.Notifier
import com.barcraft.app.repository.AuthRepository
import com.barcraft.app.repository.AvatarCache
import com.barcraft.app.repository.BarmanRequestRepository
import com.barcraft.app.repository.ChatRepository
import com.barcraft.app.repository.CocktailRepository
import com.barcraft.app.repository.FavoritesRepository
import com.barcraft.app.repository.PushTokenRepository
import com.barcraft.app.repository.FriendsRepository
import com.barcraft.app.repository.GiphyRepository
import com.barcraft.app.repository.MediaRepository
import com.barcraft.app.repository.ReportRepository
import com.barcraft.app.repository.RecipeCloudSync
import com.barcraft.app.repository.RecipeShareRepository
import com.barcraft.app.repository.RecipeRatingRepository
import com.barcraft.app.repository.SocialRepository
import com.barcraft.app.repository.UserRepository
import com.barcraft.app.utils.AppLockController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * Contenedor de dependencias (inyección manual, sin librerías extra).
 * Los repositorios de Firebase solo se crean si Firebase está configurado.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val firebaseEnabled: Boolean = FirebaseProvider.isConfigured(appContext)

    val settings = SettingsStore(appContext)
    val savedChatRecipes = SavedChatRecipes(appContext)
    val lockStore = LockStore(appContext)
    val biometricLogin = BiometricCredentialStore(appContext)
    val appLock = AppLockController()

    /**
     * Las recetas son de quien tiene la sesión abierta: la cuenta de Firebase, o el invitado ("").
     * Sin nadie dentro (pantalla de inicio de sesión) no se ve ninguna.
     */
    val cocktailRepository by lazy {
        val owner: Flow<String?> =
            if (!firebaseEnabled) flowOf("")
            else combine(authRepository.observeUid(), settings.guestMode) { uid, guest ->
                uid ?: if (guest) "" else null
            }
        CocktailRepository(AppDatabase.get(appContext), owner, accountsEnabled = firebaseEnabled)
    }
    val giphyRepository = GiphyRepository(BuildConfig.GIPHY_API_KEY)

    private val firestore by lazy {
        FirebaseFirestore.getInstance().apply {
            // Caché local limitada a 50 MB: los chats se ven sin conexión sin llenar el móvil.
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().setSizeBytes(50L * 1024 * 1024).build())
                .build()
        }
    }

    val authRepository by lazy { AuthRepository(FirebaseAuth.getInstance(), firestore) }
    val userRepository by lazy { UserRepository(firestore) }
    val chatRepository by lazy { ChatRepository(firestore) }
    val socialRepository by lazy { SocialRepository(firestore) }
    val recipeShareRepository by lazy { RecipeShareRepository(firestore) }
    /** Copia en la nube de todas las recetas de cada cuenta, también las privadas. */
    val recipeCloudSync by lazy { RecipeCloudSync(firestore, cocktailRepository, userRepository, appContext) }
    val recipeRatingRepository by lazy { RecipeRatingRepository(firestore) }
    val friendsRepository by lazy { FriendsRepository(firestore) }
    val favoritesRepository by lazy { FavoritesRepository(firestore) }
    val pushTokenRepository by lazy { PushTokenRepository(firestore) }
    val mediaRepository by lazy { MediaRepository(firestore, appContext) }
    val reportRepository by lazy { ReportRepository(firestore) }
    val barmanRequestRepository by lazy { BarmanRequestRepository(firestore, mediaRepository) }
    val avatarCache by lazy { AvatarCache(userRepository) }

    /** Notificaciones locales (#115). */
    val notifier by lazy { Notifier(appContext) }
    val notificationWatcher by lazy { NotificationWatcher(this) }
}
