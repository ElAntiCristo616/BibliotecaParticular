package com.elanticristo616.bibliotecaparticular.data

import org.json.JSONArray
import java.io.File

/** Caché local de listas por categoría: el Inicio muestra lo guardado al
 *  instante y refresca en segundo plano, así un toque no vuelve a esperar
 *  a la red. Un archivo roto o ausente devuelve lista vacía, jamás cierra
 *  la app. Claves: para_ti y genero_<slug> (un género por clave). */
object ListCache {
    private val SAFE = Regex("^[a-z0-9_]+$")

    private fun cacheFile(filesDir: File, source: String): File? {
        if (!SAFE.matches(source)) return null
        return File(File(filesDir, "list_cache").apply { mkdirs() }, "$source.json")
    }

    fun save(filesDir: File, source: String, books: List<Book>) {
        val file = cacheFile(filesDir, source) ?: return
        val arr = JSONArray()
        books.forEach { arr.put(it.toJson()) }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(arr.toString())
        if (file.exists()) file.delete()
        tmp.renameTo(file)
    }

    fun load(filesDir: File, source: String): List<Book> {
        val file = cacheFile(filesDir, source) ?: return emptyList()
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { Book.fromJson(arr.optJSONObject(it)) }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
