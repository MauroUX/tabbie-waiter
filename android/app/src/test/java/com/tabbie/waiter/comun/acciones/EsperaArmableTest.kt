// Change tk-12-mandar-a-cocina (TK-12) · El punto de espera de la variante de depuración (design
// D8, DP-172), en el tiempo virtual de runTest. EsperaArmable está en app/src/debug/, y estos tests
// corren con la variante de depuración. Cubre: sin armar pasa de largo y no anota nada; armada,
// frena a la primera acción, llego() da true, anota "punto de espera" con la acción y su objetivo,
// y soltar() la libera; el tope de 30 s (29999 ms frenada, 30000 suelta); se desarma sola (la
// segunda acción pasa de largo); soltar desde otro hilo la libera; y soltar antes de que llegue
// ninguna deja el punto desarmado.
package com.tabbie.waiter.comun.acciones

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EsperaArmableTest {
    private val registro = RegistroEnLista()
    private val espera = EsperaArmable(registro.registro)
    private val clave = ClaveDeAccion("mandar-a-cocina", "4")
    private val linea =
        "${DatosDePrueba.HORA} punto de espera origen=accion accion=mandar-a-cocina objetivo=4"

    @Test
    fun `Punto de espera · sin armar, pasa de largo y no anota nada`() = runTest {
        espera.trasLaRevision(clave)

        assertEquals(0L, currentTime)
        assertFalse(espera.llego())
        assertEquals(emptyList<String>(), registro.lineas)
    }

    @Test
    fun `Punto de espera · armado, frena a la primera acción hasta que la sueltan`() = runTest {
        var paso = false
        espera.armar()

        launch {
            espera.trasLaRevision(clave)
            paso = true
        }
        runCurrent()

        assertTrue(espera.llego())
        assertFalse(paso)
        assertEquals(listOf(linea), registro.lineas)

        espera.soltar()
        runCurrent()

        assertTrue(paso)
        assertEquals(0L, currentTime)
    }

    @Test
    fun `Punto de espera · el tope, a los 29999 ms sigue frenada y a los 30000 se suelta`() =
        runTest {
            var paso = false
            espera.armar()
            launch {
                espera.trasLaRevision(clave)
                paso = true
            }
            runCurrent()
            assertTrue(espera.llego())

            advanceTimeBy(29_999)
            runCurrent()
            assertFalse(paso)

            advanceTimeBy(1)
            runCurrent()
            assertTrue(paso)
            assertEquals(30_000L, currentTime)
        }

    @Test
    fun `Punto de espera · se desarma sola, y la segunda acción pasa de largo`() = runTest {
        var pasoLaPrimera = false
        var pasoLaSegunda = false
        espera.armar()

        launch {
            espera.trasLaRevision(clave)
            pasoLaPrimera = true
        }
        launch {
            espera.trasLaRevision(ClaveDeAccion("mandar-a-cocina", "5"))
            pasoLaSegunda = true
        }
        runCurrent()

        assertFalse(pasoLaPrimera)
        assertTrue(pasoLaSegunda)
        assertEquals(listOf(linea), registro.lineas)

        espera.soltar()
        runCurrent()
        assertTrue(pasoLaPrimera)

        // Después de soltar, tampoco frena a la siguiente.
        espera.trasLaRevision(clave)
        assertEquals(0L, currentTime)
        assertEquals(1, registro.lineas.size)
    }

    @Test
    fun `Punto de espera · armar y soltar desde otro hilo funcionan`() = runTest {
        var paso = false
        val armar = Thread { espera.armar() }
        armar.start()
        armar.join()

        launch {
            espera.trasLaRevision(clave)
            paso = true
        }
        runCurrent()
        assertTrue(espera.llego())
        assertFalse(paso)

        val soltar = Thread { espera.soltar() }
        soltar.start()
        soltar.join()
        runCurrent()

        assertTrue(paso)
        assertEquals(0L, currentTime)
    }

    @Test
    fun `Punto de espera · soltar antes de que llegue una acción lo desarma`() = runTest {
        espera.armar()
        espera.soltar()

        espera.trasLaRevision(clave)

        assertEquals(0L, currentTime)
        assertFalse(espera.llego())
        assertEquals(emptyList<String>(), registro.lineas)
    }
}
