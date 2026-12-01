package com.elanticristo616.bibliotecaparticular.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.elanticristo616.bibliotecaparticular.data.CrashReporter

/**
 * Pantalla mínima que muestra el error guardado del último cierre.
 * Es una Activity plana (sin AppCompat, sin tema DayNight, sin layout XML):
 * si el cierre fue al aplicar el tema o al crear MainActivity, esta
 * pantalla sigue pudiendo mostrarse y el usuario puede compartir el error.
 * Se abre desde MainActivity ANTES de inflar el layout principal cuando
 * hay un reporte pendiente.
 */
class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = CrashReporter.pendingCrash(filesDir)
            ?: CrashReporter.pendingCrashExternal(getExternalFilesDir(null))
            ?: "No se encontró el reporte del error."

        val title = TextView(this).apply {
            text = "La app se cerró"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.BLACK)
            setPadding(48, 48, 48, 16)
        }
        val intro = TextView(this).apply {
            text = "La app se cerró la última vez. Este es el error que se guardó. " +
                "Puedes compartirlo para que lo revisen. " +
                "También está guardado como ultimo_error.txt en el almacenamiento de la app."
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(48, 0, 48, 16)
        }
        val body = TextView(this).apply {
            text = report.take(6000)
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.BLACK)
            setPadding(48, 8, 48, 32)
        }
        val scroll = ScrollView(this).apply {
            addView(body)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        val btnShare = Button(this).apply {
            text = "Compartir"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, report)
                }
                startActivity(Intent.createChooser(intent, "Compartir error"))
                clearAndFinish()
            }
        }
        val btnClose = Button(this).apply {
            text = "Cerrar"
            setOnClickListener { clearAndFinish() }
        }
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(48, 16, 48, 48)
            addView(btnShare, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(btnClose, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            addView(title)
            addView(intro)
            addView(scroll)
            addView(buttons)
        }
        setContentView(root)
    }

    private fun clearAndFinish() {
        CrashReporter.clear(filesDir, getExternalFilesDir(null))
        finish()
    }
}
