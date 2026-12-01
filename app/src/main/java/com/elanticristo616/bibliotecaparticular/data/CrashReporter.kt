package com.elanticristo616.bibliotecaparticular.data

import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Guarda el error cuando la app se cierra sola y permite compartirlo al volver a abrir.
 * El reporte se guarda solo dentro del almacenamiento de la app.
 */
object CrashReporter {
    const val FILE_NAME = "ultimo_error.txt"
    private const val MAX_CHARS = 8000

    /** Instala el manejador global. Debe llamarse lo antes posible al arrancar la app. */
    fun install(filesDir: File) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                saveReport(filesDir, formatReport(thread.name, throwable))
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

    /** Texto del reporte de un cierre. Visible para tests. */
    fun formatReport(threadName: String, throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return buildString {
            append("Biblioteca Particular\n")
            append("Fecha: ")
                .append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                .append("\n")
            append("Hilo: ").append(threadName).append("\n\n")
            append(sw.toString())
        }
    }

    /** Guarda el reporte (recortado) en el almacenamiento de la app. Visible para tests. */
    fun saveReport(filesDir: File, report: String) {
        File(filesDir, FILE_NAME).writeText(report.take(MAX_CHARS))
    }

    /** Reporte guardado del último cierre, o null si no hubo cierre guardado. */
    fun pendingCrash(filesDir: File): String? {
        val f = File(filesDir, FILE_NAME)
        return if (f.exists()) f.readText() else null
    }

    /** Borra el reporte guardado. */
    fun clear(filesDir: File) {
        File(filesDir, FILE_NAME).delete()
    }
}
