package com.elanticristo616.bibliotecaparticular

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.FileMagic
import com.foobnix.OpenerActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream

/**
 * Descarga REAL de Moby Dick con downloadBookDetailed (URL de Gutenberg +
 * respaldo de Archive.org) y apertura del lector de Librera por
 * OpenerActivity (ACTION_VIEW). Si el emulador no tiene internet el test se
 * SALTA (Assume) y hay que reportarlo como no corrido, nunca como éxito.
 * Si OpenerActivity no puede abrir el archivo muestra un error y se cierra:
 * que siga viva detrás del lector es la señal de que el lector se abrió.
 */
@RunWith(AndroidJUnit4::class)
class DownloadBookTest {

    @Test
    fun descargaRealDeMobyDickYAbreElLectorDeLibrera() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        Assume.assumeTrue(
            "El emulador no tiene internet: descarga real no corrida",
            ApiClient.isOnline(ctx)
        )
        val dest = File(File(ctx.cacheDir, "temp_test"), "moby.epub")
        val result = ApiClient.downloadBookDetailed(
            "https://www.gutenberg.org/ebooks/2701.epub.images",
            "epub", dest, "Moby Dick", "Melville, Herman", null
        ) {}
        assertTrue(
            "downloadBook no pudo bajar Moby Dick ni por Gutenberg ni por Archive.org. Detalle: ${result.detalle}",
            result.ok
        )
        assertTrue("El archivo descargado no existe", dest.exists())
        assertTrue("El ePub descargado es demasiado pequeño: ${dest.length()} bytes", dest.length() > 10 * 1024)
        val head = ByteArray(4)
        FileInputStream(dest).use { it.read(head) }
        assertTrue("El archivo descargado no es un ePub (sin bytes mágicos PK)", FileMagic.isEpub(head))

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.fromFile(dest), "application/epub+zip")
            setClass(ctx, OpenerActivity::class.java)
        }
        ActivityScenario.launch<OpenerActivity>(intent).use { scenario ->
            scenario.moveToState(Lifecycle.State.RESUMED)
            // Dar tiempo a que el lector de Librera se abra encima.
            Thread.sleep(10000)
            scenario.onActivity { activity ->
                assertFalse("OpenerActivity se cerró: el lector de Librera no pudo abrir el ePub", activity.isFinishing)
                assertFalse(activity.isDestroyed)
            }
        }
    }
}
