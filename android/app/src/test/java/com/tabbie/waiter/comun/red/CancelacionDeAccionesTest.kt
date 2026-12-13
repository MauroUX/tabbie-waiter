// Change tk-07-cliente-de-acciones (TK-07) · Revisión adversarial del PR #30, hallazgo R1: la
// cancelación que llega desde afuera del cliente de las acciones. Todo en el tiempo virtual de
// runTest: ClienteDeAcciones con contextoDelTope vacío y un Actualizador de prueba que anota cuándo
// lo llaman. Cubre:
// - cancelada durante el envío: el registro queda en enviada, resultado=cancelada y accion
//   cancelada; no actualiza, no llama a alActualizar y el trabajo termina cancelado;
// - cancelada durante la actualización: la última línea es accion cancelada, sin accion terminada
//   ni actualizacion antes de terminar;
// - el tope de quien llama (withTimeout de 5 s) con la petición colgada: la
//   TimeoutCancellationException sale hacia quien llama a los 5000 ms, sin resultado=sin-respuesta,
//   con resultado=cancelada y accion cancelada, y sin actualizar;
// - control: sin cancelación, el tope propio sigue dando SinRespuesta a los 10000 ms y actualiza
//   una vez.
package com.tabbie.waiter.comun.red

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.ResultadoDeSolicitudes
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.ResultadoMesas
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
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
class CancelacionDeAccionesTest {
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA

    private val actualizacionFija = Actualizacion(
        ResultadoMesas.Mesas(listOf(MesaActiva(1, 11))),
        ResultadoDeSolicitudes.Solicitudes(emptyList())
    )

    /**
     * Un Actualizador de prueba: anota el instante virtual de cada llamada. Con [cuelga], se queda
     * esperando hasta que lo cancelen; si no, devuelve [actualizacionFija] en el momento.
     */
    private inner class ActualizadorDePrueba(
        private val ahora: () -> Long,
        private val cuelga: Boolean
    ) : Actualizador {
        val llamadas = mutableListOf<Long>()

        override suspend fun actualizar(): Actualizacion {
            llamadas += ahora()
            if (cuelga) awaitCancellation()
            return actualizacionFija
        }
    }

    private fun TestScope.actualizador(cuelga: Boolean = false) =
        ActualizadorDePrueba({ testScheduler.currentTime }, cuelga)

    // Sin el contexto de IO del valor por defecto: el tope corre en el tiempo virtual de runTest.
    private fun cliente(actualizador: Actualizador) =
        ClienteDeAcciones(actualizador, registro.registro, contextoDelTope = EmptyCoroutineContext)

    private fun enviada() = "$hora accion enviada origen=accion accion=T11"

    private fun resultado(datos: String) =
        "$hora resultado de la accion origen=accion accion=T11 resultado=$datos"

    private fun actualizada() =
        "$hora actualizacion antes de terminar origen=accion accion=T11 mesas=ok solicitudes=ok"

    private fun terminada() = "$hora accion terminada origen=accion accion=T11"

    private fun cancelada() = "$hora accion cancelada origen=accion accion=T11"

    @Test
    fun `R1 · cancelada durante el envío anota la cancelación, no actualiza y termina cancelada`() =
        runTest {
            val actualizador = actualizador()
            var llamadasAlActualizar = 0
            var empezadas = 0
            var devuelta: AccionTerminada<ResultadoDeAccion<String>>? = null

            val trabajo = launch {
                devuelta = cliente(actualizador).ejecutar<ResultadoDeAccion<String>>(
                    "T11",
                    alActualizar = { llamadasAlActualizar++ }
                ) {
                    enviar {
                        empezadas++
                        awaitCancellation()
                    }
                }
            }
            advanceTimeBy(1_000)
            runCurrent()
            // Control positivo: la petición salió y está en curso.
            assertEquals(1, empezadas)
            assertEquals(listOf(enviada()), registro.lineas)

            trabajo.cancel()
            advanceUntilIdle()

            assertEquals(
                listOf(enviada(), resultado("cancelada"), cancelada()),
                registro.lineas
            )
            assertEquals(emptyList<Long>(), actualizador.llamadas)
            assertEquals(0, llamadasAlActualizar)
            assertTrue(trabajo.isCancelled)
            // ejecutar no volvió: la cancelación siguió hacia quien llama.
            assertNull(devuelta)
            assertEquals(1, empezadas)
        }

    @Test
    fun `R1 · cancelada durante la actualización termina con accion cancelada, sin terminada`() =
        runTest {
            val actualizador = actualizador(cuelga = true)
            var devuelta: AccionTerminada<ResultadoDeAccion<String>>? = null

            val trabajo = launch {
                devuelta = cliente(actualizador).ejecutar("T11") { enviar { "hecha" } }
            }
            advanceTimeBy(1_000)
            runCurrent()
            // Control positivo: el envío terminó y la actualización está en curso.
            assertEquals(listOf(0L), actualizador.llamadas)
            assertEquals(listOf(enviada(), resultado("hecha")), registro.lineas)

            trabajo.cancel()
            advanceUntilIdle()

            assertEquals(cancelada(), registro.lineas.lastOrNull())
            assertFalse(
                "Anotó la acción terminada: ${registro.lineas}",
                registro.lineas.any { it.contains(" accion terminada ") }
            )
            assertFalse(
                "Anotó la actualización: ${registro.lineas}",
                registro.lineas.any { it.contains(" actualizacion antes de terminar ") }
            )
            assertEquals(
                listOf(enviada(), resultado("hecha"), cancelada()),
                registro.lineas
            )
            assertTrue(trabajo.isCancelled)
            assertNull(devuelta)
        }

    @Test
    fun `R1 · el tope de 5 s de quien llama sale hacia quien llama y no es sin respuesta`() =
        runTest {
            val actualizador = actualizador()
            var devuelta: AccionTerminada<ResultadoDeAccion<String>>? = null

            val error = runCatching {
                withTimeout(5_000) {
                    devuelta = cliente(actualizador).ejecutar("T11") {
                        enviar<String> { awaitCancellation() }
                    }
                }
            }.exceptionOrNull()

            assertTrue(
                "Se esperaba la TimeoutCancellationException de quien llama y llegó: $error",
                error is TimeoutCancellationException
            )
            assertEquals(5_000L, currentTime)
            assertNull(devuelta)
            assertFalse(
                "Anotó sin respuesta: ${registro.lineas}",
                registro.lineas.contains(resultado("sin-respuesta"))
            )
            assertTrue(
                "Falta resultado=cancelada: ${registro.lineas}",
                registro.lineas.contains(resultado("cancelada"))
            )
            assertTrue(
                "Falta accion cancelada: ${registro.lineas}",
                registro.lineas.contains(cancelada())
            )
            assertEquals(emptyList<Long>(), actualizador.llamadas)
        }

    @Test
    fun `R1 · control, sin cancelar, a los 10000 ms es sin respuesta y actualiza`() = runTest {
        val actualizador = actualizador()

        val accion = cliente(actualizador).ejecutar("T11") {
            enviar<String> { awaitCancellation() }
        }

        assertEquals(ResultadoDeAccion.SinRespuesta, accion.envio)
        assertEquals(10_000L, currentTime)
        assertEquals(listOf(10_000L), actualizador.llamadas)
        assertEquals(actualizacionFija, accion.actualizacion)
        assertEquals(
            listOf(enviada(), resultado("sin-respuesta"), actualizada(), terminada()),
            registro.lineas
        )
        assertFalse(registro.lineas.any { it.contains("cancelada") })
    }
}
