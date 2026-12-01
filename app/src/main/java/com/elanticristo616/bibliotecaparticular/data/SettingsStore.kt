package com.elanticristo616.bibliotecaparticular.data

import android.content.Context
import android.content.SharedPreferences

interface PrefsStore {
    fun getBoolean(key: String, def: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getString(key: String, def: String): String
    fun putString(key: String, value: String)
}

class SharedPrefsStore(context: Context) : PrefsStore {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("biblioteca_prefs", Context.MODE_PRIVATE)
    override fun getBoolean(key: String, def: Boolean) = prefs.getBoolean(key, def)
    override fun putBoolean(key: String, value: Boolean) { prefs.edit().putBoolean(key, value).apply() }
    override fun getString(key: String, def: String) = prefs.getString(key, def) ?: def
    override fun putString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
}

class InMemoryPrefsStore : PrefsStore {
    private val map = mutableMapOf<String, Any>()
    override fun getBoolean(key: String, def: Boolean) = map[key] as? Boolean ?: def
    override fun putBoolean(key: String, value: Boolean) { map[key] = value }
    override fun getString(key: String, def: String) = map[key] as? String ?: def
    override fun putString(key: String, value: String) { map[key] = value }
}

enum class FontSize(val label: String, val cssPx: Int) {
    SMALL("Pequeña", 15), MEDIUM("Mediana", 18), LARGE("Grande", 22);
    companion object {
        fun fromName(name: String): FontSize = values().find { it.name == name } ?: MEDIUM
    }
}

/** Ajustes persistentes: modo oscuro y tamaño de letra del lector. */
class SettingsStore(private val store: PrefsStore) {
    var darkMode: Boolean
        get() = store.getBoolean("dark_mode", false)
        set(v) = store.putBoolean("dark_mode", v)

    var fontSize: FontSize
        get() = FontSize.fromName(store.getString("font_size", FontSize.MEDIUM.name))
        set(v) = store.putString("font_size", v.name)
}
