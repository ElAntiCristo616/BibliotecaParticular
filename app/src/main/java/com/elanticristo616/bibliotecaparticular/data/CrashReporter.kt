package com.elanticristo616.bibliotecaparticular.data

import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Guarda el error cuando la app se cierra sola y permite compartirlo al volver a abrir.
 * El reporte se guarda en dos lugares: dentro del almacenamiento de la app (filesDir)
 * y en el almacenamiento externo de la app (Android/data/.../files), visible desde el
 * administrador de archivos sin abrir la app.
 */
object CrashReporter {
    const val FILE_NAME = "ultimo_error.txt"
    private const val MAX_CHARS = 8000

    /** Instala el manejador global. Debe llamarse lo antes posible al arrancar la app. */
    @JvmStatic
    fun install(filesDir: File, externalDir: File?, versionName: String) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                saveReport(filesDir, externalDir, formatReport(thread.name, throwable, versionName))
            } catch (_: Exception) {
                // Si no se puede guardar el reporte, no estorbar el cierre normal.
            }
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    /** Sin versión ni copia externa (para tests). */
    fun install(filesDir: File) = install(filesDir, null, "desconocida")

    /** Texto del reporte de un cierre. Visible para tests. */
    fun formatReport(threadName: String, throwable: Throwable, versionName: String = "desconocida"): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return buildString {
            append("Biblioteca Particular\n")
            append("Versión: ").append(versionName).append("\n")
            append("Fecha: ")
                .append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                .append("\n")
            append("Hilo: ").append(threadName).append("\n\n")
            append(sw.toString())
        }
    }

    /** Guarda el reporte (recortado) en el almacenamiento de la app. Visible para tests. */
    fun saveReport(filesDir: File, report: String) {
        saveReport(filesDir, null, report)
    }

    /** Guarda el reporte en filesDir y, si se puede, también en el almacenamiento externo. */
    fun saveReport(filesDir: File, externalDir: File?, report: String) {
        val text = report.take(MAX_CHARS)
        File(filesDir, FILE_NAME).writeText(text)
        try {
            if (externalDir != null) {
                externalDir.mkdirs()
                File(externalDir, FILE_NAME).writeText(text)
            }
        } catch (_: Exception) {
            // El almacenamiento externo puede no estar disponible; el reporte interno basta.
        }
    }

    /** Reporte guardado del último cierre, o null si no hubo cierre guardado. */
    fun pendingCrash(filesDir: File): String? {
        val f = File(filesDir, FILE_NAME)
        return if (f.exists()) f.readText() else null
    }

    /** Reporte guardado en el almacenamiento externo, o null si no hay. */
    fun pendingCrashExternal(externalDir: File?): String? {
        if (externalDir == null) return null
        val f = File(externalDir, FILE_NAME)
        return if (f.exists()) f.readText() else null
    }

    /** Borra el reporte guardado (interno y externo). */
    fun clear(filesDir: File, externalDir: File? = null) {
        File(filesDir, FILE_NAME).delete()
        try {
            externalDir?.let { File(it, FILE_NAME).delete() }
        } catch (_: Exception) {
        }
    }
}
