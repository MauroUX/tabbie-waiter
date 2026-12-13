// Change tk-07-cliente-de-acciones (TK-07) · Revisión adversarial del PR #30, hallazgo R3: dos T06
// cruzadas, la periódica de mantenerAlDia y la de actualizarSolicitudes() (la de una acción).
// RepositorioDeCobros con ApiTabbie de MockK, como RepositorioDeCobrosTest y
// ActualizacionDeSolicitudesTest, y el tope en el tiempo virtual de runTest (contextoDelTope vacío).
// Cada T06 queda retenida en un CompletableDeferred hasta que la prueba la suelta, así el orden de
// salida y de llegada lo decide la prueba, y después de soltarla runCurrent() deja terminado todo lo
// que hace el repositorio con esa respuesta. Ningún avance de tiempo: el tope de 4 s no vence.
// Cubre:
// - la periódica sale primero y queda retenida con [sol-1]; la de la acción sale después y responde
//   []: al soltar la periódica, el estado sigue vacío, y la acción devolvió Solicitudes([]);
// - al revés: la de la acción sale primero y queda retenida con [sol-1]; la periódica sale después
//   y responde []: al soltar la de la acción, el estado sigue vacío y la acción devuelve
//   Solicitudes([]), lo que quedó en el estado y no su respuesta vieja;
// - controles: una sola T06 de acción con [sol-1] se aplica y la devuelve; una sola T06 periódica
//   con [sol-1], retenida y soltada, también se aplica.
// Change tk-14-pagos-solicitudes (TK-14): la solicitud esperada lleva el nombre que manda el JSON (userName), que Cobros ahora lee.
package com.tabbie.waiter.cobros

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.mockk
import java.math.BigDecimal
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SolicitudesCruzadasTest {
    private val api = mockk<ApiTabbie>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()

    // Sin mesas: mantenerAlDia no saca T07, solo la T06 periódica.
    private val mesas = MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)

    /** Cada T06 que salió, en orden, retenida hasta que la prueba la suelta. */
    private val salidas = mutableListOf<CompletableDeferred<JsonArray>>()

    private val json1 = DatosDePrueba.solicitud("sol-1", numeroDeMesa = 1, sesionId = 11)
    private val sol1 = SolicitudDeCobro(
        id = "sol-1",
        mesa = 1,
        sesionDeMesaId = 11,
        userId = "101",
        monto = BigDecimal("1500"),
        montoSinPropina = BigDecimal("1400"),
        metodo = "Cash",
        nombre = DatosDePrueba.nombreDeComensal(1)
    )

    @Before
    fun iniciarSesion() {
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
        coEvery { api.solicitudes() } coAnswers {
            val retenida = CompletableDeferred<JsonArray>()
            salidas += retenida
            retenida.await()
        }
    }

    private fun t06(vararg solicitudes: String): JsonArray =
        Json.parseToJsonElement(solicitudes.joinToString(",", "[", "]")).jsonArray

    private fun repositorio() = RepositorioDeCobros(
        api,
        sesionEnMemoria,
        registro.registro,
        contextoDelTope = EmptyCoroutineContext
    )

    /** Arranca la consulta periódica: su primera T06 sale en el momento. */
    private fun TestScope.mantenerAlDia(repositorio: RepositorioDeCobros) {
        backgroundScope.launch { repositorio.mantenerAlDia(mesas) }
        runCurrent()
    }

    /** Suelta la T06 número [indice] con [respuesta] y deja terminado lo que siga. */
    private fun TestScope.soltar(indice: Int, respuesta: JsonArray) {
        val retenida = salidas.getOrNull(indice)
        assertTrue("La T06 $indice no salió: salieron ${salidas.size}", retenida != null)
        retenida?.complete(respuesta)
        runCurrent()
    }

    @Test
    fun `R3 · la periódica vieja que llega después de la de la acción no pisa el estado`() =
        runTest {
            val repositorio = repositorio()
            mantenerAlDia(repositorio)
            // La periódica salió y está retenida.
            assertEquals(1, salidas.size)

            val accion = async { repositorio.actualizarSolicitudes() }
            runCurrent()
            // La de la acción salió después, con la periódica todavía en curso.
            assertEquals(2, salidas.size)

            soltar(1, t06())
            assertTrue(accion.isCompleted)
            assertEquals(ResultadoDeSolicitudes.Solicitudes(emptyList()), accion.await())
            assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)

            soltar(0, t06(json1))

            assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)
            assertEquals(ResultadoDeSolicitudes.Solicitudes(emptyList()), accion.await())
            assertFalse(
                "Agregó la solicitud de la periódica vieja: ${registro.lineas}",
                registro.lineas.any { it.contains(" solicitud agregada ") }
            )
            assertEquals(0L, currentTime)
        }

    @Test
    fun `R3 · la de la acción vieja que llega después de la periódica no pisa el estado`() =
        runTest {
            val repositorio = repositorio()

            val accion = async { repositorio.actualizarSolicitudes() }
            runCurrent()
            // La de la acción salió y está retenida.
            assertEquals(1, salidas.size)

            mantenerAlDia(repositorio)
            // La periódica salió después, con la de la acción todavía en curso.
            assertEquals(2, salidas.size)
            soltar(1, t06())
            assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)
            assertFalse(accion.isCompleted)

            soltar(0, t06(json1))

            assertTrue(accion.isCompleted)
            assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)
            // Devuelve lo que quedó en el estado, no su respuesta vieja.
            assertEquals(ResultadoDeSolicitudes.Solicitudes(emptyList()), accion.await())
            assertFalse(
                "Agregó la solicitud de la T06 vieja: ${registro.lineas}",
                registro.lineas.any { it.contains(" solicitud agregada ") }
            )
            assertEquals(0L, currentTime)
        }

    @Test
    fun `R3 · control, una sola T06 de acción con sol-1 se aplica y la devuelve`() = runTest {
        val repositorio = repositorio()

        val accion = async { repositorio.actualizarSolicitudes() }
        runCurrent()
        assertEquals(1, salidas.size)
        assertFalse(accion.isCompleted)

        soltar(0, t06(json1))

        assertTrue(accion.isCompleted)
        assertEquals(ResultadoDeSolicitudes.Solicitudes(listOf(sol1)), accion.await())
        assertEquals(listOf(sol1), repositorio.estado.value.solicitudes)
    }

    @Test
    fun `R3 · control, una sola T06 periódica con sol-1, retenida y soltada, se aplica`() =
        runTest {
            val repositorio = repositorio()
            mantenerAlDia(repositorio)
            assertEquals(1, salidas.size)
            assertEquals(null, repositorio.estado.value.solicitudes)

            soltar(0, t06(json1))

            assertEquals(listOf(sol1), repositorio.estado.value.solicitudes)
        }
}
