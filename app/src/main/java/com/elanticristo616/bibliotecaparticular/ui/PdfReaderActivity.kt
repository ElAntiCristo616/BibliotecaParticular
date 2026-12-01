package com.elanticristo616.bibliotecaparticular.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.elanticristo616.bibliotecaparticular.R
import com.elanticristo616.bibliotecaparticular.data.LibraryStore
import java.io.File

/** Lector PDF con PdfRenderer de Android, sin librerías externas. */
class PdfReaderActivity : AppCompatActivity() {
    private lateinit var store: LibraryStore
    private lateinit var key: String
    private var tempPath: String? = null
    /** Con book_temp_path se lee un archivo temporal: no se lee ni se escribe
     *  ninguna posición en LibraryStore (la navegación sigue en memoria). */
    private val tempMode: Boolean get() = tempPath != null
    private var renderer: PdfRenderer? = null
    private var pageIndex = 0
    private var totalPages = 0
    private var zoom = 1.0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pdf_reader)
        store = LibraryStore(File(filesDir, "library.json"))
        key = intent.getStringExtra("book_key") ?: ""
        tempPath = intent.getStringExtra("book_temp_path")
        val book = if (tempMode) null else store.find(key)
        val file = if (tempMode) {
            File(tempPath!!).takeIf { it.exists() }
        } else {
            book?.let { File(it.localPath) }
        }
        if (file == null || !file.exists()) {
            Toast.makeText(this, "PDF no encontrado.", Toast.LENGTH_LONG).show()
            finish(); return
        }
        pageIndex = book?.pdfPage ?: 0
        try {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            totalPages = renderer!!.pageCount
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo abrir el PDF.", Toast.LENGTH_LONG).show()
            finish(); return
        }
        if (pageIndex !in 0 until totalPages) pageIndex = 0
        if (!tempMode) store.updatePosition(key) { it.copy(pdfTotalPages = totalPages) }

        findViewById<Button>(R.id.btnPrevPage).setOnClickListener { goPage(pageIndex - 1) }
        findViewById<Button>(R.id.btnNextPage).setOnClickListener { goPage(pageIndex + 1) }
        findViewById<Button>(R.id.btnZoomIn).setOnClickListener { zoom = (zoom + 0.5f).coerceAtMost(3.0f); showPage() }
        findViewById<Button>(R.id.btnZoomOut).setOnClickListener { zoom = (zoom - 0.5f).coerceAtLeast(1.0f); showPage() }
        findViewById<Button>(R.id.btnPdfClose).setOnClickListener { savePosition(); finish() }
        showPage()
    }

    private fun showPage() {
        val page = renderer?.openPage(pageIndex) ?: return
        val scale = (2 * zoom).toInt()
        val bmp = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        findViewById<ImageView>(R.id.pdfImage).setImageBitmap(bmp)
        findViewById<TextView>(R.id.pdfPageLabel).text = "Página ${pageIndex + 1} de $totalPages"
        findViewById<Button>(R.id.btnPrevPage).isEnabled = pageIndex > 0
        findViewById<Button>(R.id.btnNextPage).isEnabled = pageIndex < totalPages - 1
        savePosition()
    }

    private fun goPage(index: Int) {
        if (index in 0 until totalPages) { pageIndex = index; showPage() }
    }

    private fun savePosition() {
        if (tempMode) return
        store.updatePosition(key) { it.copy(pdfPage = pageIndex) }
    }

    override fun onPause() { super.onPause(); savePosition() }
    override fun onDestroy() { super.onDestroy(); renderer?.close() }
}
