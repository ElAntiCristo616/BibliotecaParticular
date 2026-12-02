package com.elanticristo616.bibliotecaparticular.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object CoverLoader {
    private val main = Handler(Looper.getMainLooper())

    /** Carga una portada con caché en disco. Timeouts largos (20 s/30 s),
     *  1 reintento con espera de ~1.5 s y comprobación de que la respuesta
     *  sea una imagen antes de decodificar. Primero la primaria; si falla
     *  o no hay, la portada de Open Library por título+autor. onLoaded se
     *  llama en el hilo principal: true si se puso el bitmap, false si no. */
    fun load(
        cacheDir: File,
        url: String?,
        target: ImageView,
        placeholderColor: Int,
        title: String? = null,
        author: String? = null,
        onLoaded: ((Boolean) -> Unit)? = null
    ) {
        target.setBackgroundColor(placeholderColor)
        target.setImageDrawable(null)
        if (url.isNullOrBlank() && title.isNullOrBlank()) {
            onLoaded?.let { main.post { it(false) } }
            return
        }
        Thread {
            try {
                var bmp: Bitmap? = null
                if (!url.isNullOrBlank()) bmp = tryDownload(cacheDir, url)
                if (bmp == null && !title.isNullOrBlank()) {
                    bmp = tryOpenLibraryCover(cacheDir, title, author, url)
                }
                val result = bmp
                main.post {
                    if (result != null) target.setImageBitmap(result)
                    onLoaded?.invoke(result != null)
                }
            } catch (_: Exception) {
                main.post { onLoaded?.invoke(false) }
            }
        }.start()
    }

    /** Portada de Open Library por título+autor, descargada (con caché).
     *  Null si no la hay o no baja. */
    private fun tryOpenLibraryCover(
        cacheDir: File, title: String, author: String?, primaryUrl: String?
    ): Bitmap? {
        val fallback = try {
            ApiClient.findOpenLibraryCover(title, author ?: "")
        } catch (_: Exception) { null }
        if (fallback.isNullOrBlank() || fallback == primaryUrl) return null
        return tryDownload(cacheDir, fallback)
    }

    /** Un intento con caché + 1 reintento de red. Null si no se pudo. */
    private fun tryDownload(cacheDir: File, url: String): Bitmap? {
        val hash = MessageDigest.getInstance("MD5")
            .digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        val dir = File(cacheDir, "covers").apply { mkdirs() }
        val file = File(dir, "$hash.jpg")
        if (file.exists()) {
            val cached = BitmapFactory.decodeFile(file.absolutePath)
            if (cached != null) return cached
            file.delete()
        }
        repeat(2) { attempt ->
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20000; readTimeout = 30000
                    setRequestProperty("User-Agent", ApiClient.USER_AGENT)
                    instanceFollowRedirects = true
                }
                if (conn.responseCode == 200) {
                    val type = conn.contentType
                    if (type == null || type.startsWith("image/")) {
                        val bytes = conn.inputStream.readBytes()
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) {
                            try { file.writeBytes(bytes) } catch (_: Exception) { /* sin caché */ }
                            return bmp
                        }
                    }
                }
            } catch (_: Exception) { /* reintento o null */ }
            if (attempt == 0) {
                try { Thread.sleep(1500) } catch (_: InterruptedException) { /* seguir */ }
            }
        }
        return null
    }
}
