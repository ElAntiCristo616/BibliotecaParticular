package com.elanticristo616.bibliotecaparticular

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.FileMagic
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream

/**
 * Descarga REAL de Moby Dick con downloadBookDetailed (primaria de
 * Archive.org con su identificador conocido + apertura del lector de
 * Librera por OpenerActivity (ACTION_VIEW). Verificado en vivo: el id
 * mobydickorwhitew0000herm_z0g0 tiene .epub real de 9 MB. Si el emulador
 * no tiene internet el test se SALTA (Assume) y hay que reportarlo como
 * no corrido, nunca como éxito. Que el lector (VerticalViewActivity)
 * quede en primer plano es la señal de que el ePub se abrió
 * (ver ReaderLaunchHelper).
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
            "https://archive.org/download/mobydickorwhitew0000herm_z0g0/mobydickorwhitew0000herm_z0g0.epub",
            "epub", dest, "Moby Dick", "Melville, Herman", null,
            "mobydickorwhitew0000herm_z0g0"
        ) {}
        assertTrue(
            "downloadBook no pudo bajar Moby Dick ni por Archive.org ni por sus respaldos. Detalle: ${result.detalle}",
            result.ok
        )
        assertTrue("El archivo descargado no existe", dest.exists())
        assertTrue("El ePub descargado es demasiado pequeño: ${dest.length()} bytes", dest.length() > 10 * 1024)
        val head = ByteArray(4)
        FileInputStream(dest).use { it.read(head) }
        assertTrue("El archivo descargado no es un ePub (sin bytes mágicos PK)", FileMagic.isEpub(head))

        // OpenerActivity es un trampolín que se cierra sola al abrir el
        // lector (ver ReaderLaunchHelper): se verifica que el lector
        // (VerticalViewActivity) quedó en primer plano.
        abreLectorYVerifica(ctx, dest)
    }
}
