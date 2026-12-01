package com.elanticristo616.bibliotecaparticular.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import com.elanticristo616.bibliotecaparticular.R
import com.elanticristo616.bibliotecaparticular.data.FontSize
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

        val group = v.findViewById<RadioGroup>(R.id.fontSizeGroup)
        when (settings.fontSize) {
            FontSize.SMALL -> v.findViewById<RadioButton>(R.id.fontSmall).isChecked = true
            FontSize.LARGE -> v.findViewById<RadioButton>(R.id.fontLarge).isChecked = true
            else -> v.findViewById<RadioButton>(R.id.fontMedium).isChecked = true
        }
        group.setOnCheckedChangeListener { _, id ->
            settings.fontSize = when (id) {
                R.id.fontSmall -> FontSize.SMALL
                R.id.fontLarge -> FontSize.LARGE
                else -> FontSize.MEDIUM
            }
        }

        v.findViewById<TextView>(R.id.aboutStandardEbooks).setOnClickListener {
            val i = Intent(requireContext(), WebViewActivity::class.java)
            i.putExtra("url", "https://standardebooks.org")
            i.putExtra("title", "Standard Ebooks")
            startActivity(i)
        }
        return v
    }
}
