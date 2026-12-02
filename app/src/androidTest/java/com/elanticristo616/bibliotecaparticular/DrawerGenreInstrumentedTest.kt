package com.elanticristo616.bibliotecaparticular

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.recyclerview.widget.RecyclerView
import com.elanticristo616.bibliotecaparticular.data.ApiClient
import com.elanticristo616.bibliotecaparticular.ui.BookAdapter
import com.elanticristo616.bibliotecaparticular.ui.MainActivity
import com.foobnix.pdf.info.R
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

/**
 * Barra lateral de géneros: abrir el drawer, tocar «Fantasía» y comprobar
 * que el feed cambia (título del Inicio + lista con libros) y que
 * «Cargar más» agrega una página sin duplicados ni perder lo anterior.
 * Si el emulador no tiene internet el test se SALTA (Assume) y hay que
 * reportarlo como no corrido, nunca como éxito.
 */
@RunWith(AndroidJUnit4::class)
class DrawerGenreInstrumentedTest {

    private fun itemCount(scenario: ActivityScenario<MainActivity>): Int {
        val n = AtomicInteger(-1)
        scenario.onActivity { activity ->
            val rv = activity.findViewById<RecyclerView>(R.id.recyclerPopular)
            n.set(rv?.adapter?.itemCount ?: -1)
        }
        return n.get()
    }

    private fun itemKeys(scenario: ActivityScenario<MainActivity>): List<String> {
        val keys = mutableListOf<String>()
        scenario.onActivity { activity ->
            val rv = activity.findViewById<RecyclerView>(R.id.recyclerPopular)
            val adapter = rv?.adapter as? BookAdapter
            keys.addAll(adapter?.snapshot()?.map { it.key } ?: emptyList())
        }
        return keys
    }

    private fun waitUntil(timeoutMs: Long, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (check()) return true
            Thread.sleep(500)
        }
        return check()
    }

    @Test
    fun drawer_tocarGenero_filtraYPagina() {
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        Assume.assumeTrue(
            "El emulador no tiene internet: test de drawer no corrido",
            ApiClient.isOnline(ctx)
        )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.moveToState(Lifecycle.State.RESUMED)
            // Esperar a que el feed «Para ti» cargue.
            assertTrue(
                "El feed «Para ti» no cargó en 60 s",
                waitUntil(60_000) { itemCount(scenario) > 0 }
            )
            val antes = itemKeys(scenario)
            assertTrue("El feed «Para ti» está vacío", antes.isNotEmpty())

            // Abrir la barra lateral y tocar «Fantasía».
            onView(withId(R.id.btnMenu)).perform(click())
            Thread.sleep(1000) // animación del drawer
            onView(withText("Fantasía")).perform(click())
            Thread.sleep(1000)
            onView(withId(R.id.homeSectionTitle)).check(matches(withText("Fantasía")))
            assertTrue(
                "La lista no cambió al tocar «Fantasía»",
                waitUntil(60_000) { itemCount(scenario) > 0 && itemKeys(scenario) != antes }
            )
            val pagina1 = itemKeys(scenario)
            assertTrue("Fantasía no trajo libros", pagina1.isNotEmpty())
            assertEqualsSinDuplicados(pagina1)

            // «Cargar más»: la lista crece sin duplicados y sin perder la página 1.
            onView(withId(R.id.btnLoadMore)).check(matches(isDisplayed()))
            onView(withId(R.id.btnLoadMore)).perform(click())
            assertTrue(
                "«Cargar más» no agregó libros en 60 s",
                waitUntil(60_000) { itemCount(scenario) > pagina1.size }
            )
            val todas = itemKeys(scenario)
            assertTrue("Se perdieron libros de la página 1", todas.subList(0, pagina1.size) == pagina1)
            assertEqualsSinDuplicados(todas)
        }
    }

    private fun assertEqualsSinDuplicados(keys: List<String>) {
        assertTrue("Hay libros duplicados en la lista", keys.size == keys.toSet().size)
    }
}
