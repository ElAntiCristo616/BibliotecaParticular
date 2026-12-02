package com.elanticristo616.bibliotecaparticular.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import com.foobnix.pdf.info.R
import com.elanticristo616.bibliotecaparticular.data.SettingsStore
import com.elanticristo616.bibliotecaparticular.data.SharedPrefsStore

class SettingsFragment : Fragment() {
    private lateinit var settings: SettingsStore

    override fun onCreateView(inf: LayoutInflater, c: ViewGroup?, b: Bundle?): View? {
        val v = inf.inflate(R.layout.fragment_settings, c, false)
        settings = SettingsStore(SharedPrefsStore(requireContext()))

        val sw = v.findViewById<Switch>(R.id.switchDark)
        sw.isChecked = settings.darkMode
        sw.setOnCheckedChangeListener { _, checked ->
            settings.darkMode = checked
            AppCompatDelegate.setDefaultNightMode(
                if (checked) AppCompatDelegate.MODE_NIGHT_YES
                else AppCompatDelegate.MODE_NIGHT_NO
            )
            requireActivity().recreate()
        }

        // El tamaño de letra se ajusta dentro del lector.

        // Versión real tomada del paquete, no un texto fijo.
        val about = v.findViewById<TextView>(R.id.aboutText)
        val version = try {
            requireContext().packageManager
                .getPackageInfo(requireContext().packageName, 0).versionName
        } catch (_: Exception) { null }
        about.text = if (version.isNullOrBlank()) "Biblioteca Particular"
            else "Biblioteca Particular\nVersión $version"

        return v
    }
}
