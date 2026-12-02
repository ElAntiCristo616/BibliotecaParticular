package com.elanticristo616.bibliotecaparticular.data

import org.json.JSONObject

/** Libro de cualquier fuente legal. source: "openlibrary" | "archive" |
 *  "standardebooks" | "wikisource". */
data class Book(
    val key: String,
    val source: String,
    val title: String,
    val author: String,
    val summary: String,
    val coverUrl: String?,
    val epubUrl: String?,
    val pdfUrl: String?,
    val openLibraryUrl: String?,
    val hasFreeFullText: Boolean,
    /** Identificador en Internet Archive (p. ej. "machiavelli00machuoft"), si lo hay. */
    val iaId: String? = null
) {
    val hasEpub: Boolean get() = epubUrl != null
    val hasPdf: Boolean get() = pdfUrl != null
    fun displayAuthor(): String = author.ifBlank { "Autor desconocido" }

    /** Serialización para la caché local de listas (ListCache). */
    fun toJson(): JSONObject = JSONObject().apply {
        put("key", key); put("source", source); put("title", title)
        put("author", author); put("summary", summary)
        put("coverUrl", coverUrl ?: ""); put("epubUrl", epubUrl ?: "")
        put("pdfUrl", pdfUrl ?: ""); put("openLibraryUrl", openLibraryUrl ?: "")
        put("hasFreeFullText", hasFreeFullText); put("iaId", iaId ?: "")
    }

    companion object {
        fun fromJson(o: JSONObject?): Book? {
            if (o == null) return null
            return try {
                Book(
                    key = o.optString("key"), source = o.optString("source"),
                    title = o.optString("title"), author = o.optString("author"),
                    summary = o.optString("summary"),
                    coverUrl = o.optString("coverUrl").ifBlank { null },
                    epubUrl = o.optString("epubUrl").ifBlank { null },
                    pdfUrl = o.optString("pdfUrl").ifBlank { null },
                    openLibraryUrl = o.optString("openLibraryUrl").ifBlank { null },
                    hasFreeFullText = o.optBoolean("hasFreeFullText"),
                    iaId = o.optString("iaId").ifBlank { null }
                )
            } catch (_: Exception) { null }
        }
    }
}

/** Una página de resultados con el total, para saber si queda más por
 *  cargar con «Cargar más». hasMore lo calcula quien pide la página
 *  (página * límite < total). */
data class PageResult(
    val books: List<Book>,
    val total: Int,
    val hasMore: Boolean = false
)

object OpenLibraryParser {
    /** Si la respuesta no es JSON, lista vacía, sin cerrar la app. */
    fun parseSearch(json: String): List<Book> {
        return try {
            val root = JSONObject(json)
            val arr = root.optJSONArray("docs") ?: return emptyList()
            (0 until arr.length()).mapNotNull { parseDoc(arr.optJSONObject(it)) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Igual que parseSearch, pero devuelve también el total (numFound)
     *  para saber si quedan más páginas por cargar. */
    fun parseSearchWithTotal(json: String): PageResult {
        return try {
            val root = JSONObject(json)
            val total = root.optInt("numFound", 0)
            val arr = root.optJSONArray("docs") ?: return PageResult(emptyList(), total)
            val books = (0 until arr.length()).mapNotNull { parseDoc(arr.optJSONObject(it)) }
            PageResult(books, total)
        } catch (_: Exception) {
            PageResult(emptyList(), 0)
        }
    }

    fun parseDoc(o: JSONObject?): Book? {
        if (o == null) return null
        val key = o.optString("key", "")
        if (key.isBlank()) return null
        val title = o.optString("title", "Sin título")
        val authors = o.optJSONArray("author_name")
        val author = if (authors != null && authors.length() > 0) authors.optString(0, "") else ""
        val coverId = o.optInt("cover_i", 0)
        val cover = if (coverId != 0) "https://covers.openlibrary.org/b/id/$coverId-M.jpg" else null
        val ia = o.optJSONArray("ia")
        val iaId = if (ia != null && ia.length() > 0) ia.optString(0, "") else ""
        val ebookAccess = o.optString("ebook_access", "")
        // Gratis SOLO con ebook_access public: los ítems de préstamo
        // (printdisabled, borrowable) también traen has_fulltext=true pero
        // NO se pueden descargar, así que no deben prometer descarga.
        val free = iaId.isNotBlank() && ebookAccess == "public"
        val epub = if (free) "https://archive.org/download/$iaId/$iaId.epub" else null
        return Book(
            key = "ol-${key.trimStart('/')}", source = "openlibrary", title = title,
            author = author, summary = "",
            coverUrl = cover, epubUrl = epub, pdfUrl = null,
            openLibraryUrl = "https://openlibrary.org$key",
            hasFreeFullText = free,
            iaId = iaId.ifBlank { null }
        )
    }

    /** Identificadores de Archive.org con acceso público en una búsqueda
     *  por título+autor (hasta 5, para probar varios respaldos en orden). */
    fun publicArchiveIds(json: String): List<String> {
        return try {
            val root = JSONObject(json)
            val arr = root.optJSONArray("docs") ?: return emptyList()
            val out = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                if (out.size >= 5) break
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("ebook_access", "") != "public") continue
                val ia = o.optJSONArray("ia")
                if (ia != null && ia.length() > 0) {
                    val id = ia.optString(0, "")
                    if (id.isNotBlank() && id !in out) out.add(id)
                }
            }
            out
        } catch (_: Exception) { emptyList() }
    }

    /** Primer identificador de Archive.org con acceso público en una búsqueda
     *  por título+autor (para el respaldo de descarga). Null si no hay. */
    fun firstPublicArchiveId(json: String): String? = publicArchiveIds(json).firstOrNull()

    /** Portada del primer documento de una búsqueda por título+autor. */
    fun parseFirstCover(json: String): String? {
        return try {
            val root = JSONObject(json)
            val arr = root.optJSONArray("docs") ?: return null
            if (arr.length() == 0) return null
            val coverId = arr.optJSONObject(0)?.optInt("cover_i", 0) ?: 0
            if (coverId == 0) null
            else "https://covers.openlibrary.org/b/id/$coverId-M.jpg"
        } catch (_: Exception) { null }
    }
}
