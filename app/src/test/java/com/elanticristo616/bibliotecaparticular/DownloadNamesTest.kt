package com.elanticristo616.bibliotecaparticular

import com.elanticristo616.bibliotecaparticular.data.DownloadNames
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadNamesTest {
    @Test fun gutenbergKey_becomesEpubFile() {
        assertEquals("gutenberg_2000.epub", DownloadNames.safeFileName("gutenberg-2000", "epub"))
    }

    @Test fun openLibraryKey_becomesPdfFile() {
        assertEquals("ol_works_ol123w.pdf", DownloadNames.safeFileName("ol-/works/OL123W", "pdf"))
    }

    @Test fun weirdChars_areSanitized() {
        assertEquals("libro.epub", DownloadNames.safeFileName("!!!", "epub"))
        assertEquals("a_b.epub", DownloadNames.safeFileName("A B", "epub"))
    }
}
