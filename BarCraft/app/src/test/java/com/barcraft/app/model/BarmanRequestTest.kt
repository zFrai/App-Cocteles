package com.barcraft.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarmanRequestTest {

    private val day = 24L * 60 * 60 * 1000

    @Test
    fun conLocalBastanLocalYContacto() {
        val form = BarmanRequestForm(local = "Bar Pepe", contact = "@pepe")
        assertTrue(BarmanRequestRules.errors(form, noticesRead = true).isEmpty())
    }

    @Test
    fun faltanLocalContactoYAvisos() {
        val errors = BarmanRequestRules.errors(BarmanRequestForm(local = "  ", contact = " "), noticesRead = false)
        assertEquals(listOf(BarmanFormError.LOCAL, BarmanFormError.CONTACT, BarmanFormError.NOTICES), errors)
    }

    @Test
    fun sinLocalPideTituloYFoto() {
        val form = BarmanRequestForm(noLocal = true, contact = "600 000 000")
        assertEquals(
            listOf(BarmanFormError.TITLE, BarmanFormError.TITLE_PHOTO),
            BarmanRequestRules.errors(form, noticesRead = true)
        )
        val ok = form.copy(title = "Curso de coctelería", hasTitlePhoto = true)
        assertTrue(BarmanRequestRules.errors(ok, noticesRead = true).isEmpty())
    }

    @Test
    fun sinLocalSeDescartaElLocalEscrito() {
        val f = BarmanRequestForm(local = "Bar", localAddress = "Madrid", noLocal = true).cleaned()
        assertEquals("", f.local)
        assertEquals("", f.localAddress)
    }

    @Test
    fun soloComensalesPiden() {
        assertTrue(BarmanRequestRules.canSubmit(Role.CLIENTE, null))
        assertFalse(BarmanRequestRules.canSubmit(Role.BARMAN, null))
        assertFalse(BarmanRequestRules.canSubmit(Role.ADMIN, null))
    }

    @Test
    fun pendienteNoSeRepite() {
        val pending = BarmanRequest(uid = "u", status = BarmanRequestStatus.PENDING)
        assertFalse(BarmanRequestRules.canSubmit(Role.CLIENTE, pending))
    }

    @Test
    fun rechazadaEsperaSeisMeses() {
        val reviewed = 1_000_000_000_000L
        val rejected = BarmanRequest(uid = "u", status = BarmanRequestStatus.REJECTED, reviewedAt = reviewed)
        assertEquals(reviewed + 180 * day, BarmanRequestRules.nextAllowedAt(rejected))
        assertFalse(BarmanRequestRules.canSubmit(Role.CLIENTE, rejected, now = reviewed + 179 * day))
        assertTrue(BarmanRequestRules.canSubmit(Role.CLIENTE, rejected, now = reviewed + 181 * day))
    }

    @Test
    fun soloRechazadaTieneEspera() {
        assertNull(BarmanRequestRules.nextAllowedAt(BarmanRequest(uid = "u", status = BarmanRequestStatus.PENDING)))
        assertNull(BarmanRequestRules.nextAllowedAt(null))
    }
}
