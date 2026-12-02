package com.barcraft.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comparación de la etiqueta de GitHub (vX.Y.Z) con el versionName instalado. */
class AppVersionTest {

    @Test fun leeEtiquetas() {
        assertEquals("1.4.0", AppVersion.parse("v1.4.0").toString())
        assertEquals("2.0.1", AppVersion.parse("V2.0.1-beta").toString())
        assertEquals("1.4", AppVersion.parse(" 1.4 ").toString())
        assertNull(AppVersion.parse("version-final"))
        assertNull(AppVersion.parse("v1..2"))
        assertNull(AppVersion.parse(""))
        assertNull(AppVersion.parse(null))
    }

    @Test fun avisaSoloSiEsMayor() {
        assertTrue(AppVersion.isNewer("v1.4.0", "1.3.0"))
        assertTrue(AppVersion.isNewer("v1.3.1", "1.3.0"))
        assertTrue(AppVersion.isNewer("v1.10.0", "1.9.9"))
        assertTrue(AppVersion.isNewer("v2", "1.9.9"))
        assertFalse(AppVersion.isNewer("v1.3.0", "1.3.0"))
        assertFalse(AppVersion.isNewer("v1.3", "1.3.0"))
        assertFalse(AppVersion.isNewer("v1.2.9", "1.3.0"))
    }

    @Test fun etiquetaRaraNoAvisa() {
        assertFalse(AppVersion.isNewer("latest", "1.3.0"))
        assertFalse(AppVersion.isNewer("v1.4.0", "desconocida"))
    }
}
