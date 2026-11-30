package com.barcraft.app.model

/** Estado de una solicitud para ser Barman (#125). Se guarda como texto en `status`. */
enum class BarmanRequestStatus(val id: String) {
    PENDING("pending"),
    ACCEPTED("accepted"),
    REJECTED("rejected");

    companion object {
        fun from(id: String?): BarmanRequestStatus = entries.firstOrNull { it.id == id } ?: PENDING
    }
}

/**
 * Solicitud "Soy barman" (`barmanRequests/{uid}`, una por persona). La revisa un Admin.
 * El contacto, el título y la foto del título son privados: solo los ven su dueño y los Admins.
 */
data class BarmanRequest(
    val uid: String,
    val name: String = "",
    /** Nombre del local donde trabaja. */
    val local: String = "",
    /** Dirección o ciudad del local. */
    val localAddress: String = "",
    /** "No trabajo en un local": entonces son obligatorios el título y su foto. */
    val noLocal: Boolean = false,
    /** Teléfono, email o red social donde el Admin pueda confirmarlo. */
    val contact: String = "",
    /** Nombre del curso o título. */
    val title: String = "",
    /** Foto del título (archivo privado de `media/`). Se borra al resolver la solicitud. */
    val titlePhotoId: String = "",
    /** Redes sociales, en texto libre. */
    val links: String = "",
    val status: BarmanRequestStatus = BarmanRequestStatus.PENDING,
    /** Motivo del rechazo (opcional). */
    val reason: String = "",
    val createdAt: Long = 0L,
    /** 0 mientras está pendiente. */
    val reviewedAt: Long = 0L,
    val reviewedBy: String = ""
) {
    /** Texto del local: "Bar Pepe · Madrid". */
    val localLabel: String get() = listOf(local, localAddress).filter { it.isNotBlank() }.joinToString(" · ")
}

/** Lo que la persona escribe en el formulario. */
data class BarmanRequestForm(
    val local: String = "",
    val localAddress: String = "",
    val noLocal: Boolean = false,
    val contact: String = "",
    val title: String = "",
    val links: String = "",
    val hasTitlePhoto: Boolean = false
) {
    /** Recorta espacios y longitudes. Sin local se descarta lo escrito en local. */
    fun cleaned(): BarmanRequestForm = copy(
        local = if (noLocal) "" else local.trim().take(BarmanRequestRules.MAX_FIELD),
        localAddress = if (noLocal) "" else localAddress.trim().take(BarmanRequestRules.MAX_FIELD),
        contact = contact.trim().take(BarmanRequestRules.MAX_FIELD),
        title = title.trim().take(BarmanRequestRules.MAX_FIELD),
        links = links.trim().take(BarmanRequestRules.MAX_LINKS)
    )
}

/** Campos que faltan en el formulario. */
enum class BarmanFormError { LOCAL, CONTACT, TITLE, TITLE_PHOTO, NOTICES }

/** Reglas de la solicitud. Deben coincidir con `barmanRequests` en firestore.rules. */
object BarmanRequestRules {
    /** Espera tras un rechazo: unos 6 meses. */
    const val WAIT_DAYS = 180
    const val MAX_FIELD = 200
    const val MAX_LINKS = 300
    const val MAX_REASON = 500
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun errors(form: BarmanRequestForm, noticesRead: Boolean): List<BarmanFormError> {
        val f = form.cleaned()
        return buildList {
            if (!f.noLocal && f.local.isBlank()) add(BarmanFormError.LOCAL)
            if (f.contact.isBlank()) add(BarmanFormError.CONTACT)
            if (f.noLocal && f.title.isBlank()) add(BarmanFormError.TITLE)
            if (f.noLocal && !f.hasTitlePhoto) add(BarmanFormError.TITLE_PHOTO)
            if (!noticesRead) add(BarmanFormError.NOTICES)
        }
    }

    /** A partir de cuándo se puede volver a pedir (solo si se rechazó). */
    fun nextAllowedAt(request: BarmanRequest?): Long? =
        request?.takeIf { it.status == BarmanRequestStatus.REJECTED && it.reviewedAt > 0 }
            ?.let { it.reviewedAt + WAIT_DAYS * DAY_MS }

    /**
     * ¿Puede enviar una solicitud? Solo los Comensales con cuenta, sin otra pendiente y, si se la
     * rechazaron, pasados [WAIT_DAYS] días.
     */
    fun canSubmit(role: Role, request: BarmanRequest?, now: Long = System.currentTimeMillis()): Boolean {
        if (role != Role.CLIENTE) return false
        return when (request?.status) {
            null, BarmanRequestStatus.ACCEPTED -> true
            BarmanRequestStatus.PENDING -> false
            BarmanRequestStatus.REJECTED -> {
                val next = nextAllowedAt(request) ?: return false
                now > next
            }
        }
    }
}
