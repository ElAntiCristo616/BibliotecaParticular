package com.elanticristo616.bibliotecaparticular.data

/** Un género del menú lateral: etiqueta en español y la consulta que lo
 *  alimenta. Todos los géneros de Open Library llevan el filtro
 *  ebook_access:public (verificado en vivo: así todo lo que sale en el
 *  feed se puede descargar). «En español» viene de Archive.org
 *  (language:spa en la colección opensource). */
data class Genre(
    val label: String,
    val key: String,
    val olQuery: String? = null,
    val iaSpanish: Boolean = false
) {
    /** Clave de caché (ListCache solo guarda la primera página). */
    val cacheKey: String get() = if (key == "para_ti") "para_ti" else "genero_$key"
}

object Genres {
    val ALL = Genre("Para ti", "para_ti", "ebook_access:public")

    val LIST: List<Genre> = listOf(
        ALL,
        Genre("Fantasía", "fantasia", "subject:fantasy AND ebook_access:public"),
        Genre("Romance", "romance", "subject:romance AND ebook_access:public"),
        Genre("Terror", "terror", "subject:horror AND ebook_access:public"),
        Genre("Ciencia ficción", "ciencia_ficcion", "subject:science_fiction AND ebook_access:public"),
        Genre("Misterio", "misterio", "subject:mystery AND ebook_access:public"),
        Genre("Aventura", "aventura", "subject:adventure AND ebook_access:public"),
        Genre("Poesía", "poesia", "subject:poetry AND ebook_access:public"),
        Genre("Clásicos", "clasicos", "subject:classics AND ebook_access:public"),
        Genre("Historia", "historia", "subject:history AND ebook_access:public"),
        Genre("Biografía", "biografia", "subject:biography AND ebook_access:public"),
        Genre("Infantil", "infantil", "subject:children AND ebook_access:public"),
        Genre("Teatro", "teatro", "subject:drama AND ebook_access:public"),
        Genre("Filosofía", "filosofia", "subject:philosophy AND ebook_access:public"),
        Genre("Religión", "religion", "subject:religion AND ebook_access:public"),
        Genre("Ciencia", "ciencia", "subject:science AND ebook_access:public"),
        Genre("Crimen", "crimen", "subject:crime AND ebook_access:public"),
        Genre("Suspenso", "suspenso", "subject:thriller AND ebook_access:public"),
        Genre("Humor", "humor", "subject:humor AND ebook_access:public"),
        Genre("Cómics", "comics", "subject:comics AND ebook_access:public"),
        Genre("Juvenil", "juvenil", "subject:young_adult AND ebook_access:public"),
        Genre("En español", "espanol", iaSpanish = true)
    )

    fun byKey(key: String): Genre = LIST.firstOrNull { it.key == key } ?: ALL
}
