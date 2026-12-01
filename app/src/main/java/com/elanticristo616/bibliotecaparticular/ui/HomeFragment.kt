package com.elanticristo616.bibliotecaparticular.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.elanticristo616.bibliotecaparticular.R
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.data.Book
import com.elanticristo616.bibliotecaparticular.data.CoverLoader
import com.elanticristo616.bibliotecaparticular.data.ListCache
import java.util.Calendar

class HomeFragment : Fragment() {
    private lateinit var adapter: BookAdapter
    private var currentSource = "para_ti"
    private val classicIds = listOf(2000, 1342, 84, 345, 11, 1661, 43, 74, 2701, 98)

    override fun onCreateView(inf: LayoutInflater, c: ViewGroup?, b: Bundle?): View? {
        val v = inf.inflate(R.layout.fragment_home, c, false)
        val recycler = v.findViewById<RecyclerView>(R.id.recyclerPopular)
        recycler.layoutManager = GridLayoutManager(requireContext(), 3)
        adapter = BookAdapter(emptyList()) { openBook(it) }
        recycler.adapter = adapter

        val chips = mapOf(
            R.id.chipForYou to "para_ti", R.id.chipClasicos to "clasicos",
            R.id.chipNovelas to "novelas", R.id.chipPoesia to "poesia",
            R.id.chipEspanol to "espanol"
        )
        chips.forEach { (id, source) ->
            v.findViewById<TextView>(id).setOnClickListener {
                currentSource = source
                chips.keys.forEach { cid ->
                    v.findViewById<TextView>(cid).isSelected = (cid == id)
                }
                loadList(v)
            }
        }
        v.findViewById<TextView>(R.id.chipForYou).isSelected = true
        v.findViewById<LinearLayout>(R.id.heroCard).setOnClickListener { openBookOfDay() }
        loadList(v)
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
        startActivity(i)
    }

    private var bookOfDay: Book? = null

    private fun loadBookOfDay(v: View) {
        Thread {
            try {
                val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                val id = classicIds[day % classicIds.size]
                val book = ApiClient.bookById(id)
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

    private fun loadList(v: View) {
        val status = v.findViewById<TextView>(R.id.homeStatus)
        val source = currentSource
        // Lo guardado se muestra AL INSTANTE; la red solo refresca.
        val cached = try {
            ListCache.load(requireContext().filesDir, source)
        } catch (_: Exception) { emptyList() }
        if (cached.isNotEmpty()) {
            status.text = ""
            adapter.update(cached)
        } else {
            status.text = "Cargando…"
        }
        Thread {
            try {
                val books: List<Book> = when (source) {
                    "clasicos" -> ApiClient.classicsGutendex()
                    "novelas" -> ApiClient.searchOpenLibrary("novel")
                    "poesia" -> ApiClient.searchOpenLibrary("poetry")
                    "espanol" -> ApiClient.spanishGutendex()
                    else -> ApiClient.popularGutendex()
                }
                if (books.isNotEmpty()) {
                    try { ListCache.save(requireContext().filesDir, source, books) }
                    catch (_: Exception) { /* la caché jamás rompe la lista */ }
                }
                activity?.runOnUiThread {
                    // Si el usuario ya cambió de chip, esta respuesta es vieja.
                    if (source != currentSource) return@runOnUiThread
                    if (books.isNotEmpty()) {
                        status.text = ""
                        adapter.update(books)
                    } else if (cached.isEmpty()) {
                        status.text = "Sin conexión. Revisa tu internet e inténtalo de nuevo."
                    }
                }
            } catch (_: Exception) {
                // Un error de red o un JSON que no es JSON jamás cierra la
                // app ni borra lo guardado: se queda lo de la caché.
                activity?.runOnUiThread {
                    if (source == currentSource && cached.isEmpty()) {
                        status.text = "Sin conexión. Revisa tu internet e inténtalo de nuevo."
                    }
                }
            }
        }.start()
    }
}
