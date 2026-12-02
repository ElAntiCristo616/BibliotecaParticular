package com.elanticristo616.bibliotecaparticular.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.foobnix.pdf.info.R
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.Book
import com.elanticristo616.bibliotecaparticular.data.BookSources
import com.elanticristo616.bibliotecaparticular.data.CoverLoader
import com.elanticristo616.bibliotecaparticular.data.Genre
import com.elanticristo616.bibliotecaparticular.data.Genres
import com.elanticristo616.bibliotecaparticular.data.ListCache
import com.elanticristo616.bibliotecaparticular.data.PageResult
import java.util.Calendar

class HomeFragment : Fragment() {
    private lateinit var adapter: BookAdapter
    private lateinit var genre: Genre
    private var currentPage = 0
    private var hasMore = false
    private var loading = false
    private var allBooks = listOf<Book>()
    private var bookOfDay: Book? = null

    companion object {
        fun newInstance(genreKey: String): HomeFragment = HomeFragment().apply {
            arguments = Bundle().apply { putString("genre_key", genreKey) }
        }
    }

    /** Libros del día: clásicos famosos que se resuelven por título+autor
     *  en Open Library (nada de ids de Gutendex). */
    private val bookOfDayList = listOf(
        "Don Quijote de la Mancha" to "Cervantes",
        "Pride and Prejudice" to "Austen",
        "Moby Dick" to "Melville",
        "Frankenstein" to "Shelley",
        "Dracula" to "Stoker",
        "Alice's Adventures in Wonderland" to "Carroll",
        "The Adventures of Sherlock Holmes" to "Doyle",
        "Jane Eyre" to "Brontë",
        "Wuthering Heights" to "Brontë",
        "The Picture of Dorian Gray" to "Wilde",
        "The Strange Case of Dr. Jekyll and Mr. Hyde" to "Stevenson",
        "Treasure Island" to "Stevenson"
    )

    override fun onCreateView(inf: LayoutInflater, c: ViewGroup?, b: Bundle?): View? {
        val v = inf.inflate(R.layout.fragment_home, c, false)
        genre = Genres.byKey(arguments?.getString("genre_key") ?: "para_ti")
        val recycler = v.findViewById<RecyclerView>(R.id.recyclerPopular)
        recycler.layoutManager = GridLayoutManager(requireContext(), 3)
        adapter = BookAdapter(emptyList()) { openBook(it) }
        recycler.adapter = adapter

        v.findViewById<TextView>(R.id.homeSectionTitle).text = genre.label
        v.findViewById<Button>(R.id.btnLoadMore).setOnClickListener { loadNextPage(v) }
        v.findViewById<LinearLayout>(R.id.heroCard).setOnClickListener { openBookOfDay() }
        loadFirstPage(v)
        loadBookOfDay(v)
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
        i.putExtra("book_ia", book.iaId)
        startActivity(i)
    }

    private fun loadBookOfDay(v: View) {
        Thread {
            try {
                val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                val (titulo, autor) = bookOfDayList[day % bookOfDayList.size]
                val book = ApiClient.bookByTitleAuthor(titulo, autor)
                activity?.runOnUiThread {
                    if (book != null) {
                        bookOfDay = book
                        v.findViewById<TextView>(R.id.heroTitle).text = "Libro del día"
                        v.findViewById<TextView>(R.id.heroText).text =
                            "${book.title}, de ${book.displayAuthor()}. Gratis en ePub y PDF."
                        v.findViewById<TextView>(R.id.heroCoverTitle).text = book.title
                        // Fondo transparente: mientras no hay portada se ve el
                        // título; cuando llega, la cubre. v.context es seguro
                        // aunque el fragmento ya no esté anclado.
                        CoverLoader.load(
                            v.context.cacheDir, book.coverUrl,
                            v.findViewById<ImageView>(R.id.heroCover),
                            0x00000000, book.title, book.author
                        )
                    }
                }
            } catch (_: Exception) {
                // Un error de red o de parseo jamás cierra la app: se queda el
                // texto por defecto del Libro del día.
            }
        }.start()
    }

    private fun openBookOfDay() {
        val b = bookOfDay
        if (b != null) openBook(b)
        else Toast.makeText(requireContext(), "Sin conexión", Toast.LENGTH_SHORT).show()
    }

    /** Primera página del género: la caché (instantánea) y luego la red.
     *  «Cargar más» siempre va a la red. */
    private fun loadFirstPage(v: View) {
        currentPage = 0
        hasMore = false
        allBooks = emptyList()
        adapter.update(emptyList())
        val status = v.findViewById<TextView>(R.id.homeStatus)
        val cached = try {
            ListCache.load(requireContext().filesDir, genre.cacheKey)
        } catch (_: Exception) { emptyList() }
        if (cached.isNotEmpty()) {
            status.text = ""
            allBooks = cached
            adapter.update(cached)
        } else {
            status.text = "Cargando…"
        }
        loadNextPage(v)
    }

    private fun loadNextPage(v: View) {
        if (loading) return
        loading = true
        val status = v.findViewById<TextView>(R.id.homeStatus)
        val more = v.findViewById<Button>(R.id.btnLoadMore)
        more.visibility = View.GONE
        val page = currentPage + 1
        val g = genre
        Thread {
            try {
                val result: PageResult = if (g.iaSpanish) ApiClient.feedSpanishPage(page)
                    else ApiClient.searchOpenLibraryPage(g.olQuery ?: Genres.ALL.olQuery!!, page)
                val fresh = BookSources.dedupe(result.books)
                activity?.runOnUiThread {
                    loading = false
                    // Si el usuario ya cambió de género, esta respuesta es vieja.
                    if (g.key != genre.key) return@runOnUiThread
                    if (fresh.isNotEmpty() || page == 1) currentPage = page
                    if (page == 1) {
                        if (fresh.isNotEmpty()) {
                            try { ListCache.save(requireContext().filesDir, g.cacheKey, fresh) }
                            catch (_: Exception) { /* la caché jamás rompe la lista */ }
                            allBooks = fresh
                            adapter.update(fresh)
                            status.text = ""
                        } else if (allBooks.isEmpty()) {
                            status.text = "Sin conexión. Revisa tu internet e inténtalo de nuevo."
                        }
                    } else {
                        val added = fresh.filter { nb -> allBooks.none { it.key == nb.key } }
                        if (added.isNotEmpty()) {
                            allBooks = allBooks + added
                            adapter.append(added)
                        }
                        if (allBooks.isNotEmpty()) status.text = ""
                    }
                    // Queda más si la fuente dice que hay más páginas.
                    hasMore = result.hasMore
                    more.visibility = if (hasMore) View.VISIBLE else View.GONE
                }
            } catch (_: Exception) {
                // Un error de red o un JSON que no es JSON jamás cierra la
                // app ni borra lo guardado: se queda lo de la caché.
                activity?.runOnUiThread {
                    loading = false
                    if (g.key == genre.key) {
                        // «Sin conexión» solo si no hay nada que mostrar.
                        if (adapter.itemCount == 0) {
                            status.text = "Sin conexión. Revisa tu internet e inténtalo de nuevo."
                        }
                        more.visibility = if (hasMore) View.VISIBLE else View.GONE
                    }
                }
            }
        }.start()
    }
}
