package com.elanticristo616.bibliotecaparticular.data

import android.content.Context
import org.json.JSONArray
import java.io.File

data class BundledBook(
    val slug: String,
    val title: String,
    val author: String,
    val lang: String
) {
    val key: String get() = "pack-$slug"
    val assetPath: String get() = "pack/$slug.epub"
    val fileName: String get() = "pack_$slug.epub"
}

/** Libros que vienen DENTRO de la app (assets/pack/): se leen sin internet y
 *  sin descargar nada. El manifiesto (assets/pack/manifest.json) es el que
 *  manda: solo se registran los libros que de verdad están en el APK. */
object BundledBooks {

    /** Manifiesto del pack, o lista vacía si el APK no lo trae. */
    fun manifest(context: Context): List<BundledBook> {
        return try {
            val text = context.assets.open("pack/manifest.json")
                .bufferedReader().use { it.readText() }
            val arr = JSONArray(text)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val slug = o.optString("slug", "")
                val title = o.optString("title", "")
                if (slug.isBlank() || title.isBlank()) return@mapNotNull null
                BundledBook(slug, title, o.optString("author", ""), o.optString("lang", ""))
            }
        } catch (_: Exception) { emptyList() }
    }

    /** Copia un ePub de assets a un archivo. Visible para tests. */
    fun copyAsset(context: Context, assetPath: String, dest: File): Boolean {
        return try {
            dest.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            }
            dest.exists() && dest.length() > 0
        } catch (_: Exception) { false }
    }

    /** Registra el pack en Biblioteca: copia cada ePub a filesDir/books/ (si
     *  aún no está) y lo anota en LibraryStore como incluido en la app. Es
     *  idempotente: en cada arranque repara lo que falte sin duplicar. Debe
     *  llamarse en un hilo de fondo (copiar ~30 MB tarda unos segundos). */
    @JvmStatic
    fun registerIfNeeded(context: Context) {
        try {
            val store = LibraryStore(File(context.filesDir, "library.json"))
            val dir = File(context.filesDir, "books")
            for (b in manifest(context)) {
                val dest = File(dir, b.fileName)
                val existing = store.find(b.key)
                if (existing != null && File(existing.localPath).exists()) continue
                if (!dest.exists() && !copyAsset(context, b.assetPath, dest)) continue
                if (!FileMagic.matches(dest, "epub")) {
                    dest.delete()
                    continue
                }
                store.addOrUpdate(
                    DownloadedBook(
                        key = b.key, title = b.title, author = b.author,
                        format = "epub", localPath = dest.absolutePath,
                        coverUrl = null, bundled = true
                    )
                )
            }
        } catch (_: Exception) {
            // El pack jamás debe romper el arranque de la app.
        }
    }
}
