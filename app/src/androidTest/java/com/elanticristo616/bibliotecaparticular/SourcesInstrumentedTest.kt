package com.elanticristo616.bibliotecaparticular

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.ArchiveSearch
import com.elanticristo616.bibliotecaparticular.data.BundledBooks
import com.elanticristo616.bibliotecaparticular.data.CoverLoader
import com.elanticristo616.bibliotecaparticular.data.FileMagic
import com.elanticristo616.bibliotecaparticular.data.StandardEbooks
import com.elanticristo616.bibliotecaparticular.data.Wikisource
import android.widget.ImageView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
     * Abre un ePub con el lector de Librera y verifica que quedó en primer
     * plano (ver ReaderLaunchHelper: OpenerActivity es un trampolín que se
     * cierra sola, no se puede esperar a que ella llegue a RESUMED).
     */
    private fun abreLectorTemporal(dest: File) {
        abreLectorYVerifica(ctx, dest)
    }

    @Test
    fun descargaRealDeMobyDickConRespaldoRobusto() {
        hasInternet()
        // La primaria está muerta (host inexistente): el test pasa solo si
        // el respaldo robusto de Archive.org (candidatos de Open Library,
        // metadata) logra bajar Moby Dick de verdad.
        val dest = File(File(ctx.cacheDir, "temp_test"), "moby.epub")
        val result = ApiClient.downloadBookDetailed(
            "https://example.invalid/moby.epub",
            "epub", dest, "Moby Dick", "Melville, Herman", null
        ) {}
        assertTrue(
            "downloadBook no pudo bajar Moby Dick con el respaldo de Archive.org. Detalle: ${result.detalle}",
            result.ok
        )
        // La primaria era un host inexistente: si ok, el respaldo tuvo que correr.
        assertEpubValido(dest)
        abreLectorTemporal(dest)
    }

    @Test
    fun standardEbooks_respaldoDescargaOrgulloYPrejuicio() {
        hasInternet()
        // Primaria muerta Y autor inventado (Open Library no devuelve
        // candidatos): solo Standard Ebooks puede salvarlo. Verificado en
        // vivo: el ePub de P&P en SE es de 831 KB.
        val dest = File(File(ctx.cacheDir, "temp_test"), "pp_se.epub")
        val result = ApiClient.downloadBookDetailed(
            "https://example.invalid/pride.epub",
            "epub", dest, "Pride and Prejudice", "Autor Inventado", null
        ) {}
        assertTrue(
            "El respaldo de Standard Ebooks no pudo bajar Orgullo y Prejuicio. Detalle: ${result.detalle}",
            result.ok
        )
        // La primaria era un host inexistente y el autor era inventado: si
        // ok, solo Standard Ebooks pudo salvarlo.
        assertEpubValido(dest)
    }

    @Test
    fun archiveSearch_buscaShakespeareYPaginaSinDuplicados() {
        hasInternet()
        // «moby dick» solo tiene 23 resultados en la pila pública: con
        // página de 24, la página 2 saldría vacía. «shakespeare» tiene
        // ~294, así que la página 2 sí trae libros.
        val p1 = ArchiveSearch.searchPage("shakespeare", 1)
        assertTrue("Archive.org no devolvió resultados para «shakespeare»", p1.books.isNotEmpty())
        assertTrue("La página 1 de Archive.org no trae Shakespeare",
            p1.books.any { it.title.contains("Shakespeare", ignoreCase = true) })
        val p2 = ArchiveSearch.searchPage("shakespeare", 2)
        assertTrue("La página 2 de Archive.org está vacía", p2.books.isNotEmpty())
        val k1 = p1.books.map { it.key }.toSet()
        val k2 = p2.books.map { it.key }.toSet()
        assertTrue("Las páginas 1 y 2 de Archive.org se repiten", k1.intersect(k2).isEmpty())
    }

    @Test
    fun openLibrary_paginaUnoYDosSinDuplicados() {
        hasInternet()
        val p1 = ApiClient.searchOpenLibraryPage("moby dick", 1)
        assertTrue("Open Library no devolvió resultados para «moby dick»", p1.books.isNotEmpty())
        val p2 = ApiClient.searchOpenLibraryPage("moby dick", 2)
        assertTrue("La página 2 de Open Library está vacía", p2.books.isNotEmpty())
        val k1 = p1.books.map { it.key }.toSet()
        val k2 = p2.books.map { it.key }.toSet()
        assertTrue("Las páginas 1 y 2 de Open Library se repiten", k1.intersect(k2).isEmpty())
        assertTrue("El total de Open Library es 0", p1.total > 0)
    }

    @Test
    fun openLibrary_portadaDeDonQuijoteCarga() {
        hasInternet()
        // Portada de Open Library (la de Don Quijote, cover_i verificado
        // en vivo): debe cargar el bitmap, no quedarse en letra.
        val cover = ApiClient.findOpenLibraryCover("Don Quijote de la Mancha", "Cervantes")
        assertNotNull("Open Library no devolvió portada para Don Quijote", cover)
        val latch = java.util.concurrent.CountDownLatch(1)
        val cargada = java.util.concurrent.atomic.AtomicBoolean(false)
        val view = ImageView(ctx)
        CoverLoader.load(ctx.cacheDir, cover, view, 0xFF1565C0.toInt(),
            "Don Quijote de la Mancha", "Cervantes") { ok ->
            cargada.set(ok)
            latch.countDown()
        }
        assertTrue("La portada de Open Library no cargó en 60 s", latch.await(60, java.util.concurrent.TimeUnit.SECONDS))
        assertTrue("CoverLoader reportó que la portada no cargó", cargada.get())
        assertNotNull("El ImageView no tiene bitmap", view.drawable)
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
        // downloadBookDetailed ya reintenta la primaria y da 180 s a
        // ws-export (genera el ePub al momento); el detalle dice por qué
        // falló si vuelve a fallar.
        val result = ApiClient.downloadBookDetailed(
            cuento.epubUrl!!, "epub", dest, cuento.title, cuento.author
        ) {}
        assertTrue("No se pudo descargar el ePub de Wikisource (ws-export). Detalle: ${result.detalle}", result.ok)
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
