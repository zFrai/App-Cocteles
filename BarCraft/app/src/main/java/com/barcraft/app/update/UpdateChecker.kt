package com.barcraft.app.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Release de GitHub más nueva que la app instalada. */
data class AvailableUpdate(
    /** Etiqueta tal cual está en GitHub, p. ej. "v1.4.0". Es lo que se guarda al descartar. */
    val tag: String,
    /** Enlace directo al .apk, o a la página de la release si no lleva APK. */
    val downloadUrl: String
)

/**
 * Comprueba en GitHub Releases si hay una versión nueva de BarCraft.
 * Nunca lanza errores: sin red, con límite de peticiones o con una respuesta rara devuelve null.
 */
class UpdateChecker(
    private val latestReleaseUrl: String = LATEST_RELEASE_URL
) {

    suspend fun check(installedVersion: String): AvailableUpdate? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(latestReleaseUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                if (conn.responseCode != 200) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                parseRelease(body, installedVersion)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    companion object {
        const val LATEST_RELEASE_URL = "https://api.github.com/repos/zFrai/App-Cocteles/releases/latest"

        /** Lee la respuesta de releases/latest y decide si hay que avisar. */
        fun parseRelease(json: String, installedVersion: String): AvailableUpdate? {
            val release = runCatching { JSONObject(json) }.getOrNull() ?: return null
            if (release.optBoolean("draft") || release.optBoolean("prerelease")) return null
            val tag = release.optString("tag_name")
            if (!AppVersion.isNewer(tag, installedVersion)) return null

            val assets = release.optJSONArray("assets")
            val apkUrl = (0 until (assets?.length() ?: 0))
                .mapNotNull { assets?.optJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                ?.optString("browser_download_url")
                ?.takeIf { it.startsWith("https://") }
            val pageUrl = release.optString("html_url").takeIf { it.startsWith("https://") }
            val url = apkUrl ?: pageUrl ?: return null
            return AvailableUpdate(tag, url)
        }
    }
}
