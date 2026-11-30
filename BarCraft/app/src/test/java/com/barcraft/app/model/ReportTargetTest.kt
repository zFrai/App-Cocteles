package com.barcraft.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReportTargetTest {

    @Test
    fun lasDenunciasAntiguasSonDeChat() {
        assertEquals(ReportTarget.MESSAGE, ReportTarget.from(null, messageId = "m1"))
        assertEquals(ReportTarget.USER, ReportTarget.from(null, messageId = ""))
    }

    @Test
    fun seLeeElTipoGuardado() {
        ReportTarget.entries.forEach { assertEquals(it, ReportTarget.from(it.id)) }
        assertEquals(ReportTarget.POST, ReportTarget.from("post", messageId = "m1"))
    }
}
