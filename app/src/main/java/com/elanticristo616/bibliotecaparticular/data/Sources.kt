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
 *  mayúsculas). Prioridad: primero las fuentes que ya tenía la app. */
object BookSources {
    fun searchAll(query: String): List<Book> {
        val results = mutableListOf<Book>()
        results += ApiClient.searchGutendex(query)
        results += ApiClient.searchGutendexEs(query)
        results += ApiClient.searchOpenLibrary(query)
        try { results += StandardEbooks.search(query) } catch (_: Exception) { /* seguir */ }
        try { results += Wikisource.search(query) } catch (_: Exception) { /* seguir */ }
        return dedupe(results)
    }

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
