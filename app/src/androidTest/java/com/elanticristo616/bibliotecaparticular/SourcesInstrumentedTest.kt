package com.elanticristo616.bibliotecaparticular

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.BundledBooks
import com.elanticristo616.bibliotecaparticular.data.FileMagic
import com.elanticristo616.bibliotecaparticular.data.StandardEbooks
import com.elanticristo616.bibliotecaparticular.data.Wikisource
import com.foobnix.OpenerActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream

/**
 * Tests instrumentados de las fuentes nuevas y del respaldo robusto.
 * Si el emulador no tiene internet el test de red se SALTA (Assume) y hay
 * que reportarlo como no corrido, nunca como éxito.
 */
@RunWith(AndroidJUnit4::class)
class SourcesInstrumentedTest {

    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun hasInternet(): Boolean {
        Assume.assumeTrue(
            "El emulador no tiene internet: test de red no corrido",
            ApiClient.isOnline(ctx)
        )
        return true
    }

    private fun assertEpubValido(file: File, minBytes: Long = 10 * 1024) {
        assertTrue("El archivo descargado no existe: ${file.absolutePath}", file.exists())
        assertTrue("El ePub es demasiado pequeño: ${file.length()} bytes", file.length() > minBytes)
        val head = ByteArray(4)
        FileInputStream(file).use { it.read(head) }
        assertTrue("El archivo no es un ePub (sin bytes mágicos PK)", FileMagic.isEpub(head))
    }

    /**
     * Abre un ePub con el lector de Librera por OpenerActivity (ACTION_VIEW).
     * Si no se puede abrir, OpenerActivity muestra un error y se cierra; si
     * se abre, queda viva detrás del lector.
     */
    private fun abreLectorTemporal(dest: File) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.fromFile(dest), "application/epub+zip")
            setClass(ctx, OpenerActivity::class.java)
        }
        ActivityScenario.launch<OpenerActivity>(intent).use { scenario ->
            scenario.moveToState(Lifecycle.State.RESUMED)
            Thread.sleep(10000)
            scenario.onActivity { activity ->
                assertFalse("OpenerActivity se cerró: el lector de Librera no pudo abrir el ePub", activity.isFinishing)
                assertFalse(activity.isDestroyed)
            }
        }
    }

    @Test
    fun descargaRealDeMobyDickConRespaldoRobusto() {
        hasInternet()
        // La primaria (Gutenberg) está en 503: el test pasa solo si el
        // respaldo robusto de Archive.org (hasta 5 candidatos, metadata)
        // logra bajar Moby Dick de verdad.
        val dest = File(File(ctx.cacheDir, "temp_test"), "moby.epub")
        val result = ApiClient.downloadBookDetailed(
            "https://www.gutenberg.org/ebooks/2701.epub.images",
            "epub", dest, "Moby Dick", "Melville, Herman", null
        ) {}
        assertTrue(
            "downloadBook no pudo bajar Moby Dick ni por Gutenberg ni por Archive.org. Detalle: ${result.detalle}",
            result.ok
        )
        assertEpubValido(dest)
        abreLectorTemporal(dest)
    }

    @Test
    fun standardEbooks_buscaYDescargaMobyDick() {
        hasInternet()
        val results = StandardEbooks.search("moby dick")
        assertTrue("Standard Ebooks no devolvió resultados para «moby dick»", results.isNotEmpty())
        val moby = results.firstOrNull { it.title.contains("Moby", ignoreCase = true) }
            ?: results[0]
        assertTrue("El resultado no trae URL de ePub", !moby.epubUrl.isNullOrBlank())
        val dest = File(File(ctx.cacheDir, "temp_test"), "moby_se.epub")
        val ok = ApiClient.downloadBook(moby.epubUrl!!, "epub", dest, moby.title, moby.author) {}
        assertTrue("No se pudo descargar el ePub de Standard Ebooks", ok)
        assertEpubValido(dest)
    }

    @Test
    fun wikisource_buscaYDescargaCuentoEnEspanol() {
        hasInternet()
        val results = Wikisource.searchLang("El monte de las ánimas", "es")
        assertTrue("Wikisource no devolvió resultados", results.isNotEmpty())
        val cuento = results.firstOrNull { it.title.contains("monte", ignoreCase = true) }
            ?: results[0]
        assertTrue("El resultado no trae URL de ePub", !cuento.epubUrl.isNullOrBlank())
        val dest = File(File(ctx.cacheDir, "temp_test"), "monte.epub")
        val ok = ApiClient.downloadBook(cuento.epubUrl!!, "epub", dest, cuento.title, cuento.author) {}
        assertTrue("No se pudo descargar el ePub de Wikisource (ws-export)", ok)
        assertEpubValido(dest)
    }

    @Test
    fun packSinInternet_manifiestoYPrimerLibroAbreElLector() {
        // Sin red: los libros del pack viven en assets y se leen desde ahí.
        val manifest = BundledBooks.manifest(ctx)
        assertTrue("El manifiesto del pack está vacío", manifest.isNotEmpty())
        assertTrue("El pack debe traer al menos 25 libros", manifest.size >= 25)
        // Todos los assets existen y son ePubs reales.
        val assets = ctx.assets
        for (b in manifest) {
            assets.open(b.assetPath).use { input ->
                val head = ByteArray(4)
                val n = input.read(head)
                assertTrue("El asset ${b.assetPath} no es un ePub", n >= 4 && FileMagic.isEpub(head))
            }
        }
        // El primer libro se copia a caché y abre el lector sin internet.
        val first = manifest[0]
        val dest = File(File(ctx.cacheDir, "temp_test"), "pack_${first.slug}.epub")
        assertTrue(
            "No se pudo copiar el asset ${first.assetPath}",
            BundledBooks.copyAsset(ctx, first.assetPath, dest)
        )
        assertEpubValido(dest)
        abreLectorTemporal(dest)
    }
}
