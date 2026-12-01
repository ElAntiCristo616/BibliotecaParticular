package com.elanticristo616.bibliotecaparticular

import com.elanticristo616.bibliotecaparticular.data.CrashReporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashReporterTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun pendingCrashEsNullSinArchivo() {
        assertNull(CrashReporter.pendingCrash(tmp.root))
    }

    @Test
    fun guardarYLeerReporte() {
        CrashReporter.saveReport(tmp.root, "Error de prueba\nlinea 2")
        val leido = CrashReporter.pendingCrash(tmp.root)
        assertEquals("Error de prueba\nlinea 2", leido)
    }

    @Test
    fun clearBorraElReporte() {
        CrashReporter.saveReport(tmp.root, "Error de prueba")
        CrashReporter.clear(tmp.root)
        assertNull(CrashReporter.pendingCrash(tmp.root))
    }

    @Test
    fun reporteLargoSeRecorta() {
        val largo = "x".repeat(20000)
        CrashReporter.saveReport(tmp.root, largo)
        val leido = CrashReporter.pendingCrash(tmp.root)!!
        assertTrue(leido.length <= 8000)
        assertEquals(8000, leido.length)
    }

    @Test
    fun formatReportIncluyeNombreYError() {
        val t = RuntimeException("fallo de prueba")
        val reporte = CrashReporter.formatReport("main", t)
        assertTrue(reporte.contains("Biblioteca Particular"))
        assertTrue(reporte.contains("Hilo: main"))
        assertTrue(reporte.contains("fallo de prueba"))
        assertTrue(reporte.contains("RuntimeException"))
    }
}
