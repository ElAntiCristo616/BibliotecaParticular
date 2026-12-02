package com.elanticristo616.bibliotecaparticular

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.foobnix.OpenerActivity
import org.junit.Assert.assertTrue
import java.io.File
import java.util.Collections

/**
 * Abre un ePub con el lector de Librera por OpenerActivity (ACTION_VIEW) y
 * verifica que el lector quedó en primer plano.
 *
 * OpenerActivity de Librera es un trampolín: en cuanto el lector se
 * abre, ella se cierra sola en onPause/onStop (isRememberMode=true, no
 * muestra el diálogo de modo), así que NO se puede esperar a que ella
 * llegue a RESUMED con ActivityScenario: eso tira IllegalStateException
 * porque ya fue destruida. Lo que se observa es qué activity llega a
 * RESUMED: si el lector se abrió, una activity del lector es la última
 * en RESUMED y sigue ahí después de esperar. El lector de un ePub es
 * HorizontalViewActivity (modo libro) o VerticalViewActivity (modo
 * desplazamiento), según el modo de lectura recordado.
 */
fun abreLectorYVerifica(ctx: Context, dest: File, esperaMs: Long = 10000) {
    val resumed = Collections.synchronizedList(mutableListOf<String>())
    val callbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(a: Activity) { resumed.add(a.javaClass.name) }
        override fun onActivityCreated(a: Activity, b: Bundle?) {}
        override fun onActivityStarted(a: Activity) {}
        override fun onActivityPaused(a: Activity) {}
        override fun onActivityStopped(a: Activity) {}
        override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
        override fun onActivityDestroyed(a: Activity) {}
    }
    val app = ctx.applicationContext as Application
    app.registerActivityLifecycleCallbacks(callbacks)
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.fromFile(dest), "application/epub+zip")
            setClass(ctx, OpenerActivity::class.java)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
        Thread.sleep(esperaMs)
        // Activities del lector de Librera (ePub y PDF).
        fun esLector(nombre: String) = nombre.endsWith("VerticalViewActivity")
            || nombre.endsWith("HorizontalViewActivity")
            || nombre.endsWith("MuPDFActivity")
        assertTrue(
            "El lector de Librera no se abrió: activities que llegaron a RESUMED: $resumed",
            resumed.any { esLector(it) }
        )
        assertTrue(
            "El lector se abrió pero ya no está en primer plano: $resumed",
            resumed.lastOrNull()?.let { esLector(it) } == true
        )
    } finally {
        app.unregisterActivityLifecycleCallbacks(callbacks)
    }
}
