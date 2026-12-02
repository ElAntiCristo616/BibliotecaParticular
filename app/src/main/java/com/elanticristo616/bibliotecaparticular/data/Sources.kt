package com.elanticristo616.bibliotecaparticular.data

import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer

/**
 * Fuentes legales y gratuitas, integradas en silencio: la interfaz nunca
 * muestra el nombre de ninguna fuente (etiquetas por contenido, no por
 * fuente). Cada búsqueda está blindada: si una fuente falla o cambia su
 * formato, devuelve lista vacía y las demás siguen funcionando.
 */
object StandardEbooks {
    const val BASE = "https://standardebooks.org"

    /** URL de descarga real: el enlace directo sin ?source=download devuelve
     *  una página HTML («Your Download Has Started!»); con el parámetro
     *  sirve el ePub de verdad (verificado en vivo). */
    fun downloadUrl(authorSlug: String, titleSlug: String): String =
        "$BASE/ebooks/$authorSlug/$titleSlug/downloads/${authorSlug}_$titleSlug.epub?source=download"

    fun search(query: String): List<Book> {
        val q = URLEncoder.encode(query, "UTF-8")
        val html = ApiClient.getText("$BASE/ebooks?query=$q&per-page=24")
            ?: return emptyList()
        return parseSearch(html)
    }

    /** La página de resultados trae datos estructurados (schema.org): cada
     *  <li typeof="schema:Book"> tiene título, autor y portada JPG. Visible
     *  para tests. */
    fun parseSearch(html: String): List<Book> {
        val out = mutableListOf<Book>()
        val li = Regex(
            """<li typeof="schema:Book" about="/ebooks/([^"/]+)/([^"/]+)">(.*?)</li>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        for (m in li.findAll(html)) {
            try {
                val authorSlug = m.groupValues[1]
                val titleSlug = m.groupValues[2]
                val block = m.groupValues[3]
                val names = Regex("""property="schema:name">([^<]+)<""")
                    .findAll(block).map { it.groupValues[1].trim() }.toList()
                if (names.isEmpty()) continue
                val title = names[0]
                val author = if (names.size > 1) names[1] else ""
                val cover = Regex("""src="([^"]+)"[^>]*?property="schema:image"""")
                    .find(block)?.groupValues?.get(1)?.let {
                        if (it.startsWith("http")) it else BASE + it
                    }
                out.add(
                    Book(
                        key = "se-$authorSlug-$titleSlug", source = "standardebooks",
                        title = title, author = author, summary = "",
                        coverUrl = cover,
                        epubUrl = downloadUrl(authorSlug, titleSlug),
                        pdfUrl = null, openLibraryUrl = null,
                        hasFreeFullText = true
                    )
                )
            } catch (_: Exception) { /* un resultado roto no tira la búsqueda */ }
        }
        return out
    }
}

object Wikisource {
    /** La exportación de un libro de varios capítulos desde su página
     *  principal solo trae el índice; las obras de una sola página (cuentos,
     *  poemas, ensayos) sí salen completas. Por eso la búsqueda descarta
     *  páginas con pocas palabras (casi siempre índices). */
    const val MIN_WORDCOUNT = 1000

    fun epubUrl(lang: String, title: String): String =
        "https://ws-export.wmcloud.org/?format=epub&lang=$lang&page=" +
            URLEncoder.encode(title, "UTF-8")

    fun search(query: String): List<Book> {
        val out = mutableListOf<Book>()
        out += searchLang(query, "es")
        out += searchLang(query, "en")
        return out
    }

    fun searchLang(query: String, lang: String): List<Book> {
        val q = URLEncoder.encode(query, "UTF-8")
        val json = ApiClient.getText(
            "https://$lang.wikisource.org/w/api.php?action=query&list=search" +
                "&srsearch=$q&srnamespace=0&format=json&srlimit=10"
        ) ?: return emptyList()
        return parseSearch(json, lang)
    }

    /** Visible para tests. */
    fun parseSearch(json: String, lang: String): List<Book> {
        return try {
            val arr = JSONObject(json).optJSONObject("query")?.optJSONArray("search")
                ?: return emptyList()
            val out = mutableListOf<Book>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title", "")
                if (title.isBlank()) continue
                if (o.optInt("wordcount", 0) < MIN_WORDCOUNT) continue
                out.add(
                    Book(
                        key = "wikisource-$lang-${o.optInt("pageid", 0)}",
                        source = "wikisource", title = title, author = "",
                        summary = "", coverUrl = null,
                        epubUrl = epubUrl(lang, title), pdfUrl = null,
                        openLibraryUrl = null, hasFreeFullText = true
                    )
                )
            }
            out
        } catch (_: Exception) { emptyList() }
    }
}

/** Búsqueda unificada con deduplicado por título+autor (sin tildes ni
 *  mayúsculas). */
object BookSources {
    /** Búsqueda unificada y PAGINADA (page empieza en 1): Open Library +
     *  Archive.org, con deduplicado por título+autor. Standard Ebooks y
     *  Wikisource solo aportan en la página 1 (son fuentes pequeñas). */
    fun searchAllPage(query: String, page: Int): PageResult {
        val ol = ApiClient.searchOpenLibraryPage(query, page)
        val ia = ArchiveSearch.searchPage(query, page)
        var books = dedupe(ol.books + ia.books)
        if (page == 1) {
            try { books = dedupe(books + StandardEbooks.search(query)) } catch (_: Exception) { /* seguir */ }
            try { books = dedupe(books + Wikisource.search(query)) } catch (_: Exception) { /* seguir */ }
        }
        return PageResult(books, ol.total + ia.total, ol.hasMore || ia.hasMore)
    }

    /** Búsqueda unificada, primera página. */
    fun searchAll(query: String): List<Book> = searchAllPage(query, 1).books

    fun dedupe(books: List<Book>): List<Book> {
        val seen = HashSet<String>()
        return books.filter { b ->
            seen.add(normalize(b.title) + "|" + normalize(b.author))
        }
    }

    fun normalize(s: String): String {
        val n = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}"), "")
        return n.lowercase().filter { it.isLetterOrDigit() }
    }
}

/** Búsqueda directa en Internet Archive (la pila de dominio público):
 *  advancedsearch.php, sin llave. Solo colección opensource (dominio
 *  público) y mediatype texts. El identificador de cada resultado es el
 *  camino a la descarga (metadata de Archive.org + bytes mágicos). */
object ArchiveSearch {
    const val BASE = "https://archive.org/advancedsearch.php"

    /** Búsqueda por título o autor en la pila pública (primera página). */
    fun search(query: String): List<Book> = searchPage(query, 1).books

    /** Una página (page empieza en 1, rows = tamaño de página). Orden
     *  estable por identificador: sin sort, advancedsearch devuelve las
     *  páginas en un orden que se repite entre páginas (verificado: 2
     *  repetidos entre la 1 y la 2 con «shakespeare»). */
    fun searchPage(query: String, page: Int, limit: Int = ApiClient.PAGE_SIZE): PageResult {
        val q = "(title:(${escape(query)}) OR creator:(${escape(query)}))" +
            " AND mediatype:texts AND collection:(opensource)"
        val url = "$BASE?q=${URLEncoder.encode(q, "UTF-8")}" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&rows=$limit&page=$page&output=json" +
            "&sort%5B%5D=identifier+asc"
        val json = ApiClient.getText(url) ?: return PageResult(emptyList(), 0, false)
        val base = parseSearchWithTotal(json)
        return base.copy(hasMore = page * limit < base.total)
    }

    /** Quita paréntesis y comillas de la consulta para advancedsearch. */
    internal fun escape(s: String): String =
        s.replace("(", " ").replace(")", " ").replace("\"", " ")

    /** Visible para tests. */
    fun parseSearch(json: String): List<Book> = parseSearchWithTotal(json).books

    /** Visible para tests. */
    fun parseSearchWithTotal(json: String): PageResult {
        return try {
            val root = JSONObject(json)
            val resp = root.optJSONObject("response") ?: return PageResult(emptyList(), 0)
            val total = resp.optInt("numFound", 0)
            val arr = resp.optJSONArray("docs") ?: return PageResult(emptyList(), total)
            val books = (0 until arr.length()).mapNotNull { parseDoc(arr.optJSONObject(it)) }
            PageResult(books, total)
        } catch (_: Exception) {
            PageResult(emptyList(), 0)
        }
    }

    /** Un documento de advancedsearch → Book. La portada queda en null:
     *  CoverLoader la busca en Open Library por título+autor. El ePub y
     *  el PDF se arman con el identificador (el nombre real del archivo
     *  se confirma en la metadata al descargar). */
    internal fun parseDoc(o: JSONObject?): Book? {
        if (o == null) return null
        val id = o.optString("identifier", "")
        if (id.isBlank()) return null
        val title = o.optString("title", "Sin título").ifBlank { "Sin título" }
        val author = when (val c = o.opt("creator")) {
            is org.json.JSONArray -> if (c.length() > 0) c.optString(0, "") else ""
            is String -> c
            else -> ""
        }
        return Book(
            key = "ia-$id", source = "archive", title = title, author = author,
            summary = "", coverUrl = null,
            epubUrl = "https://archive.org/download/$id/$id.epub",
            pdfUrl = "https://archive.org/download/$id/$id.pdf",
            openLibraryUrl = null, hasFreeFullText = true, iaId = id
        )
    }
}
