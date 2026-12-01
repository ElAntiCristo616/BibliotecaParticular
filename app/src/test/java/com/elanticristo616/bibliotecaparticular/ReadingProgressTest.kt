package com.elanticristo616.bibliotecaparticular

import com.elanticristo616.bibliotecaparticular.data.DownloadedBook
import com.elanticristo616.bibliotecaparticular.data.LibraryStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ReadingProgressTest {
    private fun tmpStore(): LibraryStore {
        val dir = Files.createTempDirectory("biblio-test").toFile()
        return LibraryStore(File(dir, "library.json"))
    }

    @Test fun epubProgress_isChapterBased() {
        val b = DownloadedBook("gutenberg-2000", "Don Quijote", "Cervantes", "epub", "/tmp/x.epub", null,
            epubChapter = 4, epubTotalChapters = 9)
        assertEquals(50, b.progressPercent())
    }

    @Test fun pdfProgress_isPageBased() {
        val b = DownloadedBook("gutenberg-2000", "Don Quijote", "Cervantes", "pdf", "/tmp/x.pdf", null,
            pdfPage = 9, pdfTotalPages = 10)
        assertEquals(100, b.progressPercent())
    }

    @Test fun position_saveAndRestore_roundTrips() {
        val store = tmpStore()
        store.addOrUpdate(DownloadedBook("gutenberg-84", "Frankenstein", "Shelley", "epub", "/tmp/f.epub", null,
            epubTotalChapters = 24))
        store.updatePosition("gutenberg-84") { it.copy(epubChapter = 7, epubScrollY = 320) }
        val back = store.find("gutenberg-84")!!
        assertEquals(7, back.epubChapter)
        assertEquals(320, back.epubScrollY)
        assertEquals(24, back.epubTotalChapters)
        assertTrue(back.progressPercent() in 1..99)
    }

    @Test fun remove_deletesEntry() {
        val store = tmpStore()
        store.addOrUpdate(DownloadedBook("k", "T", "A", "pdf", "/tmp/x.pdf", null))
        store.remove("k")
        assertNull(store.find("k"))
        assertTrue(store.all().isEmpty())
    }
}
