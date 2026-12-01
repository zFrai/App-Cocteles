package com.barcraft.app

import android.app.Application
import android.os.Build
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.barcraft.app.utils.Txt
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class BarCraftApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Txt.init(this)
        container = AppContainer(this)
        container.appLock.start()
        if (container.firebaseEnabled) {
            // Avisos de mensajes, seguidores y comentarios (#115): con las Cloud Functions desplegadas
            // (SERVER_PUSH) llegan por FCM aunque la app esté cerrada; si no, mientras la app está viva.
            if (BuildConfig.SERVER_PUSH) container.notifier.createChannels()
            else container.notificationWatcher.start()
            syncPushToken()
            // Todas las recetas de la cuenta se guardan en la nube y se recuperan en otro móvil.
            container.recipeCloudSync.start(container.authRepository.observeUid())
        }
    }

    /** Guarda el token de FCM de este móvil en la cuenta con la que se entra (#115). */
    private fun syncPushToken() {
        MainScope().launch {
            container.authRepository.observeUid().distinctUntilChanged().collect { uid ->
                if (uid != null) runCatching { container.pushTokenRepository.register(uid) }
                    .onFailure { Log.w("BarCraft", "No se pudo guardar el token de avisos: ${it.message}") }
            }
        }
    }

    /** Cargador de imágenes con soporte para GIFs animados (GIPHY). */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(ImageDecoderDecoder.Factory())
                else add(GifDecoder.Factory())
            }
            .crossfade(true)
            .build()
}
