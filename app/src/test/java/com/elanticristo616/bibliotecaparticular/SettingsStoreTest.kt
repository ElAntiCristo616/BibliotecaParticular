package com.elanticristo616.bibliotecaparticular

import com.elanticristo616.bibliotecaparticular.data.FontSize
import com.elanticristo616.bibliotecaparticular.data.InMemoryPrefsStore
import com.elanticristo616.bibliotecaparticular.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStoreTest {
    @Test fun darkMode_defaultsToLight_andPersistsToggle() {
        val store = SettingsStore(InMemoryPrefsStore())
        assertFalse(store.darkMode) // claro por defecto, como el mockup
        store.darkMode = true
        assertTrue(store.darkMode)
        // una segunda instancia sobre el mismo almacén lo recuerda
        val prefs = InMemoryPrefsStore()
        prefs.putBoolean("dark_mode", true)
        assertTrue(SettingsStore(prefs).darkMode)
    }

    @Test fun fontSize_defaultsMedium_andPersists() {
        val prefs = InMemoryPrefsStore()
        val store = SettingsStore(prefs)
        assertEquals(FontSize.MEDIUM, store.fontSize)
        store.fontSize = FontSize.LARGE
        assertEquals(FontSize.LARGE, SettingsStore(prefs).fontSize)
        assertEquals(22, FontSize.LARGE.cssPx)
        assertEquals(15, FontSize.SMALL.cssPx)
    }
}
