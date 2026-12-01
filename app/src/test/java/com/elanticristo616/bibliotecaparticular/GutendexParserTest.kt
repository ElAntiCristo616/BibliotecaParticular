package com.elanticristo616.bibliotecaparticular

import com.elanticristo616.bibliotecaparticular.data.GutendexParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GutendexParserTest {
    private val searchJson = """
        {"count":1,"results":[{"id":2000,"title":"Don Quijote",
        "authors":[{"name":"Cervantes Saavedra, Miguel de","birth_year":1547,"death_year":1616}],
        "summaries":["Novela de caballerías."],
        "formats":{"application/epub+zip":"https://www.gutenberg.org/ebooks/2000.epub.images",
        "application/pdf":"https://www.gutenberg.org/files/2000/2000-pdf.pdf",
        "text/html":"https://www.gutenberg.org/ebooks/2000.html.images"}}]}
    """.trimIndent()

    private val singleJson = """
        {"id":1342,"title":"Pride and Prejudice",
        "authors":[{"name":"Austen, Jane"}],
        "summaries":[],
        "formats":{"application/epub+zip":"https://www.gutenberg.org/ebooks/1342.epub.images"}}
    """.trimIndent()

    @Test fun search_parsesBookWithEpubAndPdf() {
        val books = GutendexParser.parseSearch(searchJson)
        assertEquals(1, books.size)
        val b = books[0]
        assertEquals("gutenberg-2000", b.key)
        assertEquals("Don Quijote", b.title)
        assertEquals("Cervantes Saavedra, Miguel de", b.author)
        assertEquals("https://www.gutenberg.org/ebooks/2000.epub.images", b.epubUrl)
        assertEquals("https://www.gutenberg.org/files/2000/2000-pdf.pdf", b.pdfUrl)
        assertEquals("https://www.gutenberg.org/cache/epub/2000/pg2000.cover.medium.jpg", b.coverUrl)
        assertTrue(b.hasFreeFullText)
        assertTrue(b.summary.contains("caballer"))
    }

    @Test fun single_parsesBookWithoutPdf() {
        val b = GutendexParser.parseSingle(singleJson)!!
        assertEquals("gutenberg-1342", b.key)
        assertEquals("Pride and Prejudice", b.title)
        assertEquals("Austen, Jane", b.author)
        assertTrue(b.hasEpub)
        assertNull(b.pdfUrl)
    }

    @Test fun emptyResults_returnsEmptyList() {
        assertTrue(GutendexParser.parseSearch("""{"count":0,"results":[]}""").isEmpty())
    }

    @Test fun htmlNoEsJson_searchDevuelveVacioSinLanzar() {
        val html = "<html><head><title>Error</title></head><body>Cloudflare</body></html>"
        assertTrue(GutendexParser.parseSearch(html).isEmpty())
    }

    @Test fun htmlNoEsJson_singleDevuelveNullSinLanzar() {
        val html = "<html><body>Error 503</body></html>"
        assertNull(GutendexParser.parseSingle(html))
    }

    @Test fun textoVacio_searchDevuelveVacioSinLanzar() {
        assertTrue(GutendexParser.parseSearch("").isEmpty())
        assertNull(GutendexParser.parseSingle(""))
    }
}
