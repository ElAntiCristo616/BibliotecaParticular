package com.elanticristo616.bibliotecaparticular.ui

import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import com.elanticristo616.bibliotecaparticular.R
import com.elanticristo616.bibliotecaparticular.data.CrashReporter
import com.elanticristo616.bibliotecaparticular.data.SettingsStore
import com.elanticristo616.bibliotecaparticular.data.SharedPrefsStore

class MainActivity : AppCompatActivity() {
    private lateinit var settings: SettingsStore
    private var currentTab = 0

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

    fun selectTab(index: Int) {
        currentTab = index
        val frag: Fragment = when (index) {
            1 -> SearchFragment()
            2 -> LibraryFragment()
            3 -> SettingsFragment()
            else -> HomeFragment()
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
