package com.elanticristo616.bibliotecaparticular

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.elanticristo616.bibliotecaparticular.ui.MainActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Prueba de arranque: MainActivity debe llegar a RESUMED y seguir viva
 * aunque la red falle o las APIs devuelvan algo que no es JSON. Es el
 * escenario exacto del cierre al abrir de la v1.0.0 y la v1.0.1.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityLaunchTest {

    @Test
    fun mainActivityArrancaYSigueViva() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                assertNotNull(activity.findViewById(android.R.id.content))
                assertFalse(activity.isFinishing)
            }
            // Dar tiempo a los hilos de red de HomeFragment (Libro del día
            // y lista popular): si algo ahí fallara sin control, la app se
            // cerraría y el escenario lo detectaría.
            Thread.sleep(8000)
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
                assertFalse(activity.isDestroyed)
            }
        }
    }
}
