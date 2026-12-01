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

    fun load(cacheDir: File, url: String?, target: ImageView, placeholderColor: Int) {
        target.setBackgroundColor(placeholderColor)
        target.setImageDrawable(null)
        if (url.isNullOrBlank()) return
        Thread {
            try {
                val hash = MessageDigest.getInstance("MD5")
                    .digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
                val dir = File(cacheDir, "covers").apply { mkdirs() }
                val file = File(dir, "$hash.jpg")
                val bmp: Bitmap? = if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath)
                } else {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10000; readTimeout = 15000
                        setRequestProperty("User-Agent", "BibliotecaParticular/1.0.0")
                    }
                    if (conn.responseCode != 200) null
                    else {
                        val bytes = conn.inputStream.readBytes()
                        file.writeBytes(bytes)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                }
                if (bmp != null) main.post { target.setImageBitmap(bmp) }
            } catch (_: Exception) { /* se queda el color de fondo */ }
        }.start()
    }
}
