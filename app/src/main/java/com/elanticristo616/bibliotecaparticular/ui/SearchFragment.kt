package com.elanticristo616.bibliotecaparticular.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.elanticristo616.bibliotecaparticular.R
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.Book

class SearchFragment : Fragment() {
    private lateinit var adapter: BookAdapter

    override fun onCreateView(inf: LayoutInflater, c: ViewGroup?, b: Bundle?): View? {
        val v = inf.inflate(R.layout.fragment_search, c, false)
        val recycler = v.findViewById<RecyclerView>(R.id.recyclerResults)
        recycler.layoutManager = GridLayoutManager(requireContext(), 3)
        adapter = BookAdapter(emptyList()) { openBook(it) }
        recycler.adapter = adapter
        val input = v.findViewById<EditText>(R.id.inputSearch)
        val status = v.findViewById<TextView>(R.id.searchStatus)
        v.findViewById<Button>(R.id.btnSearch).setOnClickListener {
            val q = input.text.toString().trim()
            if (q.isBlank()) { status.text = "Escribe un título o un autor."; return@setOnClickListener }
            status.text = "Buscando…"
            Thread {
                try {
                    val results = mutableListOf<Book>()
                    results += ApiClient.searchGutendex(q)
                    results += ApiClient.searchGutendexEs(q)
                    results += ApiClient.searchOpenLibrary(q)
                    val unique = results.distinctBy { it.key }
                    activity?.runOnUiThread {
                        if (unique.isEmpty()) status.text = "Sin conexión o sin resultados para «$q»."
                        else { status.text = "${unique.size} resultados"; adapter.update(unique) }
                    }
                } catch (_: Exception) {
                    // Un error de red o un JSON que no es JSON jamás cierra la app.
                    activity?.runOnUiThread { status.text = "Sin conexión o sin resultados para «$q»." }
                }
            }.start()
        }
        return v
    }

    private fun openBook(book: Book) {
        val i = Intent(requireContext(), BookDetailActivity::class.java)
        i.putExtra("book_key", book.key)
        i.putExtra("book_source", book.source)
        i.putExtra("book_title", book.title)
        i.putExtra("book_author", book.author)
        i.putExtra("book_summary", book.summary)
        i.putExtra("book_cover", book.coverUrl)
        i.putExtra("book_epub", book.epubUrl)
        i.putExtra("book_pdf", book.pdfUrl)
        i.putExtra("book_ol_url", book.openLibraryUrl)
        i.putExtra("book_free", book.hasFreeFullText)
        startActivity(i)
    }
}
