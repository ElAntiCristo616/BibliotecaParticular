package com.elanticristo616.bibliotecaparticular.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.foobnix.pdf.info.R
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.CoverLoader
import com.elanticristo616.bibliotecaparticular.data.DownloadNames
import com.elanticristo616.bibliotecaparticular.data.DownloadedBook
import com.elanticristo616.bibliotecaparticular.data.LibraryStore
import java.io.File

class BookDetailActivity : AppCompatActivity() {
    private lateinit var store: LibraryStore
    private lateinit var key: String
    private lateinit var title: String
    private lateinit var author: String
    private var coverUrl: String? = null
    private var iaId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_book_detail)
        store = LibraryStore(File(filesDir, "library.json"))

        key = intent.getStringExtra("book_key") ?: "libro"
        title = intent.getStringExtra("book_title") ?: "Sin título"
        author = intent.getStringExtra("book_author") ?: ""
        coverUrl = intent.getStringExtra("book_cover")
        val summary = intent.getStringExtra("book_summary") ?: ""
        val epubUrl = intent.getStringExtra("book_epub")
        val pdfUrl = intent.getStringExtra("book_pdf")
        val olUrl = intent.getStringExtra("book_ol_url")
        val free = intent.getBooleanExtra("book_free", false)
        iaId = intent.getStringExtra("book_ia")

        findViewById<TextView>(R.id.detailTitle).text = title
        findViewById<TextView>(R.id.detailAuthor).text =
            if (author.isBlank()) "Autor desconocido" else author
        findViewById<TextView>(R.id.detailSummary).text =
            if (summary.isBlank()) "Sin resumen disponible." else summary
        findViewById<TextView>(R.id.detailSource).text = "Libro gratis"
        CoverLoader.load(
            cacheDir, coverUrl, findViewById(R.id.detailCover),
            0xFF1565C0.toInt(), title, author
        )

        val btnEpub = findViewById<Button>(R.id.btnDownloadEpub)
        val btnPdf = findViewById<Button>(R.id.btnDownloadPdf)
        val btnReadNow = findViewById<Button>(R.id.btnReadNow)
        val btnView = findViewById<Button>(R.id.btnViewOnline)
        val progress = findViewById<ProgressBar>(R.id.downloadProgress)
        val progressText = findViewById<TextView>(R.id.downloadProgressText)

        val existing = store.find(key)
        if (existing != null && existing.format == "epub") {
            btnEpub.text = "Leer ePub"
        }
        if (existing != null && existing.format == "pdf") {
            btnPdf.visibility = View.VISIBLE
            btnPdf.text = "Leer PDF"
        }

        if (epubUrl != null) {
            btnEpub.visibility = View.VISIBLE
            btnEpub.setOnClickListener {
                if (store.find(key)?.format == "epub") { openEpub(); return@setOnClickListener }
                download(epubUrl, "epub", progress, progressText)
            }
        } else btnEpub.visibility = View.GONE

        if (pdfUrl != null) {
            btnPdf.visibility = View.VISIBLE
            btnPdf.setOnClickListener {
                if (store.find(key)?.format == "pdf") { openPdf(); return@setOnClickListener }
                download(pdfUrl, "pdf", progress, progressText)
            }
        } else if (existing?.format != "pdf") btnPdf.visibility = View.GONE

        if (!free && olUrl != null) {
            btnView.visibility = View.VISIBLE
            btnView.text = "Ver ficha en línea"
            btnView.setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(olUrl)))
            }
        } else btnView.visibility = View.GONE

        // Leer ahora: abre el lector sin guardar el libro en Biblioteca.
        if (epubUrl != null || pdfUrl != null) {
            btnReadNow.visibility = View.VISIBLE
            btnReadNow.setOnClickListener { readNow(epubUrl, pdfUrl, progress, progressText) }
        } else btnReadNow.visibility = View.GONE

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }
    }

    /** Lee sin descargar: si ya está en Biblioteca abre el lector directo;
     *  si no, baja el libro a la caché temporal y lo abre de inmediato. */
    private fun readNow(epubUrl: String?, pdfUrl: String?, bar: ProgressBar, label: TextView) {
        val existing = store.find(key)
        if (existing != null) {
            if (existing.format == "epub") openEpub() else openPdf()
            return
        }
        val url = epubUrl ?: pdfUrl ?: run {
            Toast.makeText(this, "Este libro no tiene texto para leer aquí.", Toast.LENGTH_LONG).show()
            return
        }
        val format = if (epubUrl != null) "epub" else "pdf"
        if (!ApiClient.isOnline(this)) {
            Toast.makeText(this, "Sin conexión", Toast.LENGTH_SHORT).show()
            return
        }
        val logFile = File(filesDir, "ultimo_error_descarga.txt")
        bar.visibility = View.VISIBLE
        label.visibility = View.VISIBLE
        label.text = "Descargando… 0%"
        Thread {
            val dest = File(File(cacheDir, "temp"), DownloadNames.safeFileName(key, format))
            val result = ApiClient.downloadBookDetailed(url, format, dest, title, author, logFile, iaId) { p ->
                runOnUiThread { bar.progress = p; label.text = "Descargando… $p%" }
            }
            runOnUiThread {
                bar.visibility = View.GONE
                label.visibility = View.GONE
                if (!result.ok) {
                    Toast.makeText(this, result.mensaje, Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                if (format == "epub") openEpub(dest.absolutePath) else openPdf(dest.absolutePath)
            }
        }.start()
    }

    private fun download(url: String, format: String, bar: ProgressBar, label: TextView) {
        if (!ApiClient.isOnline(this)) {
            Toast.makeText(this, "Sin conexión", Toast.LENGTH_SHORT).show()
            return
        }
        val logFile = File(filesDir, "ultimo_error_descarga.txt")
        bar.visibility = View.VISIBLE
        label.visibility = View.VISIBLE
        label.text = "Descargando… 0%"
        Thread {
            val dest = File(File(filesDir, "books"), DownloadNames.safeFileName(key, format))
            val result = ApiClient.downloadBookDetailed(url, format, dest, title, author, logFile, iaId) { p ->
                runOnUiThread { bar.progress = p; label.text = "Descargando… $p%" }
            }
            runOnUiThread {
                bar.visibility = View.GONE
                label.visibility = View.GONE
                if (!result.ok) {
                    Toast.makeText(this, result.mensaje, Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                store.addOrUpdate(
                    DownloadedBook(key, title, author, format, dest.absolutePath, coverUrl)
                )
                Toast.makeText(this, "Descargado. Ya puedes leerlo sin internet.", Toast.LENGTH_SHORT).show()
                if (format == "epub") openEpub() else openPdf()
            }
        }.start()
    }

    /** Abre el libro con el lector (su motor ePub y MuPDF para
     *  PDF): el lector retoma donde se quedó y guarda el progreso. */
    private fun openEpub(tempPath: String? = null) {
        val path = tempPath ?: store.find(key)?.localPath ?: return
        com.foobnix.pdf.info.ExtUtils.openFile(this, com.foobnix.dao2.FileMeta(path))
    }

    private fun openPdf(tempPath: String? = null) {
        val path = tempPath ?: store.find(key)?.localPath ?: return
        com.foobnix.pdf.info.ExtUtils.openFile(this, com.foobnix.dao2.FileMeta(path))
    }
}
