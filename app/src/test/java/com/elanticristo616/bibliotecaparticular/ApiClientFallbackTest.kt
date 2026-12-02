package com.elanticristo616.bibliotecaparticular

import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.FileMagic
import com.elanticristo616.bibliotecaparticular.data.OpenLibraryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiClientFallbackTest {

    @Test fun epubMagic_empiezaConPK() {
        assertTrue(FileMagic.isEpub(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14)))
        assertFalse(FileMagic.isEpub("<html>".toByteArray()))
        assertFalse(FileMagic.isEpub(byteArrayOf()))
    }

    @Test fun pdfMagic_empiezaConPorcentajePDF() {
        assertTrue(FileMagic.isPdf("%PDF-1.7".toByteArray()))
        assertFalse(FileMagic.isPdf(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))
        assertFalse(FileMagic.isPdf("hola".toByteArray()))
    }

    @Test fun urlsDeArchiveOrg_seConstruyenBien() {
        assertEquals(
            "https://archive.org/download/machiavelli00machuoft/machiavelli00machuoft.epub",
            ApiClient.archiveEpubUrl("machiavelli00machuoft")
        )
        assertEquals(
            "https://archive.org/download/machiavelli00machuoft/machiavelli00machuoft.pdf",
            ApiClient.archivePdfUrl("machiavelli00machuoft")
        )
    }

    @Test fun firstPublicArchiveId_tomaElPrimeroPublico() {
        val json = """
            {"docs":[
            {"ebook_access":"no_ebook","ia":["sinacceso00xxx"]},
            {"ebook_access":"public","ia":["machiavelli00machuoft"]},
            {"ebook_access":"public","ia":["otro00yyy"]}]}
        """.trimIndent()
        assertEquals("machiavelli00machuoft", OpenLibraryParser.firstPublicArchiveId(json))
    }

    @Test fun firstPublicArchiveId_sinPublico_devuelveNull() {
        val json = """{"docs":[{"ebook_access":"borrowable","ia":["algo00xxx"]}]}"""
        assertNull(OpenLibraryParser.firstPublicArchiveId(json))
        assertNull(OpenLibraryParser.firstPublicArchiveId("no es json"))
        assertNull(OpenLibraryParser.firstPublicArchiveId("""{"docs":[]}"""))
    }

    @Test fun parseFirstCover_devuelveLaPortada() {
        val json = """{"docs":[{"cover_i":13478610,"title":"Don Quijote"}]}"""
        assertEquals(
            "https://covers.openlibrary.org/b/id/13478610-M.jpg",
            OpenLibraryParser.parseFirstCover(json)
        )
        assertNull(OpenLibraryParser.parseFirstCover("""{"docs":[{"title":"Sin portada"}]}"""))
        assertNull(OpenLibraryParser.parseFirstCover("no es json"))
    }

    @Test fun tryStandardEbooksFallback_sinResultados_devuelveNull() {
        val log = StringBuilder()
        val dest = java.io.File.createTempFile("se-vacio", ".epub")
        val intento = ApiClient.tryStandardEbooksFallback(
            "Libro que no existe", "epub", dest, {}, log
        ) { emptyList() }
        assertNull(intento)
        assertTrue(log.contains("Standard Ebooks"))
    }

    @Test fun tryStandardEbooksFallback_pdfSeSalta() {
        val log = StringBuilder()
        val dest = java.io.File.createTempFile("se-pdf", ".pdf")
        val intento = ApiClient.tryStandardEbooksFallback(
            "Pride and Prejudice", "pdf", dest, {}, log
        ) { listOf(seBook()) }
        assertNull(intento)
    }

    @Test fun tryStandardEbooksFallback_urlFalsa_devuelveIntentoNoOk() {
        val log = StringBuilder()
        val dest = java.io.File.createTempFile("se-mala", ".epub")
        val intento = ApiClient.tryStandardEbooksFallback(
            "Pride and Prejudice", "epub", dest, {}, log
        ) { listOf(seBook("http://127.0.0.1:1/no-existe.epub")) }
        assertNotNull(intento)
        assertFalse(intento!!.ok)
        assertTrue(log.contains("Standard Ebooks"))
    }

    @Test fun pickStandardEbooksResult_coincidenciaExactaPrimero() {
        val results = listOf(
            seBook("https://x/otro.epub", "Pride and Prejudice: A Novel"),
            seBook("https://x/pp.epub", "Pride and Prejudice")
        )
        assertEquals("https://x/pp.epub", ApiClient.pickStandardEbooksResult(results, "Pride and Prejudice")?.epubUrl)
    }

    @Test fun pickStandardEbooksResult_sinCoincidencia_devuelveNull() {
        val results = listOf(seBook("https://x/otro.epub", "Moby Dick"))
        assertNull(ApiClient.pickStandardEbooksResult(results, "Pride and Prejudice"))
        assertNull(ApiClient.pickStandardEbooksResult(emptyList(), "Pride and Prejudice"))
    }

    private fun seBook(url: String = "https://x/pp.epub", title: String = "Pride and Prejudice") =
        com.elanticristo616.bibliotecaparticular.data.Book(
            key = "se-jane-austen-pride-and-prejudice", source = "standardebooks",
            title = title, author = "Jane Austen", summary = "", coverUrl = null,
            epubUrl = url, pdfUrl = null, openLibraryUrl = null, hasFreeFullText = true
        )
}
