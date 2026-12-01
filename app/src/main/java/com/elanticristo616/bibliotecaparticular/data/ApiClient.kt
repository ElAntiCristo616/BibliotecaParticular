package com.elanticristo616.bibliotecaparticular.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Validación por bytes mágicos: un archivo que no empiece así no es el
 *  formato que dice ser (p. ej. una página HTML de error 503). */
object FileMagic {
    fun isEpub(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()

    fun isPdf(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte()

    fun matches(file: File, format: String): Boolean {
        return try {
            val head = ByteArray(5)
            val n = FileInputStream(file).use { it.read(head) }
            if (n < 4) return false
            when (format.lowercase()) {
                "epub" -> isEpub(head)
                "pdf" -> isPdf(head)
                else -> true
            }
        } catch (_: Exception) { false }
    }
}

object ApiClient {
    const val GUTENDEX_BASE = "https://gutendex.com/books/"
    const val OPENLIBRARY_BASE = "https://openlibrary.org/search.json"
    const val USER_AGENT = "BibliotecaParticular/1.0.3"

    /** URLs de respaldo en Internet Archive (verificadas en vivo). */
    fun archiveEpubUrl(iaId: String): String = "https://archive.org/download/$iaId/$iaId.epub"
    fun archivePdfUrl(iaId: String): String = "https://archive.org/download/$iaId/$iaId.pdf"

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun getText(url: String): String? {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000; readTimeout = 20000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode != 200) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) { null }
    }

    fun searchGutendex(query: String): List<Book> {
        val q = URLEncoder.encode(query, "UTF-8")
        val json = getText("$GUTENDEX_BASE?search=$q") ?: return emptyList()
        return GutendexParser.parseSearch(json)
    }

    /** Búsqueda en Gutendex solo en español. */
    fun searchGutendexEs(query: String): List<Book> {
        val q = URLEncoder.encode(query, "UTF-8")
        val json = getText("$GUTENDEX_BASE?search=$q&languages=es") ?: return emptyList()
        return GutendexParser.parseSearch(json)
    }

    fun popularGutendex(): List<Book> {
        val json = getText(GUTENDEX_BASE) ?: return emptyList()
        return GutendexParser.parseSearch(json)
    }

    /** Libros en español de Gutendex, ordenados por popularidad (por defecto). */
    fun spanishGutendex(): List<Book> {
        val json = getText("$GUTENDEX_BASE?languages=es") ?: return emptyList()
        return GutendexParser.parseSearch(json)
    }

    fun bookById(id: Int): Book? = bookById(id, ::getText)

    /** El detalle /books/<id> está fallando a veces (vacío o timeout): si no
     *  da nada, se intenta ?ids=<id> y se toma el primer resultado. El
     *  parámetro fetch existe para poder probar el respaldo sin red. */
    internal fun bookById(id: Int, fetch: (String) -> String?): Book? {
        fetch("$GUTENDEX_BASE$id")?.let { json ->
            GutendexParser.parseSingle(json)?.let { return it }
        }
        fetch("$GUTENDEX_BASE?ids=$id")?.let { json ->
            GutendexParser.parseSearch(json).firstOrNull()?.let { return it }
        }
        return null
    }

    fun classicsGutendex(): List<Book> {
        val json = getText("$GUTENDEX_BASE?topic=classics") ?: return emptyList()
        return GutendexParser.parseSearch(json)
    }

    fun searchOpenLibrary(query: String): List<Book> {
        val q = URLEncoder.encode(query, "UTF-8")
        val json = getText("$OPENLIBRARY_BASE?q=$q&limit=20") ?: return emptyList()
        return OpenLibraryParser.parseSearch(json)
    }

    /** Identificador de Archive.org con acceso público para un título+autor. */
    fun findArchiveId(titulo: String, autor: String): String? {
        val t = URLEncoder.encode(titulo, "UTF-8")
        val a = URLEncoder.encode(autor, "UTF-8")
        val json = getText("$OPENLIBRARY_BASE?title=$t&author=$a&limit=5&fields=ia,ebook_access")
            ?: return null
        return OpenLibraryParser.firstPublicArchiveId(json)
    }

    /** Portada de Open Library para un título+autor (respaldo de portadas). */
    fun findOpenLibraryCover(titulo: String, autor: String): String? {
        val t = URLEncoder.encode(titulo, "UTF-8")
        val a = URLEncoder.encode(autor, "UTF-8")
        val json = getText("$OPENLIBRARY_BASE?title=$t&author=$a&limit=1&fields=cover_i")
            ?: return null
        return OpenLibraryParser.parseFirstCover(json)
    }

    /** Descarga con progreso 0..100 a un archivo temporal y renombrado solo
     *  al terminar. Valida los bytes mágicos del formato esperado; si el
     *  archivo no es un ePub/PDF real (p. ej. un HTML de error), se borra
     *  el parcial y devuelve false. */
    fun downloadFile(
        url: String,
        dest: File,
        onProgress: (Int) -> Unit,
        expectedFormat: String? = null
    ): Boolean {
        val format = expectedFormat ?: DownloadNames.extensionOf(url)
        val tmp = File(dest.parentFile, dest.name + ".part")
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20000; readTimeout = 60000
                setRequestProperty("User-Agent", USER_AGENT)
                instanceFollowRedirects = true
            }
            if (conn.responseCode != 200) return false
            val total = conn.contentLength
            dest.parentFile?.mkdirs()
            var read = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(8192)
                    var n: Int
                    while (input.read(buf).also { n = it } != -1) {
                        out.write(buf, 0, n)
                        read += n
                        if (total > 0) onProgress(((read * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            if (!FileMagic.matches(tmp, format)) {
                tmp.delete()
                return false
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            true
        } catch (_: Exception) {
            tmp.delete()
            false
        }
    }

    /** Descarga un libro: intenta la URL primaria con 1 reintento (espera
     *  ~1.5 s) y, si sigue fallando, usa el respaldo de Internet Archive
     *  buscado por título+autor en Open Library. */
    fun downloadBook(
        urlPrimaria: String,
        formato: String,
        destino: File,
        titulo: String,
        autor: String,
        onProgress: (Int) -> Unit = {}
    ): Boolean {
        if (downloadFile(urlPrimaria, destino, onProgress, formato)) return true
        try { Thread.sleep(1500) } catch (_: InterruptedException) { /* seguir */ }
        if (downloadFile(urlPrimaria, destino, onProgress, formato)) return true
        val ia = try { findArchiveId(titulo, autor) } catch (_: Exception) { null }
            ?: return false
        val respaldo = if (formato.lowercase() == "pdf") archivePdfUrl(ia) else archiveEpubUrl(ia)
        return downloadFile(respaldo, destino, onProgress, formato)
    }
}
