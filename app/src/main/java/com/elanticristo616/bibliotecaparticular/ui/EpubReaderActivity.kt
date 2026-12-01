package com.elanticristo616.bibliotecaparticular.ui

import android.os.Bundle
import android.util.Xml
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.elanticristo616.bibliotecaparticular.R
import com.elanticristo616.bibliotecaparticular.data.FontSize
import com.elanticristo616.bibliotecaparticular.data.LibraryStore
import com.elanticristo616.bibliotecaparticular.data.SettingsStore
import com.elanticristo616.bibliotecaparticular.data.SharedPrefsStore
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipInputStream

/** Lector ePub propio: descomprime el zip, lee container.xml + OPF y renderiza capítulos en WebView. */
class EpubReaderActivity : AppCompatActivity() {
    private lateinit var store: LibraryStore
    private lateinit var key: String
    private lateinit var webView: WebView
    private lateinit var extractDir: File
    private var tempPath: String? = null
    /** Con book_temp_path se lee un archivo temporal: no se lee ni se escribe
     *  ninguna posición en LibraryStore (la navegación sigue en memoria). */
    private val tempMode: Boolean get() = tempPath != null
    private var chapters: List<File> = emptyList()
    private var chapterIndex = 0
    private var pendingScrollY = 0
    private var darkMode = false
    private var fontSize = FontSize.MEDIUM

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_epub_reader)
        store = LibraryStore(File(filesDir, "library.json"))
        key = intent.getStringExtra("book_key") ?: ""
        tempPath = intent.getStringExtra("book_temp_path")
        extractDir = if (tempMode) {
            // Directorio propio por archivo temporal: no pisa la extracción
            // de un libro descargado con la misma clave.
            val hash = tempPath!!.hashCode().let {
                Integer.toUnsignedString(it, 16)
            }
            File(cacheDir, "epub/temp_$hash")
        } else {
            File(cacheDir, "epub/$key")
        }
        val settings = SettingsStore(SharedPrefsStore(this))
        darkMode = settings.darkMode
        fontSize = settings.fontSize

        webView = findViewById(R.id.epubWebView)
        webView.settings.javaScriptEnabled = false
        webView.settings.allowFileAccess = true
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                if (pendingScrollY > 0) {
                    view.post { view.scrollTo(0, pendingScrollY); pendingScrollY = 0 }
                }
            }
        }
        val saved = if (tempMode) null else store.find(key)
        chapterIndex = saved?.epubChapter ?: 0
        pendingScrollY = saved?.epubScrollY ?: 0

        findViewById<Button>(R.id.btnPrevChapter).setOnClickListener { goChapter(chapterIndex - 1) }
        findViewById<Button>(R.id.btnNextChapter).setOnClickListener { goChapter(chapterIndex + 1) }
        findViewById<Button>(R.id.btnEpubClose).setOnClickListener { savePosition(); finish() }

        Thread {
            val file = if (tempMode) {
                File(tempPath!!).takeIf { it.exists() }
            } else {
                store.find(key)?.let { File(it.localPath) }
            }
            val list = if (file != null && file.exists()) extractAndParse(file) else emptyList()
            runOnUiThread {
                if (list.isEmpty()) {
                    Toast.makeText(this, "No se pudo abrir el ePub.", Toast.LENGTH_LONG).show()
                    finish()
                    return@runOnUiThread
                }
                chapters = list
                if (chapterIndex !in chapters.indices) chapterIndex = 0
                if (!tempMode) store.updatePosition(key) { it.copy(epubTotalChapters = chapters.size) }
                showChapter(chapterIndex)
            }
        }.start()
    }

    private fun extractAndParse(epub: File): List<File> {
        val outDir = extractDir.apply { mkdirs() }
        if (outDir.listFiles()?.isEmpty() != false) {
            ZipInputStream(FileInputStream(epub)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val out = File(outDir, entry.name)
                        out.parentFile?.mkdirs()
                        out.outputStream().use { o -> zip.copyTo(o) }
                    }
                    entry = zip.nextEntry
                }
            }
        }
        val container = File(outDir, "META-INF/container.xml")
        if (!container.exists()) return emptyList()
        var opfPath: String? = null
        FileInputStream(container).use { input ->
            val p: XmlPullParser = Xml.newPullParser()
            p.setInput(input, "UTF-8")
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && p.name == "rootfile") {
                    opfPath = p.getAttributeValue(null, "full-path")
                    break
                }
                ev = p.next()
            }
        }
        if (opfPath == null) return emptyList()
        val opfFile = File(outDir, opfPath)
        val opfDir = opfFile.parentFile ?: outDir
        val manifest = mutableMapOf<String, String>()
        val spine = mutableListOf<String>()
        FileInputStream(opfFile).use { input ->
            val p: XmlPullParser = Xml.newPullParser()
            p.setInput(input, "UTF-8")
            var ev = p.eventType
            var inSpine = false
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    when (p.name) {
                        "item" -> {
                            val id = p.getAttributeValue(null, "id")
                            val href = p.getAttributeValue(null, "href")
                            if (id != null && href != null) manifest[id] = href
                        }
                        "spine" -> inSpine = true
                        "itemref" -> if (inSpine) {
                            p.getAttributeValue(null, "idref")?.let { spine.add(it) }
                        }
                    }
                } else if (ev == XmlPullParser.END_TAG && p.name == "spine") inSpine = false
                ev = p.next()
            }
        }
        return spine.mapNotNull { manifest[it] }.map { File(opfDir, it) }.filter { it.exists() }
    }

    private fun showChapter(index: Int) {
        if (index !in chapters.indices) return
        chapterIndex = index
        val file = chapters[index]
        val raw = file.readText()
        val bg = if (darkMode) "#121212" else "#f7f5f0"
        val fg = if (darkMode) "#e8e8e8" else "#222222"
        val html = """<html><head><meta charset="utf-8">
<style>body{background:$bg;color:$fg;font-size:${fontSize.cssPx}px;line-height:1.7;padding:16px;font-family:sans-serif}
img{max-width:100%;height:auto}</style></head><body>$raw</body></html>"""
        findViewById<TextView>(R.id.epubChapterLabel).text =
            "Capítulo ${index + 1} de ${chapters.size}"
        findViewById<Button>(R.id.btnPrevChapter).isEnabled = index > 0
        findViewById<Button>(R.id.btnNextChapter).isEnabled = index < chapters.size - 1
        webView.loadDataWithBaseURL("file://${file.parentFile!!.absolutePath}/", html, "text/html", "UTF-8", null)
        savePosition()
    }

    private fun goChapter(index: Int) {
        if (index !in chapters.indices) return
        savePosition()
        pendingScrollY = 0
        showChapter(index)
    }

    private fun savePosition() {
        if (tempMode) return
        store.updatePosition(key) {
            it.copy(epubChapter = chapterIndex, epubScrollY = webView.scrollY)
        }
    }

    override fun onPause() { super.onPause(); savePosition() }
}
