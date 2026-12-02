package com.elanticristo616.bibliotecaparticular

import com.elanticristo616.bibliotecaparticular.data.Book
import com.elanticristo616.bibliotecaparticular.data.BookSources
import com.elanticristo616.bibliotecaparticular.data.OpenLibraryParser
import com.elanticristo616.bibliotecaparticular.data.StandardEbooks
import com.elanticristo616.bibliotecaparticular.data.Wikisource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourcesTest {

    private val seHtml = """
        <ol class="ebooks-list grid">
        <li typeof="schema:Book" about="/ebooks/herman-melville/moby-dick">
        <div class="thumbnail-container"><a href="/ebooks/herman-melville/moby-dick">
        <picture><source srcset="/images/covers/herman-melville_moby-dick/abc/cover@2x.avif 2x, /images/covers/herman-melville_moby-dick/abc/cover.avif 1x" type="image/avif"/>
        <source srcset="/images/covers/herman-melville_moby-dick/abc/cover@2x.jpg 2x, /images/covers/herman-melville_moby-dick/abc/cover.jpg 1x" type="image/jpeg"/>
        <img src="/images/covers/herman-melville_moby-dick/abc/cover@2x.jpg" alt="" property="schema:image" height="335" width="224"/></picture></a></div>
        <p><a href="/ebooks/herman-melville/moby-dick" property="schema:url"><span property="schema:name">Moby Dick</span></a></p>
        <p class="author" typeof="schema:Person" property="schema:author"><a href="https://standardebooks.org/ebooks/herman-melville" property="schema:url"><span property="schema:name">Herman Melville</span></a></p>
        </li>
        <li typeof="schema:Book" about="/ebooks/jane-austen/pride-and-prejudice">
        <p><a href="/ebooks/jane-austen/pride-and-prejudice" property="schema:url"><span property="schema:name">Pride and Prejudice</span></a></p>
        <p class="author"><a href="https://standardebooks.org/ebooks/jane-austen"><span property="schema:name">Jane Austen</span></a></p>
        </li>
        </ol>
    """.trimIndent()

    @Test fun standardEbooks_parseaTituloAutorPortadaYDescarga() {
        val books = StandardEbooks.parseSearch(seHtml)
        assertEquals(2, books.size)
        val moby = books[0]
        assertEquals("Moby Dick", moby.title)
        assertEquals("Herman Melville", moby.author)
        assertEquals(
            "https://standardebooks.org/ebooks/herman-melville/moby-dick/downloads/herman-melville_moby-dick.epub?source=download",
            moby.epubUrl
        )
        assertEquals(
            "https://standardebooks.org/images/covers/herman-melville_moby-dick/abc/cover@2x.jpg",
            moby.coverUrl
        )
        assertTrue(moby.hasFreeFullText)
        assertEquals("Pride and Prejudice", books[1].title)
    }

    @Test fun standardEbooks_htmlRoto_devuelveVacioSinLanzar() {
        assertTrue(StandardEbooks.parseSearch("<html>error</html>").isEmpty())
        assertTrue(StandardEbooks.parseSearch("").isEmpty())
    }

    @Test fun standardEbooks_downloadUrl_llevaSourceDownload() {
        assertEquals(
            "https://standardebooks.org/ebooks/herman-melville/moby-dick/downloads/herman-melville_moby-dick.epub?source=download",
            StandardEbooks.downloadUrl("herman-melville", "moby-dick")
        )
    }

    private val wsJson = """
        {"query":{"search":[
        {"pageid":1,"title":"El monte de las ánimas","wordcount":5200,"size":33000},
        {"pageid":2,"title":"Don Quijote de la Mancha","wordcount":611,"size":8500},
        {"pageid":3,"title":"El ingenioso hidalgo Don Quijote de la Mancha","wordcount":80,"size":1200}
        ]}}
    """.trimIndent()

    @Test fun wikisource_descartaIndicesConPocasPalabras() {
        val books = Wikisource.parseSearch(wsJson, "es")
        // Solo «El monte de las ánimas» pasa el filtro de palabras.
        assertEquals(1, books.size)
        val b = books[0]
        assertEquals("El monte de las ánimas", b.title)
        assertEquals(
            "https://ws-export.wmcloud.org/?format=epub&lang=es&page=El+monte+de+las+%C3%A1nimas",
            b.epubUrl
        )
        assertTrue(b.hasFreeFullText)
    }

    @Test fun wikisource_jsonRoto_devuelveVacioSinLanzar() {
        assertTrue(Wikisource.parseSearch("<html>error</html>", "es").isEmpty())
        assertTrue(Wikisource.parseSearch("", "en").isEmpty())
    }

    @Test fun dedupe_ignoraTildesYMayusculas() {
        val a = Book("g-1", "gutenberg", "Don Quijote", "Cervantes", "", null, "u1", null, null, true)
        val b = Book("ol-1", "openlibrary", "DON QUIJOTE", "Cervantes", "", null, "u2", null, null, true)
        val c = Book("se-1", "standardebooks", "Moby Dick", "Melville", "", null, "u3", null, null, true)
        val out = BookSources.dedupe(listOf(a, b, c))
        assertEquals(2, out.size)
        assertEquals("g-1", out[0].key) // se queda la primera fuente
        assertEquals("se-1", out[1].key)
    }

    @Test fun publicArchiveIds_hastaCincoSinRepetirYSoloPublicos() {
        val json = """
            {"docs":[
            {"ebook_access":"public","ia":["aaa"]},
            {"ebook_access":"public","ia":["bbb","ccc"]},
            {"ebook_access":"borrowable","ia":["ddd"]},
            {"ebook_access":"public","ia":["aaa"]},
            {"ebook_access":"public","ia":["eee"]},
            {"ebook_access":"public","ia":["fff"]},
            {"ebook_access":"public","ia":["ggg"]},
            {"ebook_access":"public","ia":["hhh"]}
            ]}
        """.trimIndent()
        val ids = OpenLibraryParser.publicArchiveIds(json)
        assertEquals(listOf("aaa", "bbb", "eee", "fff", "ggg"), ids)
    }
}
