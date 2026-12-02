package com.elanticristo616.bibliotecaparticular

import com.elanticristo616.bibliotecaparticular.data.OpenLibraryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenLibraryParserTest {
    private val json = """
        {"numFound":2,"docs":[
        {"key":"/works/OL34754182W","title":"Don Quijote de la Mancha",
         "author_name":["Miguel de Cervantes Saavedra"],"cover_i":13478610,
         "ebook_access":"public","has_fulltext":true,"ia":["donquijotedelam0000cerv"]},
        {"key":"/works/OL123W","title":"Libro sin texto",
         "author_name":["Alguien"],"ebook_access":"no_ebook","has_fulltext":false}]}
    """.trimIndent()

    @Test fun parsesFreeBookWithArchiveEpub() {
        val books = OpenLibraryParser.parseSearch(json)
        assertEquals(2, books.size)
        val b = books[0]
        assertEquals("ol-works/OL34754182W", b.key)
        assertEquals("Don Quijote de la Mancha", b.title)
        assertEquals("Miguel de Cervantes Saavedra", b.author)
        assertEquals("https://covers.openlibrary.org/b/id/13478610-M.jpg", b.coverUrl)
        assertTrue(b.hasFreeFullText)
        assertEquals(
            "https://archive.org/download/donquijotedelam0000cerv/donquijotedelam0000cerv.epub",
            b.epubUrl
        )
        assertEquals("https://openlibrary.org/works/OL34754182W", b.openLibraryUrl)
        assertEquals("donquijotedelam0000cerv", b.iaId)
    }

    @Test fun bookWithoutFreeText_hasNoEpubButKeepsPage() {
        val b = OpenLibraryParser.parseSearch(json)[1]
        assertFalse(b.hasFreeFullText)
        assertNull(b.epubUrl)
        assertEquals("https://openlibrary.org/works/OL123W", b.openLibraryUrl)
    }

    @Test fun parseSearchWithTotal_devuelveTotal() {
        val r = OpenLibraryParser.parseSearchWithTotal(json)
        assertEquals(2, r.total)
        assertEquals(2, r.books.size)
        assertEquals("Don Quijote de la Mancha", r.books[0].title)
        val vacio = OpenLibraryParser.parseSearchWithTotal("no es json")
        assertEquals(0, vacio.total)
        assertTrue(vacio.books.isEmpty())
    }

    @Test fun prestamoConFulltext_noEsGratis() {
        // has_fulltext=true pero ebook_access borrowable: es de préstamo,
        // no se puede descargar, así que no debe prometer descarga.
        val j = """{"docs":[{"key":"/works/OL1W","title":"Libro prestado",
            "author_name":["Alguien"],"ebook_access":"borrowable","has_fulltext":true,
            "ia":["prestado00xxx"]}]}"""
        val b = OpenLibraryParser.parseSearch(j)[0]
        assertFalse(b.hasFreeFullText)
        assertNull(b.epubUrl)
    }

    @Test fun htmlNoEsJson_devuelveVacioSinLanzar() {
        val html = "<html><body>Error 503</body></html>"
        assertTrue(OpenLibraryParser.parseSearch(html).isEmpty())
        assertTrue(OpenLibraryParser.parseSearch("").isEmpty())
    }
}
