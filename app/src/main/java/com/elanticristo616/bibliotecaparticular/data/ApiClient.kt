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
    const val OPENLIBRARY_BASE = "https://openlibrary.org/search.json"
    const val USER_AGENT = "BibliotecaParticular/2.0.1"

    /** Tamaño de página del feed y del buscador («Cargar más» agrega
     *  otra página, nunca se cargan todos los resultados de golpe). */
    const val PAGE_SIZE = 24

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

    /** Una página de Open Library search.json (page empieza en 1).
     *  `query` es la q completa de OL (p. ej. «ebook_access:public» o
     *  «subject:fantasy AND ebook_access:public»). Devuelve los libros
     *  y el total, para saber si queda más por cargar. */
    fun searchOpenLibraryPage(query: String, page: Int, limit: Int = PAGE_SIZE): PageResult {
        val url = "$OPENLIBRARY_BASE?q=${URLEncoder.encode(query, "UTF-8")}" +
            "&limit=$limit&page=$page&fields=key,title,author_name,cover_i,ia,ebook_access,has_fulltext"
        val json = getText(url) ?: return PageResult(emptyList(), 0, false)
        val base = OpenLibraryParser.parseSearchWithTotal(json)
        return base.copy(hasMore = page * limit < base.total)
    }

    /** Búsqueda en Open Library por título+autor: el Libro del día se
     *  resuelve así (primero una copia pública, si la hay). */
    fun bookByTitleAuthor(titulo: String, autor: String): Book? {
        val t = URLEncoder.encode(titulo, "UTF-8")
        val a = URLEncoder.encode(autor, "UTF-8")
        val json = getText("$OPENLIBRARY_BASE?title=$t&author=$a&limit=10&fields=key,title,author_name,cover_i,ia,ebook_access,has_fulltext")
            ?: return null
        val books = OpenLibraryParser.parseSearch(json)
        return books.firstOrNull { it.hasFreeFullText } ?: books.firstOrNull()
    }

    /** Feed «En español»: Archive.org, colección opensource en español,
     *  sin ordenar por descargas (ese orden lo dominan textos no-libro).
     *  Orden estable por identificador: sin sort, las páginas se repiten. */
    fun feedSpanishPage(page: Int, limit: Int = PAGE_SIZE): PageResult {
        val q = "mediatype:texts AND collection:(opensource) AND language:(spa)"
        val url = "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(q, "UTF-8")}" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&rows=$limit&page=$page&output=json" +
            "&sort%5B%5D=identifier+asc"
        val json = getText(url) ?: return PageResult(emptyList(), 0, false)
        val base = ArchiveSearch.parseSearchWithTotal(json)
        return base.copy(hasMore = page * limit < base.total)
    }

    /** Identificadores de Archive.org con acceso público para un título+autor
     *  (hasta 5, para probar varios respaldos en orden). */
    fun findPublicArchiveIds(titulo: String, autor: String): List<String> {
        val t = URLEncoder.encode(titulo, "UTF-8")
        val a = URLEncoder.encode(autor, "UTF-8")
        val json = getText("$OPENLIBRARY_BASE?title=$t&author=$a&limit=10&fields=ia,ebook_access")
            ?: return emptyList()
        return OpenLibraryParser.publicArchiveIds(json)
    }

    /** Nombre del archivo real de un item de Archive.org, según su metadata.
     *  Null si el item no lista ningún archivo con esa extensión (el nombre
     *  del archivo no siempre es "<id>.epub"). */
    fun archiveFileName(iaId: String, extension: String): String? {
        return try {
            val json = getText("https://archive.org/metadata/$iaId") ?: return null
            val files = org.json.JSONObject(json).optJSONArray("files") ?: return null
            for (i in 0 until files.length()) {
                val name = files.optJSONObject(i)?.optString("name", "") ?: ""
                if (name.lowercase().endsWith(extension.lowercase())) return name
            }
            null
        } catch (_: Exception) { null }
    }

    /** Portada de Open Library para un título+autor (respaldo de portadas). */
    fun findOpenLibraryCover(titulo: String, autor: String): String? {
        val t = URLEncoder.encode(titulo, "UTF-8")
        val a = URLEncoder.encode(autor, "UTF-8")
        val json = getText("$OPENLIBRARY_BASE?title=$t&author=$a&limit=1&fields=cover_i")
            ?: return null
        return OpenLibraryParser.parseFirstCover(json)
    }

    /** Resultado de un intento de descarga, con el motivo del fallo. */
    data class DownloadAttempt(
        val ok: Boolean,
        val httpCode: Int? = null,
        val error: String? = null
    )

    /** Resultado de downloadBook: si falló todo, `mensaje` explica el motivo
     *  en palabras simples y `detalle` trae qué URL y qué código HTTP falló
     *  en cada paso (también se guarda en ultimo_error_descarga.txt). */
    data class DownloadResult(
        val ok: Boolean,
        val mensaje: String = "",
        val detalle: String = ""
    )

    /** Descarga con progreso 0..100 a un archivo temporal y renombrado solo
     *  al terminar. Valida los bytes mágicos del formato esperado; si el
     *  archivo no es un ePub/PDF real (p. ej. un HTML de error), se borra
     *  el parcial y devuelve el motivo. */
    fun downloadFile(
        url: String,
        dest: File,
        onProgress: (Int) -> Unit,
        expectedFormat: String? = null,
        connectTimeoutMs: Int = 20000,
        readTimeoutMs: Int = 60000
    ): Boolean = downloadFileReport(
        url, dest, onProgress, expectedFormat, connectTimeoutMs, readTimeoutMs
    ).ok

    fun downloadFileReport(
        url: String,
        dest: File,
        onProgress: (Int) -> Unit,
        expectedFormat: String? = null,
        connectTimeoutMs: Int = 20000,
        readTimeoutMs: Int = 60000
    ): DownloadAttempt {
        val format = expectedFormat ?: DownloadNames.extensionOf(url)
        val tmp = File(dest.parentFile, dest.name + ".part")
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = connectTimeoutMs; readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", USER_AGENT)
                instanceFollowRedirects = true
            }
            if (conn.responseCode != 200) {
                return DownloadAttempt(false, conn.responseCode, "HTTP ${conn.responseCode}")
            }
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
                return DownloadAttempt(false, 200, "el archivo no es un $format válido (bytes mágicos)")
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            DownloadAttempt(true, 200)
        } catch (e: java.net.SocketTimeoutException) {
            tmp.delete()
            DownloadAttempt(false, null, "tiempo de espera agotado (${e.message})")
        } catch (e: Exception) {
            tmp.delete()
            DownloadAttempt(false, null, e.javaClass.simpleName + ": " + (e.message ?: "sin detalle"))
        }
    }

    /** Descarga un libro: intenta la URL primaria con 1 reintento (espera
     *  ~1.5 s) y, si sigue fallando, usa los respaldos en orden: Internet
     *  Archive (el identificador propio del libro primero, si se conoce;
     *  luego hasta 5 copias públicas en Open Library, confirma en la
     *  metadata de cada una que exista un .epub/.pdf real y las prueba en
     *  orden) y Standard Ebooks (otro host distinto, por si Archive.org
     *  falla o no tiene el libro). Timeouts largos para los respaldos
     *  (30 s conexión, 120 s lectura). */
    fun downloadBook(
        urlPrimaria: String,
        formato: String,
        destino: File,
        titulo: String,
        autor: String,
        iaId: String? = null,
        onProgress: (Int) -> Unit = {}
    ): Boolean = downloadBookDetailed(
        urlPrimaria, formato, destino, titulo, autor, null, iaId, onProgress
    ).ok

    fun downloadBookDetailed(
        urlPrimaria: String,
        formato: String,
        destino: File,
        titulo: String,
        autor: String,
        errorLogFile: File? = null,
        iaId: String? = null,
        onProgress: (Int) -> Unit = {}
    ): DownloadResult {
        val log = StringBuilder()
        fun paso(texto: String) { log.append(texto).append('\n') }

        // ws-export genera el ePub al momento: la primaria necesita más tiempo.
        val (ctPrimaria, rtPrimaria) =
            if (urlPrimaria.contains("ws-export")) 30000 to 180000 else 20000 to 60000
        val primaria1 = downloadFileReport(
            urlPrimaria, destino, onProgress, formato, ctPrimaria, rtPrimaria
        )
        paso("Primaria 1: $urlPrimaria -> ${describe(primaria1)}")
        if (primaria1.ok) return DownloadResult(true)
        try { Thread.sleep(1500) } catch (_: InterruptedException) { /* seguir */ }
        val primaria2 = downloadFileReport(
            urlPrimaria, destino, onProgress, formato, ctPrimaria, rtPrimaria
        )
        paso("Primaria 2: $urlPrimaria -> ${describe(primaria2)}")
        if (primaria2.ok) return DownloadResult(true)

        val candidatos = try { findPublicArchiveIds(titulo, autor) } catch (e: Exception) {
            paso("Búsqueda de respaldos: falló (${e.message})")
            emptyList()
        }
        // Si el libro ya trae su identificador de Archive.org (resultados
        // de Open Library y de Archive.org), se prueba PRIMERO: su metadata
        // dice el nombre real del .epub/.pdf.
        val todos = (listOfNotNull(iaId) + candidatos).distinct()
        paso("Búsqueda de respaldos para «$titulo» / $autor: ${todos.size} candidato(s)")
        for (ia in todos) {
            val ext = if (formato.lowercase() == "pdf") ".pdf" else ".epub"
            val nombreArchivo = try { archiveFileName(ia, ext) } catch (_: Exception) { null }
            if (nombreArchivo == null) {
                paso("Respaldo $ia: la metadata no lista ningún $ext, se salta")
                continue
            }
            val urlRespaldo = "https://archive.org/download/$ia/" +
                java.net.URLEncoder.encode(nombreArchivo, "UTF-8").replace("+", "%20")
            val intento = downloadFileReport(
                urlRespaldo, destino, onProgress, formato,
                connectTimeoutMs = 30000, readTimeoutMs = 120000
            )
            paso("Respaldo $ia: $urlRespaldo -> ${describe(intento)}")
            if (intento.ok) return DownloadResult(true)
        }
        // Tercer respaldo: Standard Ebooks, otro host distinto. También se
        // intenta cuando Open Library no devolvió candidatos (ese era el
        // caso del teléfono: la búsqueda OL venía vacía y no quedaba nada).
        val se = tryStandardEbooksFallback(titulo, formato, destino, onProgress, log)
        if (se?.ok == true) return DownloadResult(true)
        val ultimo = log.toString()
        val mensaje = when {
            ultimo.contains("HTTP 503") -> "El servidor está en mantenimiento en este momento. Inténtalo más tarde."
            ultimo.contains("tiempo de espera agotado") -> "La conexión tardó demasiado. Revisa tu internet e inténtalo de nuevo."
            ultimo.contains("HTTP 404") -> "El libro no se encontró en el servidor. Puede que ya no esté disponible ahí."
            ultimo.contains("no es un epub válido") || ultimo.contains("no es un pdf válido") ->
                "El archivo que llegó del servidor no es un libro válido."
            ultimo.contains("0 candidato(s)") && ultimo.contains("no tiene") ->
                "No se encontró ninguna copia gratuita de este libro para descargarlo."
            else -> "No se pudo descargar. Revisa tu conexión e inténtalo más tarde."
        }
        return fail(mensaje, log, errorLogFile)
    }

    /** Tercer respaldo de descarga: Standard Ebooks. Busca el libro por
     *  título y, si SE lo tiene, baja su ePub con los mismos timeouts
     *  largos y la misma validación de bytes mágicos que Archive.org.
     *  Solo ePub (SE no sirve PDF). Devuelve null si SE no tiene el libro
     *  o la búsqueda falló; si lo intentó, el intento (ok o no). El
     *  parámetro search existe para poder probar el respaldo sin red. */
    internal fun tryStandardEbooksFallback(
        titulo: String,
        formato: String,
        destino: File,
        onProgress: (Int) -> Unit,
        log: StringBuilder,
        search: (String) -> List<Book> = StandardEbooks::search
    ): DownloadAttempt? {
        if (formato.lowercase() != "epub") {
            log.append("Respaldo Standard Ebooks: solo sirve ePub, se salta\n")
            return null
        }
        val results = try { search(titulo) } catch (e: Exception) {
            log.append("Respaldo Standard Ebooks: la búsqueda falló (${e.message})\n")
            return null
        }
        val book = pickStandardEbooksResult(results, titulo)
        if (book?.epubUrl.isNullOrBlank()) {
            log.append("Respaldo Standard Ebooks: no tiene «$titulo»\n")
            return null
        }
        val intento = downloadFileReport(
            book.epubUrl!!, destino, onProgress, formato,
            connectTimeoutMs = 30000, readTimeoutMs = 120000
        )
        log.append("Respaldo Standard Ebooks: ${book.epubUrl} -> ${describe(intento)}\n")
        return intento
    }

    /** El mejor resultado de SE para un título: coincidencia exacta
     *  (normalizada, sin tildes ni mayúsculas) primero; si no hay, el
     *  primero cuyo título contenga al buscado o viceversa. Null si
     *  ninguno se parece. Visible para tests. */
    internal fun pickStandardEbooksResult(results: List<Book>, titulo: String): Book? {
        if (results.isEmpty() || titulo.isBlank()) return null
        val norm = BookSources.normalize(titulo)
        results.firstOrNull { BookSources.normalize(it.title) == norm }?.let { return it }
        return results.firstOrNull { r ->
            val t = BookSources.normalize(r.title)
            t.contains(norm) || norm.contains(t)
        }
    }

    private fun describe(a: DownloadAttempt): String =
        if (a.ok) "OK" else (a.error ?: "falló sin detalle")

    private fun fail(mensaje: String, log: StringBuilder, errorLogFile: File?): DownloadResult {
        val detalle = log.toString()
        try {
            errorLogFile?.let {
                it.parentFile?.mkdirs()
                it.writeText("Libreria Novna — fallo de descarga\n$detalle")
            }
        } catch (_: Exception) { /* el reporte no debe romper nada */ }
        return DownloadResult(false, mensaje, detalle)
    }
}
