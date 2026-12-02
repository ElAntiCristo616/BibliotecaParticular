package com.elanticristo616.bibliotecaparticular.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.foobnix.pdf.info.R
import com.elanticristo616.bibliotecaparticular.data.Book
import com.elanticristo616.bibliotecaparticular.data.CoverLoader

class BookAdapter(
    private var books: List<Book>,
    private val onClick: (Book) -> Unit
) : RecyclerView.Adapter<BookAdapter.VH>() {

    private val placeholderColors = intArrayOf(
        0xFFB71C1C.toInt(), 0xFF00695C.toInt(), 0xFF5D4037.toInt(),
        0xFF1565C0.toInt(), 0xFF6A1B9A.toInt(), 0xFFEF6C00.toInt()
    )

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val cover: ImageView = v.findViewById(R.id.itemCover)
        val coverInitial: TextView = v.findViewById(R.id.itemCoverInitial)
        val title: TextView = v.findViewById(R.id.itemTitle)
        val author: TextView = v.findViewById(R.id.itemAuthor)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_book, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val b = books[position]
        h.title.text = b.title
        h.author.text = b.displayAuthor()
        val color = placeholderColors[Math.floorMod(b.key.hashCode(), placeholderColors.size)]
        // Inicial del título sobre el rectángulo de color; se oculta solo
        // cuando llega la portada de verdad (y solo si la vista sigue
        // mostrando este mismo libro: el tag protege del reciclado).
        h.coverInitial.text = b.title.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        h.coverInitial.visibility = View.VISIBLE
        h.cover.tag = b.coverUrl
        CoverLoader.load(
            h.itemView.context.cacheDir, b.coverUrl, h.cover, color,
            b.title, b.author
        ) { ok ->
            if (h.cover.tag == b.coverUrl && ok) h.coverInitial.visibility = View.GONE
        }
        h.itemView.setOnClickListener { onClick(b) }
    }

    override fun getItemCount() = books.size

    fun update(newBooks: List<Book>) {
        books = newBooks
        notifyDataSetChanged()
    }

    /** «Cargar más»: agrega al final sin perder lo anterior. */
    fun append(more: List<Book>) {
        if (more.isEmpty()) return
        val start = books.size
        books = books + more
        notifyItemRangeInserted(start, more.size)
    }

    /** Foto de la lista actual (para tests y deduplicado). */
    fun snapshot(): List<Book> = books
}
