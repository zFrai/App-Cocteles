package com.barcraft.app.model

/**
 * Aviso que mandan las Cloud Functions por FCM (#115), ya leído de los datos del mensaje.
 * Los nombres de los campos deben coincidir con `BarCraft/functions/index.js`.
 */
sealed class PushPayload {
    data class Message(val roomId: String, val title: String, val preview: String) : PushPayload()
    data class Follow(val followerId: String, val name: String, val pending: Boolean) : PushPayload()
    data class Comment(val postId: String, val preview: String) : PushPayload()

    companion object {
        private const val MAX_TEXT = 200

        /** null si el mensaje no es de BarCraft o le falta algo (no se enseña nada raro). */
        fun parse(data: Map<String, String>): PushPayload? {
            fun id(key: String): String? =
                data[key]?.takeIf { it.isNotBlank() && it.length <= 128 && '/' !in it }
            fun text(key: String): String = data[key].orEmpty().take(MAX_TEXT)
            return when (data["kind"]) {
                "message" -> id("roomId")?.let { Message(it, text("title"), text("preview")) }
                "follow" -> id("followerId")?.let { Follow(it, text("name"), data["pending"] == "1") }
                "comment" -> id("postId")?.let { Comment(it, text("preview")) }
                else -> null
            }
        }
    }
}
