package com.elanticristo616.bibliotecaparticular.ui

import android.os.Bundle
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import com.elanticristo616.bibliotecaparticular.R
import com.elanticristo616.bibliotecaparticular.data.SettingsStore
import com.elanticristo616.bibliotecaparticular.data.SharedPrefsStore

class MainActivity : AppCompatActivity() {
    private lateinit var settings: SettingsStore
    private var currentTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        settings = SettingsStore(SharedPrefsStore(this))
        AppCompatDelegate.setDefaultNightMode(
            if (settings.darkMode) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
        super.onCreate(savedInstanceState)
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
