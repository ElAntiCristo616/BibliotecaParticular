package com.elanticristo616.bibliotecaparticular.ui

import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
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
        CrashReporter.install(filesDir)
        settings = SettingsStore(SharedPrefsStore(this))
        AppCompatDelegate.setDefaultNightMode(
            if (settings.darkMode) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        CrashReporter.pendingCrash(filesDir)?.let { report -> showCrashDialog(report) }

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

    /** Si la app se cerró la última vez, muestra el error guardado con opción de compartirlo. */
    private fun showCrashDialog(report: String) {
        val intro = TextView(this).apply {
            text = "La app se cerró la última vez. Este es el error que se guardó. Puedes compartirlo para que lo revisen."
            textSize = 14f
            setPadding(48, 32, 48, 16)
        }
        val body = TextView(this).apply {
            text = report.take(3000)
            textSize = 11f
            setPadding(48, 8, 48, 32)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(intro)
            addView(body)
        }
        val scroll = ScrollView(this).apply { addView(content) }
        AlertDialog.Builder(this)
            .setTitle("La app se cerró")
            .setView(scroll)
            .setPositiveButton("Compartir") { _, _ ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, report)
                }
                startActivity(Intent.createChooser(intent, "Compartir error"))
                CrashReporter.clear(filesDir)
            }
            .setNegativeButton("Cerrar") { _, _ -> CrashReporter.clear(filesDir) }
            .setOnDismissListener { CrashReporter.clear(filesDir) }
            .show()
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
