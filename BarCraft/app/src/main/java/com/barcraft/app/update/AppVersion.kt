package com.barcraft.app.update

/**
 * Versión "X.Y.Z" de la app o de una release de GitHub (etiqueta "vX.Y.Z").
 * Se comparan número a número: 1.10.0 es mayor que 1.9.3.
 */
data class AppVersion(private val parts: List<Int>) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        val size = maxOf(parts.size, other.parts.size)
        for (i in 0 until size) {
            val diff = parts.getOrElse(i) { 0 }.compareTo(other.parts.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    override fun toString(): String = parts.joinToString(".")

    companion object {
        /**
         * Lee "v1.4.0", "1.4", "V2.0.1-beta" o "1.4.0+5". Devuelve null si no es una versión
         * (p. ej. una etiqueta mal escrita): en ese caso no se avisa de nada.
         */
        fun parse(text: String?): AppVersion? {
            val clean = text?.trim()?.removePrefix("v")?.removePrefix("V")
                ?.substringBefore('-')?.substringBefore('+')
                ?: return null
            if (clean.isEmpty()) return null
            val parts = clean.split('.').map { it.toIntOrNull()?.takeIf { n -> n >= 0 } ?: return null }
            return AppVersion(parts)
        }

        /** true si la etiqueta de la release es una versión mayor que la instalada. */
        fun isNewer(releaseTag: String?, installed: String?): Boolean {
            val release = parse(releaseTag) ?: return false
            val current = parse(installed) ?: return false
            return release > current
        }
    }
}
