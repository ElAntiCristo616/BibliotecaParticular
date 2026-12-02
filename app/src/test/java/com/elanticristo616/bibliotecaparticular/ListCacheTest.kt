package com.elanticristo616.bibliotecaparticular

import com.elanticristo616.bibliotecaparticular.data.Book
import com.elanticristo616.bibliotecaparticular.data.ListCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class ListCacheTest {
    private fun book(key: String) = Book(
        key = key, source = "gutenberg", title = "Título $key",
        author = "Autor", summary = "Resumen", coverUrl = "https://ejemplo.com/c.jpg",
        epubUrl = "https://ejemplo.com/b.epub", pdfUrl = null,
        openLibraryUrl = null, hasFreeFullText = true, iaId = "archivo123"
    )

    @Test fun guardarYCargar_devuelveLaMismaLista() {
        val dir = Files.createTempDirectory("listcache").toFile()
        val books = listOf(book("gutenberg-2000"), book("gutenberg-1342"))
        ListCache.save(dir, "para_ti", books)
        val loaded = ListCache.load(dir, "para_ti")
        assertEquals(2, loaded.size)
        assertEquals("gutenberg-2000", loaded[0].key)
        assertEquals("Título gutenberg-2000", loaded[0].title)
        assertEquals("archivo123", loaded[0].iaId)
        assertEquals("https://ejemplo.com/b.epub", loaded[1].epubUrl)
    }

    @Test fun sinArchivoGuardado_devuelveVacio() {
        val dir = Files.createTempDirectory("listcache").toFile()
        assertTrue(ListCache.load(dir, "clasicos").isEmpty())
    }

    @Test fun archivoRoto_devuelveVacioSinLanzar() {
        val dir = Files.createTempDirectory("listcache").toFile()
        val cacheDir = java.io.File(dir, "list_cache").apply { mkdirs() }
        java.io.File(cacheDir, "poesia.json").writeText("esto no es json {")
        assertTrue(ListCache.load(dir, "poesia").isEmpty())
    }

    @Test fun fuenteInsegura_noGuardaNiCarga() {
        val dir = Files.createTempDirectory("listcache").toFile()
        ListCache.save(dir, "../fuera", listOf(book("gutenberg-1")))
        assertTrue(ListCache.load(dir, "../fuera").isEmpty())
        assertTrue(java.io.File(dir, "list_cache").listFiles()?.isEmpty() ?: true)
    }

    @Test fun guardarDosVeces_sobrescribe() {
        val dir = Files.createTempDirectory("listcache").toFile()
        ListCache.save(dir, "espanol", listOf(book("gutenberg-1")))
        ListCache.save(dir, "espanol", listOf(book("gutenberg-2"), book("gutenberg-3")))
        assertEquals(2, ListCache.load(dir, "espanol").size)
    }
}
