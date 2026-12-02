package com.barcraft.app.update

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Lectura de GitHub releases/latest. org.json necesita Robolectric en las pruebas. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class UpdateCheckerTest {

    private fun release(tag: String, assets: String = APK_ASSET, prerelease: Boolean = false) = """
        {"tag_name":"$tag","html_url":"https://github.com/zFrai/App-Cocteles/releases/tag/$tag",
         "draft":false,"prerelease":$prerelease,"assets":[$assets]}
    """.trimIndent()

    @Test fun versionNuevaConApk() {
        assertEquals(
            AvailableUpdate("v1.4.0", "https://github.com/zFrai/App-Cocteles/releases/download/v1.4.0/app-release.apk"),
            UpdateChecker.parseRelease(release("v1.4.0", APK_ASSET.replace("v1.3.1", "v1.4.0")), "1.3.0")
        )
    }

    @Test fun sinApkAbreLaPaginaDeLaRelease() {
        assertEquals(
            "https://github.com/zFrai/App-Cocteles/releases/tag/v1.4.0",
            UpdateChecker.parseRelease(release("v1.4.0", assets = ""), "1.3.0")?.downloadUrl
        )
    }

    @Test fun mismaVersionOAnteriorNoAvisa() {
        assertNull(UpdateChecker.parseRelease(release("v1.3.0"), "1.3.0"))
        assertNull(UpdateChecker.parseRelease(release("v1.2.0"), "1.3.0"))
    }

    @Test fun prereleaseNoAvisa() {
        assertNull(UpdateChecker.parseRelease(release("v2.0.0", prerelease = true), "1.3.0"))
    }

    @Test fun respuestaRaraNoAvisa() {
        assertNull(UpdateChecker.parseRelease("<html>rate limit</html>", "1.3.0"))
        assertNull(UpdateChecker.parseRelease("{}", "1.3.0"))
    }

    @Test fun sinRedDevuelveNull() = runTest {
        // Puerto cerrado en local: la conexión falla al momento y no debe lanzar nada.
        assertNull(UpdateChecker("http://127.0.0.1:1/releases/latest").check("1.3.0"))
    }

    private companion object {
        const val APK_ASSET = """{"name":"app-release.apk","browser_download_url":"https://github.com/zFrai/App-Cocteles/releases/download/v1.3.1/app-release.apk"}"""
    }
}
