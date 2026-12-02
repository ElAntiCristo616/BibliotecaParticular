package com.elanticristo616.bibliotecaparticular

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.typeText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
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
 * Buscador paginado: buscar «moby dick», pulsar «Cargar más» y comprobar
 * que la lista crece sin duplicados y sin perder lo anterior. Si el
 * emulador no tiene internet el test se SALTA (Assume) y hay que
 * reportarlo como no corrido, nunca como éxito.
 */
@RunWith(AndroidJUnit4::class)
class SearchPaginationInstrumentedTest {

    private fun itemCount(scenario: ActivityScenario<MainActivity>): Int {
        val n = AtomicInteger(-1)
        scenario.onActivity { activity ->
            val rv = activity.findViewById<RecyclerView>(R.id.recyclerResults)
            n.set(rv?.adapter?.itemCount ?: -1)
        }
        return n.get()
    }

    private fun itemKeys(scenario: ActivityScenario<MainActivity>): List<String> {
        val keys = mutableListOf<String>()
        scenario.onActivity { activity ->
            val rv = activity.findViewById<RecyclerView>(R.id.recyclerResults)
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
    fun buscar_cargarMas_agregaSinDuplicados() {
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        Assume.assumeTrue(
            "El emulador no tiene internet: test de búsqueda no corrido",
            ApiClient.isOnline(ctx)
        )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.moveToState(Lifecycle.State.RESUMED)
            onView(withId(R.id.navSearch)).perform(click())
            onView(withId(R.id.inputSearch)).perform(typeText("moby dick"), closeSoftKeyboard())
            onView(withId(R.id.btnSearch)).perform(click())
            assertTrue(
                "La búsqueda no devolvió resultados en 60 s",
                waitUntil(60_000) { itemCount(scenario) > 0 }
            )
            val pagina1 = itemKeys(scenario)
            assertTrue("La búsqueda está vacía", pagina1.isNotEmpty())
            assertTrue("Hay duplicados en la página 1", pagina1.size == pagina1.toSet().size)

            onView(withId(R.id.btnLoadMore)).check(matches(isDisplayed()))
            onView(withId(R.id.btnLoadMore)).perform(click())
            assertTrue(
                "«Cargar más» no agregó libros en 60 s",
                waitUntil(60_000) { itemCount(scenario) > pagina1.size }
            )
            val todas = itemKeys(scenario)
            assertTrue("Se perdieron libros de la página 1", todas.subList(0, pagina1.size) == pagina1)
            assertTrue("Hay libros duplicados tras «Cargar más»", todas.size == todas.toSet().size)
        }
    }
}
