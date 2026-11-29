package com.barcraft.app.utils

import android.net.Uri
import com.barcraft.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Convierte lo que el usuario pega o comparte en la URL directa de una imagen.
 *
 * - Saca la primera URL de un texto ("Mira esto https://…").
 * - Cambia `http://` por `https://` (Android bloquea las conexiones sin cifrar).
 * - Enlaces de Google Imágenes (`/imgres?imgurl=…`): usa la imagen original.
 * - Si la URL es una página web, busca su imagen de vista previa (`og:image` o `twitter:image`).
 */
object ImageUrlResolver {

    /** User-Agent con nombre de la app: algunos servidores rechazan las peticiones sin él. */
    val USER_AGENT = "BarCraft/${BuildConfig.VERSION_NAME} (Android)"

    private val urlInText = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val metaTag = Regex("""<meta\s[^>]*>""", RegexOption.IGNORE_CASE)
    private val imageProps = listOf("og:image:secure_url", "og:image", "og:image:url", "twitter:image", "twitter:image:src")
    private const val MAX_HTML_BYTES = 512 * 1024

    /** Primera URL http(s) de un texto, ya normalizada, o null si no hay ninguna. */
    fun extractUrl(text: String): String? =
        urlInText.find(text.trim())?.value?.trimEnd('.', ',', ')', ']', '!', '?')?.let(::normalize)

    private fun normalize(url: String): String {
        var u = url
        if (u.startsWith("http://", ignoreCase = true)) u = "https://" + u.substring(7)
        else if (u.startsWith("https://", ignoreCase = true)) u = "https://" + u.substring(8)
        // Google Imágenes: la imagen real va en el parámetro imgurl.
        val parsed = Uri.parse(u)
        if (parsed.host.orEmpty().contains("google.") && parsed.path.orEmpty().startsWith("/imgres")) {
            parsed.getQueryParameter("imgurl")?.takeIf { it.startsWith("http") }?.let { return normalize(it) }
        }
        return u
    }

    /**
     * Devuelve la URL de la imagen, o null si en esa dirección no hay ninguna.
     * Sin conexión devuelve la URL tal cual: Coil lo volverá a intentar al mostrarla.
     */
    suspend fun resolve(text: String): String? = withContext(Dispatchers.IO) {
        val url = extractUrl(text) ?: return@withContext null
        val conn = runCatching { open(url) }.getOrElse { return@withContext url }
        try {
            val type = conn.contentType.orEmpty().lowercase()
            when {
                conn.responseCode == 404 || conn.responseCode == 410 -> null
                conn.responseCode !in 200..299 -> url
                type.startsWith("image/") -> conn.url.toString()
                type.contains("html") -> findPreviewImage(conn)
                else -> url
            }
        } catch (e: Exception) {
            url
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "image/*,text/html;q=0.9,*/*;q=0.5")
            connect()
        }

    private fun findPreviewImage(conn: HttpURLConnection): String? {
        val bytes = conn.inputStream.use { input ->
            val buf = ByteArray(MAX_HTML_BYTES)
            var total = 0
            while (total < buf.size) {
                val n = input.read(buf, total, buf.size - total)
                if (n < 0) break
                total += n
            }
            buf.copyOf(total)
        }
        val html = String(bytes, Charsets.UTF_8)
        val found = metaTag.findAll(html).mapNotNull { tag ->
            val t = tag.value
            val prop = attr(t, "property") ?: attr(t, "name") ?: return@mapNotNull null
            val content = attr(t, "content") ?: return@mapNotNull null
            prop.lowercase() to content
        }.toList()
        val image = imageProps.firstNotNullOfOrNull { p -> found.firstOrNull { it.first == p }?.second }
            ?.replace("&amp;", "&")
            ?: return null
        // Puede ser relativa a la página.
        val absolute = runCatching { URL(conn.url, image).toString() }.getOrNull() ?: return null
        return normalize(absolute)
    }

    private fun attr(tag: String, name: String): String? =
        Regex("""\b$name\s*=\s*("([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE).find(tag)
            ?.let { m -> m.groupValues[2].ifEmpty { m.groupValues[3] } }
}
