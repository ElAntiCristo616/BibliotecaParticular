package com.elanticristo616.bibliotecaparticular.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class DownloadedBook(
    val key: String,
    val title: String,
    val author: String,
    val format: String, // "epub" | "pdf"
    val localPath: String,
    val coverUrl: String?,
    val epubChapter: Int = 0,
    val epubScrollY: Int = 0,
    val epubTotalChapters: Int = 0,
    val pdfPage: Int = 0,
    val pdfTotalPages: Int = 0,
    /** True si el libro viene dentro de la app (pack sin internet). */
    val bundled: Boolean = false
) {
    /** Progreso 0..100 según el formato. */
    fun progressPercent(): Int = when (format) {
        "epub" -> if (epubTotalChapters <= 1) 0
            else ((epubChapter.toDouble() / (epubTotalChapters - 1)) * 100).toInt().coerceIn(0, 100)
        "pdf" -> if (pdfTotalPages <= 1) 0
            else ((pdfPage.toDouble() / (pdfTotalPages - 1)) * 100).toInt().coerceIn(0, 100)
        else -> 0
    }
}

/** Registro de libros descargados + posición de lectura, en un JSON en disco. */
class LibraryStore(private val file: File) {
    private fun load(): MutableList<DownloadedBook> {
        if (!file.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { parse(arr.optJSONObject(it)) }.toMutableList()
        } catch (_: Exception) { mutableListOf() }
    }

    private fun parse(o: JSONObject?): DownloadedBook? {
        if (o == null) return null
        return DownloadedBook(
            key = o.optString("key"), title = o.optString("title"),
            author = o.optString("author"), format = o.optString("format"),
            localPath = o.optString("localPath"),
            coverUrl = o.optString("coverUrl").ifBlank { null },
            epubChapter = o.optInt("epubChapter"), epubScrollY = o.optInt("epubScrollY"),
            epubTotalChapters = o.optInt("epubTotalChapters"),
            pdfPage = o.optInt("pdfPage"), pdfTotalPages = o.optInt("pdfTotalPages"),
            bundled = o.optBoolean("bundled", false)
        )
    }

    private fun save(list: List<DownloadedBook>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("key", it.key); put("title", it.title); put("author", it.author)
                put("format", it.format); put("localPath", it.localPath)
                put("coverUrl", it.coverUrl ?: "")
                put("epubChapter", it.epubChapter); put("epubScrollY", it.epubScrollY)
                put("epubTotalChapters", it.epubTotalChapters)
                put("pdfPage", it.pdfPage); put("pdfTotalPages", it.pdfTotalPages)
                put("bundled", it.bundled)
            })
        }
        file.parentFile?.mkdirs()
        file.writeText(arr.toString())
    }

    fun all(): List<DownloadedBook> = load()
    fun find(key: String): DownloadedBook? = load().find { it.key == key }

    fun addOrUpdate(book: DownloadedBook) {
        val list = load().toMutableList()
        val i = list.indexOfFirst { it.key == book.key }
        if (i >= 0) list[i] = book else list.add(book)
        save(list)
    }

    fun updatePosition(key: String, update: (DownloadedBook) -> DownloadedBook) {
        val b = find(key) ?: return
        addOrUpdate(update(b))
    }

    fun remove(key: String) {
        save(load().filter { it.key != key })
    }
}
