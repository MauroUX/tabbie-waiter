// Change tk-15-confirmar-o-eliminar (TK-15) · RepositorioDeCobros.revisarSolicitudes(), la T06 propia
// de la revisión previa de "Confirmar pago" (design D2, DP-206; HU-07.h2). ApiTabbie en MockK y el
// tiempo virtual de runTest, como ActualizacionDeSolicitudesTest. Cubre:
// - con datos: devuelve las solicitudes legibles que trajo esa T06, anotada con origen accion, y
//   las aplica al estado;
// - el borde de HU-07.h2: un evento de otra solicitud que llega mientras la T06 está en curso hace
//   que la respuesta no se aplique al estado (DP-110), pero revisarSolicitudes devuelve igual lo que
//   trajo la T06, sin la solicitud que ya no está; actualizarSolicitudes, en el mismo caso y en el
//   mismo test, devuelve lo que trajo más lo que agregó el evento (hallazgo 1 de la revisión
//   adversarial del PR #36);
// - sin red o sin respuesta a los 4000 ms: SinConexion; un HTTP que no es 2xx: Fallida; sin
//   sesión: SinSesion, sin llamar a la API; nunca consulta T07.
package com.tabbie.waiter.cobros

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.carla
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.gonzalo
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.ines
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class RevisarSolicitudesTest {
    private val api = mockk<ApiTabbie>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA

    /** El instante virtual, en ms, en que salió cada T06. */
    private val consultasT06 = mutableListOf<Long>()

    @Before
    fun iniciarSesion() {
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    private fun t06(vararg solicitudes: SolicitudDeLaReplica): JsonArray = Json.parseToJsonElement(
        solicitudes.joinToString(",", "[", "]") { it.json() }
    ).jsonArray

    /** T06 responde [respuestas] en orden; la última se repite. */
    private fun TestScope.t06Responde(vararg respuestas: suspend () -> JsonArray) {
        coEvery { api.solicitudes() } coAnswers {
            val respuesta = respuestas[minOf(consultasT06.size, respuestas.lastIndex)]
            consultasT06 += currentTime
            respuesta()
        }
    }

    private fun repositorio(sesion: SesionEnMemoria = sesionEnMemoria) = RepositorioDeCobros(
        api,
        sesion,
        registro.registro,
        contextoDelTope = EmptyCoroutineContext
    )

    @Test
    fun `HU-07_h2 · revisar solicitudes devuelve lo que trajo su T06 y lo aplica al estado`() =
        runTest {
            t06Responde({ t06(gonzalo, ines) })
            val repositorio = repositorio()

            val resultado = repositorio.revisarSolicitudes()

            assertEquals(
                ResultadoDeSolicitudes.Solicitudes(listOf(gonzalo.leida(), ines.leida())),
                resultado
            )
            assertEquals(
                listOf(gonzalo.leida(), ines.leida()),
                repositorio.estado.value.solicitudes
            )
            assertEquals(listOf(0L), consultasT06)
            assertEquals(
                1,
                registro.lineas.count {
                    it == "$hora solicitudes actualizadas origen=accion cantidad=2"
                }
            )
            coVerify(exactly = 0) { api.cobros(any()) }
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · borde · con un evento durante la T06, devuelve lo que trajo la T06 aunque no se aplique al estado`() =
        runTest {
            t06Responde(
                { t06(gonzalo) },
                {
                    // Salió después de que la tablet A confirmó la de Gonzalo, y antes del evento.
                    delay(2_000)
                    t06()
                }
            )
            val repositorio = repositorio()
            repositorio.actualizarSolicitudes()
            assertEquals(listOf(gonzalo.leida()), repositorio.estado.value.solicitudes)

            // El control, en el mismo caso: actualizarSolicitudes devuelve lo que trajo más lo que
            // agregó el evento, sin la que ya no está.
            var actualizadas: ResultadoDeSolicitudes? = null
            launch { actualizadas = repositorio.actualizarSolicitudes() }
            advanceTimeBy(1_000)
            runCurrent()
            repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(ines.leida()))
            advanceUntilIdle()
            assertEquals(
                ResultadoDeSolicitudes.Solicitudes(listOf(ines.leida())),
                actualizadas
            )

            // La revisión, con otro evento durante su T06.
            var resultado: ResultadoDeSolicitudes? = null
            launch { resultado = repositorio.revisarSolicitudes() }
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(listOf(0L, 0L, 2_000L), consultasT06)
            assertNull(resultado)
            repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(carla.leida()))
            advanceUntilIdle()

            // Lo que trajo la T06: sin la de Gonzalo.
            assertEquals(ResultadoDeSolicitudes.Solicitudes(emptyList()), resultado)
            // El estado no lo pisa una consulta vieja (DP-110): sigue con las tres.
            assertEquals(
                listOf(gonzalo.leida(), ines.leida(), carla.leida()),
                repositorio.estado.value.solicitudes
            )
        }

    @Test
    fun `HU-07_h2 · revisar solicitudes sin red es SinConexion y el estado no cambia`() = runTest {
        t06Responde({ t06(gonzalo) }, { throw IOException("sin red") })
        val repositorio = repositorio()
        repositorio.actualizarSolicitudes()

        val resultado = repositorio.revisarSolicitudes()

        assertEquals(ResultadoDeSolicitudes.SinConexion, resultado)
        assertEquals(listOf(gonzalo.leida()), repositorio.estado.value.solicitudes)
        assertEquals(2, consultasT06.size)
    }

    @Test
    fun `HU-07_h2 · borde · revisar solicitudes responde a los 3999 ms y trae las solicitudes`() =
        runTest {
            t06Responde({
                delay(3_999)
                t06(gonzalo)
            })

            val resultado = repositorio().revisarSolicitudes()

            assertEquals(ResultadoDeSolicitudes.Solicitudes(listOf(gonzalo.leida())), resultado)
        }

    @Test
    fun `HU-07_h2 · borde · revisar solicitudes sin respuesta a los 4000 ms es SinConexion`() =
        runTest {
            t06Responde({
                delay(4_000)
                t06(gonzalo)
            })

            val resultado = repositorio().revisarSolicitudes()

            assertEquals(ResultadoDeSolicitudes.SinConexion, resultado)
            assertEquals(4_000L, currentTime)
        }

    @Test
    fun `HU-07_h2 · revisar solicitudes con un HTTP que no es 2xx es Fallida`() = runTest {
        t06Responde({ throw HttpException(Response.error<Any>(500, "{}".toResponseBody())) })

        val resultado = repositorio().revisarSolicitudes()

        assertEquals(ResultadoDeSolicitudes.Fallida, resultado)
    }

    @Test
    fun `HU-07_h2 · revisar solicitudes sin sesión es SinSesion y no llama a la API`() = runTest {
        t06Responde({ t06(gonzalo) })

        val resultado = repositorio(SesionEnMemoria()).revisarSolicitudes()

        assertEquals(ResultadoDeSolicitudes.SinSesion, resultado)
        coVerify(exactly = 0) { api.solicitudes() }
        // Control positivo: con sesión, la misma revisión sí consulta.
        repositorio().revisarSolicitudes()
        coVerify(exactly = 1) { api.solicitudes() }
    }
}
