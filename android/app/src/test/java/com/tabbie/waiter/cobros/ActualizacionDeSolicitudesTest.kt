// Change tk-07-cliente-de-acciones (TK-07) · actualizarSolicitudes() de Cobros, la mitad de la
// actualización antes de terminar una acción (scenario WS-c11; design D5, DP-153; tasks 1.5).
// RepositorioDeCobros con ApiTabbie de MockK y contextoDelTope vacío: el tope de 4 s corre en el
// tiempo virtual de runTest. Sin mantenerAlDia: cada T06 es la que pide la prueba. Cubre:
// - con datos: Solicitudes con las leídas, el estado igual, anotado como la periódica con origen
//   accion;
// - sin red: SinConexion, el estado sin cambiar y la consulta fallida anotada con origen accion;
// - el tope: responde a los 3999 ms y trae las solicitudes; a los 4000 sin respuesta es
//   SinConexion;
// - un HTTP que no es 2xx o una respuesta ilegible: Fallida;
// - sin sesión: SinSesion, sin llamar a la API;
// - nunca consulta T07;
// - un evento de solicitud que llega mientras la T06 está en curso no se pisa (regla de versión,
//   DP-110): el resultado y el estado traen la solicitud del evento.
// Change tk-14-pagos-solicitudes (TK-14): la solicitud esperada lleva el nombre que manda el JSON (userName), que Cobros ahora lee.
package com.tabbie.waiter.cobros

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import java.math.BigDecimal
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
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ActualizacionDeSolicitudesTest {
    private val api = mockk<ApiTabbie>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA

    /** El instante virtual, en ms, en que salió cada T06. */
    private val consultasT06 = mutableListOf<Long>()

    private val jsonA = DatosDePrueba.solicitud("sol-a", numeroDeMesa = 1, sesionId = 11)
    private val solA = solicitud("sol-a", mesa = 1, sesion = 11)
    private val solB = solicitud("sol-b", mesa = 2, sesion = 12)

    @Before
    fun iniciarSesion() {
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    /** La solicitud que se lee de [DatosDePrueba.solicitud] con el mismo id. */
    private fun solicitud(id: String, mesa: Int, sesion: Int) = SolicitudDeCobro(
        id = id,
        mesa = mesa,
        sesionDeMesaId = sesion,
        userId = "101",
        monto = BigDecimal("1500"),
        montoSinPropina = BigDecimal("1400"),
        metodo = "Cash",
        nombre = DatosDePrueba.nombreDeComensal(mesa)
    )

    private fun t06(vararg solicitudes: String): JsonArray =
        Json.parseToJsonElement(solicitudes.joinToString(",", "[", "]")).jsonArray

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

    private fun actualizadas(cantidad: Int) =
        "$hora solicitudes actualizadas origen=accion cantidad=$cantidad"

    private fun agregada(origen: String, solicitud: SolicitudDeCobro) =
        "$hora solicitud agregada origen=$origen solicitud=${solicitud.id} " +
            "mesa=${solicitud.mesa} sesion=${solicitud.sesionDeMesaId}"

    private fun fallida(motivo: String) =
        "$hora consulta de solicitudes fallida origen=accion motivo=$motivo"

    @Test
    fun `Actualizar solicitudes · con datos trae las leídas, deja el estado igual y lo anota`() =
        runTest {
            t06Responde({ t06(jsonA) })
            val repositorio = repositorio()

            val resultado = repositorio.actualizarSolicitudes()

            assertEquals(ResultadoDeSolicitudes.Solicitudes(listOf(solA)), resultado)
            assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
            assertEquals(listOf(actualizadas(1), agregada("accion", solA)), registro.lineas)
            assertEquals(listOf(0L), consultasT06)
            coVerify(exactly = 0) { api.cobros(any()) }
        }

    @Test
    fun `Actualizar solicitudes · sin red es SinConexion y el estado no cambia`() = runTest {
        t06Responde({ t06(jsonA) }, { throw IOException("sin red") })
        val repositorio = repositorio()
        repositorio.actualizarSolicitudes()
        val antes = registro.lineas.size

        val resultado = repositorio.actualizarSolicitudes()

        assertEquals(ResultadoDeSolicitudes.SinConexion, resultado)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(listOf(fallida("sin-conexion")), registro.lineas.drop(antes))
    }

    @Test
    fun `Actualizar solicitudes · sin red y sin datos todavía es SinConexion`() = runTest {
        t06Responde({ throw IOException("sin red") })
        val repositorio = repositorio()

        val resultado = repositorio.actualizarSolicitudes()

        assertEquals(ResultadoDeSolicitudes.SinConexion, resultado)
        assertEquals(EstadoDeCobros(), repositorio.estado.value)
        assertEquals(listOf(fallida("sin-conexion")), registro.lineas)
    }

    @Test
    fun `Actualizar solicitudes · T06 responde a los 3999 ms y trae las solicitudes`() = runTest {
        t06Responde({
            delay(3_999)
            t06(jsonA)
        })

        val resultado = repositorio().actualizarSolicitudes()

        assertEquals(ResultadoDeSolicitudes.Solicitudes(listOf(solA)), resultado)
        assertEquals(3_999L, currentTime)
        assertEquals(listOf(actualizadas(1), agregada("accion", solA)), registro.lineas)
    }

    @Test
    fun `Actualizar solicitudes · a los 4000 ms sin respuesta es SinConexion`() = runTest {
        t06Responde({
            delay(4_000)
            t06(jsonA)
        })
        val repositorio = repositorio()

        val resultado = repositorio.actualizarSolicitudes()

        assertEquals(ResultadoDeSolicitudes.SinConexion, resultado)
        assertEquals(4_000L, currentTime)
        assertNull(repositorio.estado.value.solicitudes)
        assertEquals(listOf(fallida("sin-respuesta")), registro.lineas)
        assertEquals(listOf(0L), consultasT06)
    }

    @Test
    fun `Actualizar solicitudes · un 500 es Fallida y el estado no cambia`() = runTest {
        t06Responde(
            { t06(jsonA) },
            { throw HttpException(Response.error<Any>(500, "{}".toResponseBody())) }
        )
        val repositorio = repositorio()
        repositorio.actualizarSolicitudes()
        val antes = registro.lineas.size

        val resultado = repositorio.actualizarSolicitudes()

        assertEquals(ResultadoDeSolicitudes.Fallida, resultado)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(listOf(fallida("respuesta-http codigo=500")), registro.lineas.drop(antes))
    }

    @Test
    fun `Actualizar solicitudes · una respuesta ilegible es Fallida y el estado no cambia`() =
        runTest {
            t06Responde({ t06(jsonA) }, { throw SerializationException("sin forma") })
            val repositorio = repositorio()
            repositorio.actualizarSolicitudes()

            val resultado = repositorio.actualizarSolicitudes()

            assertEquals(ResultadoDeSolicitudes.Fallida, resultado)
            assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
            assertEquals(listOf(0L, 0L), consultasT06)
        }

    @Test
    fun `Actualizar solicitudes · sin sesión es SinSesion y no llama a la API`() = runTest {
        t06Responde({ t06(jsonA) })
        val sinSesion = SesionEnMemoria()
        val repositorio = repositorio(sinSesion)

        val resultado = repositorio.actualizarSolicitudes()

        assertEquals(ResultadoDeSolicitudes.SinSesion, resultado)
        assertNull(repositorio.estado.value.solicitudes)
        coVerify(exactly = 0) { api.solicitudes() }

        // Control positivo: con sesión, la misma llamada sí consulta T06.
        sinSesion.guardar(DatosDePrueba.sesion())
        assertEquals(
            ResultadoDeSolicitudes.Solicitudes(listOf(solA)),
            repositorio.actualizarSolicitudes()
        )
        coVerify(exactly = 1) { api.solicitudes() }
    }

    @Test
    fun `Actualizar solicitudes · nunca consulta los cobros de cada mesa`() = runTest {
        t06Responde({ t06(jsonA) }, { throw IOException("sin red") })
        val repositorio = repositorio()

        repositorio.actualizarSolicitudes()
        repositorio.actualizarSolicitudes()

        coVerify(exactly = 2) { api.solicitudes() }
        coVerify(exactly = 0) { api.cobros(any()) }
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Actualizar solicitudes · un evento que llega mientras T06 está en curso no se pisa`() =
        runTest {
            t06Responde(
                { t06(jsonA) },
                {
                    // Salió antes del evento: no trae la B.
                    delay(2_000)
                    t06(jsonA)
                }
            )
            val repositorio = repositorio()
            repositorio.actualizarSolicitudes()
            assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
            var resultado: ResultadoDeSolicitudes? = null

            launch { resultado = repositorio.actualizarSolicitudes() }
            advanceTimeBy(1_000)
            runCurrent()
            // La segunda T06 salió a los 0 ms y sigue en curso.
            assertEquals(listOf(0L, 0L), consultasT06)
            assertNull(resultado)
            repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solB))
            assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
            advanceUntilIdle()

            assertEquals(ResultadoDeSolicitudes.Solicitudes(listOf(solA, solB)), resultado)
            assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
            assertFalse(registro.lineas.any { it.contains(" solicitud quitada ") })
            assertEquals(1, registro.lineas.count { it == agregada("evento", solB) })
        }
}
