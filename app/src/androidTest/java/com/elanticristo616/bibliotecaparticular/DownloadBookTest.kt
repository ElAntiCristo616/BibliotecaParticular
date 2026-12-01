package com.elanticristo616.bibliotecaparticular

import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.FileMagic
import com.elanticristo616.bibliotecaparticular.ui.EpubReaderActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream

/**
 * Descarga REAL de The Prince con downloadBook (URL de Gutenberg + respaldo
 * de Archive.org) y apertura del lector con la ruta temporal. Si el
 * emulador no tiene internet el test se SALTA (Assume) y hay que reportarlo
 * como no corrido, nunca como éxito.
 */
@RunWith(AndroidJUnit4::class)
class DownloadBookTest {

    @Test
    fun descargaRealDeThePrinceYAbreElLectorTemporal() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        Assume.assumeTrue(
            "El emulador no tiene internet: descarga real no corrida",
            ApiClient.isOnline(ctx)
        )
        val dest = File(File(ctx.cacheDir, "temp_test"), "prince.epub")
        val ok = ApiClient.downloadBook(
            "https://www.gutenberg.org/ebooks/11.epub.images",
            "epub", dest, "The Prince", "Machiavelli, Niccolò"
        ) {}
        assertTrue("downloadBook no pudo bajar The Prince ni por Gutenberg ni por Archive.org", ok)
        assertTrue("El archivo descargado no existe", dest.exists())
        assertTrue("El ePub descargado es demasiado pequeño: ${dest.length()} bytes", dest.length() > 10 * 1024)
        val head = ByteArray(4)
        FileInputStream(dest).use { it.read(head) }
        assertTrue("El archivo descargado no es un ePub (sin bytes mágicos PK)", FileMagic.isEpub(head))

        val intent = Intent(ctx, EpubReaderActivity::class.java).apply {
            putExtra("book_key", "test-prince")
            putExtra("book_temp_path", dest.absolutePath)
        }
        ActivityScenario.launch<EpubReaderActivity>(intent).use { scenario ->
            scenario.moveToState(Lifecycle.State.RESUMED)
            // Dar tiempo a extraer el zip y mostrar el primer capítulo.
            Thread.sleep(5000)
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
                assertFalse(activity.isDestroyed)
            }
        }
    }
}
