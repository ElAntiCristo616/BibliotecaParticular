package com.elanticristo616.bibliotecaparticular.ui

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.elanticristo616.bibliotecaparticular.R
import com.elanticristo616.bibliotecaparticular.data.DownloadedBook
import com.elanticristo616.bibliotecaparticular.data.LibraryStore
import java.io.File

class LibraryFragment : Fragment() {
    private lateinit var store: LibraryStore

    override fun onCreateView(inf: LayoutInflater, c: ViewGroup?, b: Bundle?): View? {
        val v = inf.inflate(R.layout.fragment_library, c, false)
        store = LibraryStore(File(requireContext().filesDir, "library.json"))
        render(v)
        return v
    }

    override fun onResume() { super.onResume(); view?.let { render(it) } }

    private fun render(v: View) {
        val list = v.findViewById<LinearLayout>(R.id.libraryList)
        val empty = v.findViewById<TextView>(R.id.libraryEmpty)
        list.removeAllViews()
        val books = store.all()
        empty.visibility = if (books.isEmpty()) View.VISIBLE else View.GONE
        books.forEach { b ->
            val row = layoutInflater.inflate(R.layout.item_downloaded, list, false)
            row.findViewById<TextView>(R.id.dlTitle).text = b.title
            row.findViewById<TextView>(R.id.dlAuthor).text =
                "${b.author} · ${b.format.uppercase()} · ${b.progressPercent()}%"
            row.findViewById<TextView>(R.id.dlBundled).visibility =
                if (b.bundled) View.VISIBLE else View.GONE
            row.findViewById<ProgressBar>(R.id.dlProgress).progress = b.progressPercent()
            row.findViewById<Button>(R.id.btnContinue).setOnClickListener { openReader(b) }
            // Los libros del pack vienen dentro de la app: no se borran.
            val btnDelete = row.findViewById<Button>(R.id.btnDelete)
            if (b.bundled) {
                btnDelete.visibility = View.GONE
            } else btnDelete.setOnClickListener {
                AlertDialog.Builder(requireContext())
                    .setTitle("Borrar descarga")
                    .setMessage("¿Borrar «${b.title}» de Mis libros?")
                    .setPositiveButton("Borrar") { _, _ ->
                        File(b.localPath).delete()
                        store.remove(b.key)
                        render(v)
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
            list.addView(row)
        }
    }

    private fun openReader(b: DownloadedBook) {
        val intent = if (b.format == "pdf") {
            Intent(requireContext(), PdfReaderActivity::class.java)
        } else {
            Intent(requireContext(), EpubReaderActivity::class.java)
        }
        intent.putExtra("book_key", b.key)
        startActivity(intent)
    }
}
