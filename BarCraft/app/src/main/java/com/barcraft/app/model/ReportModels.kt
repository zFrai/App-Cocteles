package com.barcraft.app.model

import androidx.annotation.StringRes
import com.barcraft.app.R
import com.barcraft.app.utils.Txt

/** Motivo de una denuncia. Se guarda como texto en Firestore (campo `reason`). */
enum class ReportReason(val id: String, @StringRes val labelRes: Int) {
    SPAM("spam", R.string.report_reason_spam),
    HARASSMENT("harassment", R.string.report_reason_harassment),
    INAPPROPRIATE("inappropriate", R.string.report_reason_inappropriate),
    IMPERSONATION("impersonation", R.string.report_reason_impersonation),
    OTHER("other", R.string.report_reason_other);

    /** Nombre visible (sale de strings.xml). */
    val label: String get() = Txt.get(labelRes)

    companion object {
        fun from(id: String?): ReportReason = entries.firstOrNull { it.id == id } ?: OTHER
    }
}

enum class ReportStatus(val id: String) {
    OPEN("open"), RESOLVED("resolved"), DISMISSED("dismissed");

    companion object {
        fun from(id: String?): ReportStatus = entries.firstOrNull { it.id == id } ?: OPEN
    }
}

/** Qué se denuncia (#116). Se guarda como texto en `targetType`. */
enum class ReportTarget(val id: String, @StringRes val labelRes: Int) {
    USER("user", R.string.report_target_user),
    MESSAGE("message", R.string.report_target_message),
    POST("post", R.string.report_target_post),
    COMMENT("comment", R.string.report_target_comment),
    RECIPE("recipe", R.string.report_target_recipe);

    companion object {
        /** Las denuncias de antes de #116 no tienen tipo: eran de un chat (mensaje o persona). */
        fun from(id: String?, messageId: String = ""): ReportTarget =
            entries.firstOrNull { it.id == id } ?: if (messageId.isNotBlank()) MESSAGE else USER
    }
}

/**
 * Lo que se va a denunciar: quién es el autor y cómo encontrarlo.
 * [postId] solo para comentarios; [roomId] solo para mensajes o personas denunciadas desde un chat.
 */
data class ReportSubject(
    val target: ReportTarget,
    val targetId: String,
    val reportedId: String,
    val reportedName: String,
    val roomId: String = "",
    val postId: String = "",
    /** Copia del texto denunciado, por si su autor lo borra. */
    val preview: String = ""
)

/**
 * Denuncia (`reports/{id}`): de una persona, un mensaje de chat, una publicación, un comentario
 * o una receta compartida (#116). Solo la ve el Admin, en la pestaña "Denuncias" de su panel.
 */
data class Report(
    val id: String,
    val reporterId: String,
    val reporterName: String,
    val reportedId: String,
    val reportedName: String,
    val roomId: String,
    val reason: ReportReason,
    val details: String = "",
    /** Mensaje concreto denunciado (opcional). Se guarda una copia por si el autor lo borra. */
    val messageId: String = "",
    val messageText: String = "",
    val status: ReportStatus = ReportStatus.OPEN,
    val createdAt: Long = 0L,
    val target: ReportTarget = ReportTarget.from(null, messageId),
    /** Id de lo denunciado (persona, mensaje, publicación, comentario o receta). */
    val targetId: String = "",
    /** Publicación del comentario denunciado. */
    val postId: String = ""
)
