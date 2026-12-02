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
import com.foobnix.pdf.info.R
import com.elanticristo616.bibliotecaparticular.data.Book
import com.elanticristo616.bibliotecaparticular.data.BookSources

class SearchFragment : Fragment() {
    private lateinit var adapter: BookAdapter
    private var currentQuery = ""
    private var currentPage = 0
    private var total = 0
    private var hasMore = false
    private var loading = false
    private var allBooks = listOf<Book>()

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
            startSearch(v, q)
        }
        v.findViewById<Button>(R.id.btnLoadMore).setOnClickListener { loadNextPage(v) }
        return v
    }

    /** Nueva búsqueda: página 1, lista vacía. */
    private fun startSearch(v: View, q: String) {
        currentQuery = q
        currentPage = 0
        total = 0
        hasMore = false
        allBooks = emptyList()
        adapter.update(emptyList())
        loadNextPage(v)
    }

    /** «Cargar más»: la siguiente página se AGREGA, sin duplicados y sin
     *  perder lo anterior. Standard Ebooks y Wikisource solo aportan en
     *  la página 1. */
    private fun loadNextPage(v: View) {
        if (loading || currentQuery.isBlank()) return
        loading = true
        val status = v.findViewById<TextView>(R.id.searchStatus)
        val more = v.findViewById<Button>(R.id.btnLoadMore)
        status.text = if (currentPage == 0) "Buscando…" else "Cargando más…"
        more.visibility = View.GONE
        val page = currentPage + 1
        val q = currentQuery
        Thread {
            try {
                val result = BookSources.searchAllPage(q, page)
                activity?.runOnUiThread {
                    loading = false
                    // Si el usuario ya empezó otra búsqueda, esta es vieja.
                    if (q != currentQuery) return@runOnUiThread
                    if (result.books.isNotEmpty() || page == 1) currentPage = page
                    total = result.total
                    if (page == 1) {
                        allBooks = result.books
                        adapter.update(allBooks)
                        status.text = if (allBooks.isEmpty()) "Sin conexión o sin resultados para «$q»."
                            else "${allBooks.size} resultados"
                    } else {
                        val added = result.books.filter { nb -> allBooks.none { it.key == nb.key } }
                        if (added.isNotEmpty()) {
                            allBooks = allBooks + added
                            adapter.append(added)
                        }
                        status.text = "${allBooks.size} resultados"
                    }
                    hasMore = result.hasMore
                    more.visibility = if (hasMore) View.VISIBLE else View.GONE
                }
            } catch (_: Exception) {
                // Un error de red o un JSON que no es JSON jamás cierra la app.
                activity?.runOnUiThread {
                    loading = false
                    if (q == currentQuery) {
                        status.text = "Sin conexión o sin resultados para «$q»."
                        more.visibility = if (hasMore) View.VISIBLE else View.GONE
                    }
                }
            }
        }.start()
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
        i.putExtra("book_ia", book.iaId)
        startActivity(i)
    }
}
