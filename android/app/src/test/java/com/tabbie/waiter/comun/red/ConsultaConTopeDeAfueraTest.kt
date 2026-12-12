// Change tk-07-cliente-de-acciones (TK-07) · Revisión adversarial del PR #30, hallazgo R8: el tope
// de quien llama alrededor de consultaConTope. En el tiempo virtual de runTest, con el contexto del
// tope vacío. Cubre:
// - un withTimeout de 2 s de quien llama, con la consulta colgada: la TimeoutCancellationException
//   sale hacia quien llama a los 2000 ms, y consultaConTope no devuelve un Fallo;
// - control: sin tope de afuera, a los 3999 ms todavía no terminó y a los 4000 ms devuelve el Fallo
//   sin conexión con motivo sin-respuesta.
package com.tabbie.waiter.comun.red

import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConsultaConTopeDeAfueraTest {
    @Test
    fun `R8 · el tope de 2 s de quien llama sale hacia quien llama y no es un Fallo`() = runTest {
        var devuelta: RespuestaDeConsulta<String>? = null

        val error = runCatching {
            withTimeout(2_000) {
                devuelta = consultaConTope<String>(EmptyCoroutineContext) { awaitCancellation() }
            }
        }.exceptionOrNull()

        assertTrue(
            "Se esperaba la TimeoutCancellationException de quien llama y llegó: $error",
            error is TimeoutCancellationException
        )
        assertEquals(2_000L, currentTime)
        assertNull("consultaConTope devolvió $devuelta", devuelta)
    }

    @Test
    fun `R8 · control, sin tope de afuera a los 3999 ms sigue y a los 4000 es sin respuesta`() =
        runTest {
            var devuelta: RespuestaDeConsulta<String>? = null

            val trabajo = launch {
                devuelta = consultaConTope<String>(EmptyCoroutineContext) { awaitCancellation() }
            }
            advanceTimeBy(3_999)
            runCurrent()
            assertFalse(trabajo.isCompleted)
            assertNull(devuelta)

            advanceTimeBy(1)
            runCurrent()
            assertTrue(trabajo.isCompleted)
            val fallo = devuelta as? RespuestaDeConsulta.Fallo
            assertTrue("Se esperaba un Fallo y llegó: $devuelta", fallo != null)
            assertEquals(true, fallo?.sinConexion)
            assertEquals("sin-respuesta", fallo?.motivo)
        }
}
