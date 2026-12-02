package com.elanticristo616.bibliotecaparticular

import android.app.Application
import com.elanticristo616.bibliotecaparticular.data.BundledBooks
import com.elanticristo616.bibliotecaparticular.data.CrashReporter

/** Application propia: instala el CrashReporter ANTES que cualquier activity. */
class BibliotecaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val version = try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName ?: "desconocida"
        } catch (_: Exception) {
            "desconocida"
        }
        CrashReporter.install(filesDir, getExternalFilesDir(null), version)
        // Pack sin internet: registra los libros que vienen dentro del APK.
        Thread { BundledBooks.registerIfNeeded(this) }.start()
    }
}
