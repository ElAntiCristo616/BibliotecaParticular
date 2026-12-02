package com.elanticristo616.bibliotecaparticular.ui

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import com.foobnix.pdf.info.R
import com.elanticristo616.bibliotecaparticular.data.CrashReporter
import com.elanticristo616.bibliotecaparticular.data.Genres
import com.elanticristo616.bibliotecaparticular.data.SettingsStore
import com.elanticristo616.bibliotecaparticular.data.SharedPrefsStore

class MainActivity : AppCompatActivity() {
    private lateinit var settings: SettingsStore
    private var currentTab = 0
    private var currentGenreKey = "para_ti"
    private lateinit var drawer: DrawerLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        // El modo de noche se fija ANTES de super.onCreate para que el tema
        // correcto se aplique al inflar. CrashReporter ya está instalado en
        // BibliotecaApp, antes que cualquier activity.
        settings = SettingsStore(SharedPrefsStore(this))
        AppCompatDelegate.setDefaultNightMode(
            if (settings.darkMode) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
        super.onCreate(savedInstanceState)

        // Si la app se cerró la última vez, se muestra la pantalla mínima del
        // error ANTES de inflar el layout principal: si el cierre fue al
        // inflar, así el usuario igual ve el error guardado y puede compartirlo.
        // CrashActivity es una Activity plana, sin AppCompat ni tema DayNight.
        if (CrashReporter.pendingCrash(filesDir) != null ||
            CrashReporter.pendingCrashExternal(getExternalFilesDir(null)) != null
        ) {
            startActivity(Intent(this, CrashActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)

        drawer = findViewById(R.id.drawerLayout)
        currentGenreKey = savedInstanceState?.getString("genre_key") ?: "para_ti"
        buildGenreDrawer()

        findViewById<TextView>(R.id.btnMenu).setOnClickListener {
            drawer.openDrawer(Gravity.START)
        }
        findViewById<ImageButton>(R.id.btnTheme).setOnClickListener { toggleTheme() }
        findViewById<TextView>(R.id.headerSearch).setOnClickListener { selectTab(1) }

        val tabs = listOf(
            R.id.navHome to 0, R.id.navSearch to 1,
            R.id.navLibrary to 2, R.id.navSettings to 3
        )
        tabs.forEach { (id, index) ->
            findViewById<LinearLayout>(id).setOnClickListener { selectTab(index) }
        }
        if (savedInstanceState == null) selectTab(0)
        updateThemeIcon()
    }

    private fun toggleTheme() {
        settings.darkMode = !settings.darkMode
        AppCompatDelegate.setDefaultNightMode(
            if (settings.darkMode) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
        updateThemeIcon()
        recreate()
    }

    private fun updateThemeIcon() {
        findViewById<ImageButton>(R.id.btnTheme)
            .setImageResource(if (settings.darkMode) R.drawable.ic_sun else R.drawable.ic_moon)
    }

    /** Barra lateral con todos los géneros: al tocar uno se filtra el
     *  feed de Inicio por ese género (desde la página 1). */
    private fun buildGenreDrawer() {
        val container = findViewById<LinearLayout>(R.id.drawerGenres)
        container.removeAllViews()
        for (genre in Genres.LIST) {
            val item = TextView(this).apply {
                text = genre.label
                textSize = 16f
                setPadding(8, 24, 8, 24)
                isClickable = true
                isFocusable = true
                setOnClickListener { applyGenre(genre.key) }
            }
            container.addView(item)
        }
        markSelectedGenre()
    }

    private fun markSelectedGenre() {
        val container = findViewById<LinearLayout>(R.id.drawerGenres)
        for (i in 0 until container.childCount) {
            val item = container.getChildAt(i) as? TextView ?: continue
            val selected = Genres.LIST.getOrNull(i)?.key == currentGenreKey
            item.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            item.setTextColor(
                if (selected) getColor(R.color.accent) else getColor(R.color.text)
            )
        }
    }

    private fun applyGenre(genreKey: String) {
        currentGenreKey = genreKey
        markSelectedGenre()
        drawer.closeDrawer(Gravity.START)
        selectTab(0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("genre_key", currentGenreKey)
    }

    fun selectTab(index: Int) {
        currentTab = index
        val frag: Fragment = when (index) {
            1 -> SearchFragment()
            2 -> LibraryFragment()
            3 -> SettingsFragment()
            else -> HomeFragment.newInstance(currentGenreKey)
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, frag).commit()
        listOf(R.id.navHome, R.id.navSearch, R.id.navLibrary, R.id.navSettings)
            .forEachIndexed { i, id ->
                findViewById<LinearLayout>(id).alpha = if (i == index) 1.0f else 0.55f
            }
    }

    override fun onResume() {
        super.onResume()
        if (currentTab == 2) selectTab(2)
    }
}
