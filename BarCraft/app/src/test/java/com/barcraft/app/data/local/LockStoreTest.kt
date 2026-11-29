package com.barcraft.app.data.local

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Bloqueo con PIN y huella (#79). Corre en el PC con Robolectric: ./gradlew testDebugUnitTest */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LockStoreTest {

    private lateinit var store: LockStore
    private val ana = "uid-ana"
    private val luis = "uid-luis"

    @Before
    fun crear() {
        store = LockStore(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun sinPin_alEmpezar() {
        assertFalse(store.hasPin(ana))
        assertFalse(store.verifyPin(ana, "1234"))
    }

    @Test
    fun pinCorrecto_seAcepta_eIncorrecto_no() {
        store.setPin(ana, "4821")

        assertTrue(store.hasPin(ana))
        assertTrue(store.verifyPin(ana, "4821"))
        assertFalse(store.verifyPin(ana, "4822"))
        assertFalse(store.verifyPin(ana, ""))
        assertFalse(store.verifyPin(ana, "48210"))
    }

    @Test
    fun cambiarPin_elAnteriorDejaDeValer() {
        store.setPin(ana, "1111")
        store.setPin(ana, "2222")

        assertFalse(store.verifyPin(ana, "1111"))
        assertTrue(store.verifyPin(ana, "2222"))
    }

    @Test
    fun cadaCuentaTieneSuPin() {
        store.setPin(ana, "1111")
        store.setPin(luis, "2222")

        assertTrue(store.verifyPin(ana, "1111"))
        assertFalse(store.verifyPin(ana, "2222"))
        assertTrue(store.verifyPin(luis, "2222"))
    }

    @Test
    fun elPinNoSeGuardaEnClaro() {
        store.setPin(ana, "4821")
        val prefs = ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("barcraft_lock", android.content.Context.MODE_PRIVATE)
        assertFalse(prefs.all.values.any { it.toString().contains("4821") })
    }

    @Test
    fun tras30EntradasConHuella_sePideElPin() {
        store.setPin(ana, "4821")
        store.setBiometricEnabled(ana, true)

        repeat(LockStore.PIN_EVERY - 1) { store.onBiometricUnlock(ana) }
        assertEquals(29, store.biometricUnlocks(ana))
        assertFalse(store.pinRequiredNow(ana))

        store.onBiometricUnlock(ana)
        assertEquals(30, LockStore.PIN_EVERY)
        assertTrue(store.pinRequiredNow(ana))
    }

    @Test
    fun entrarConPin_reiniciaLaCuenta() {
        store.setPin(ana, "4821")
        repeat(LockStore.PIN_EVERY) { store.onBiometricUnlock(ana) }
        assertTrue(store.pinRequiredNow(ana))

        store.onPinUnlock(ana)

        assertEquals(0, store.biometricUnlocks(ana))
        assertFalse(store.pinRequiredNow(ana))
    }

    @Test
    fun borrarPin_dejaAlUsuarioSinPinNiHuella() {
        store.setPin(ana, "4821")
        store.setBiometricEnabled(ana, true)
        store.onBiometricUnlock(ana)

        store.clear(ana)

        assertFalse(store.hasPin(ana))
        assertFalse(store.verifyPin(ana, "4821"))
        assertFalse(store.isBiometricEnabled(ana))
        assertEquals(0, store.biometricUnlocks(ana))
    }

    @Test
    fun borrarPinDeUnaCuenta_noTocaLaOtra() {
        store.setPin(ana, "1111")
        store.setPin(luis, "2222")

        store.clear(ana)

        assertTrue(store.verifyPin(luis, "2222"))
    }
}
