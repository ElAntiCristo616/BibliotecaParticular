package com.elanticristo616.bibliotecaparticular.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object ApiClient {
    const val GUTENDEX_BASE = "https://gutendex.com/books/"
    const val OPENLIBRARY_BASE = "https://openlibrary.org/search.json"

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
                setRequestProperty("User-Agent", "BibliotecaParticular/1.0.0")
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

    fun popularGutendex(): List<Book> {
        val json = getText(GUTENDEX_BASE) ?: return emptyList()
        return GutendexParser.parseSearch(json)
    }

    fun bookById(id: Int): Book? {
        val json = getText("$GUTENDEX_BASE$id") ?: return null
        return GutendexParser.parseSingle(json)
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

    /** Descarga con progreso 0..100. Devuelve true si se completó. */
    fun downloadFile(url: String, dest: File, onProgress: (Int) -> Unit): Boolean {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000; readTimeout = 60000
                setRequestProperty("User-Agent", "BibliotecaParticular/1.0.0")
                instanceFollowRedirects = true
            }
            if (conn.responseCode != 200) return false
            val total = conn.contentLength
            dest.parentFile?.mkdirs()
            var read = 0L
            conn.inputStream.use { input ->
                FileOutputStream(dest).use { out ->
                    val buf = ByteArray(8192)
                    var n: Int
                    while (input.read(buf).also { n = it } != -1) {
                        out.write(buf, 0, n)
                        read += n
                        if (total > 0) onProgress(((read * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            true
        } catch (_: Exception) { false }
    }
}
