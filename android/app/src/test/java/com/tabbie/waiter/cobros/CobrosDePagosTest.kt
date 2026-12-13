// Change tk-14-pagos-solicitudes (TK-14) · Lo que Cobros le da a "Pagos" (design D2, D4 y D5): el
// nombre del comensal leído de T06 y del evento, errorSinDatos y volverACargar(), y cómo cambian las
// solicitudes que se ven y su conteo con los eventos, la consulta periódica y la reconexión.
// La lectura del nombre va con MockWebServer y el cliente real de ClienteHttp. Lo que depende del
// tiempo va como RepositorioDeCobrosTest: ApiTabbie en MockK, el tope en el tiempo virtual de runTest
// (contextoDelTope vacío) y la consulta periódica de 15 s en backgroundScope. PagosViewModel lleva el
// Dispatcher principal reemplazado por uno de prueba y el repositorio del Salón en MockK.
// Cubre:
// - el userName de T06 y del evento in-person-payment-request; sin userName, la solicitud se lee;
// - errorSinDatos: un 500 y un cuerpo ilegible sin datos lo ponen; un corte y la falta de sesión no;
//   con datos, una T06 que falla no lo pone; vuelve a falso con la T06 siguiente;
// - volverACargar(): con errorSinDatos, vuelve a carga y saca la T06 en el momento; sin él, nada;
// - HU-06.h1: el evento cambia lo que se ve y el conteo sin esperar a T06, y uno de MercadoPago no;
// - HU-06.h3: el evento de la quitada la saca al instante; sin evento, la T06 siguiente que no la
//   trae la saca (a los 15000 ms, no a los 14999);
// - HU-06.h4: la T06 siguiente sin la solicitud; y la mesa que sale de T05 se lleva su solicitud en
//   PagosViewModel aunque T06 la siga trayendo, sin otra T06;
// - HU-06.h5: con reconectar() sale una T06 en el momento, y trae la solicitud nueva.
// Revisión adversarial del PR #34 (hallazgo 1, DP-189, HU-06.c1, D5): un 500 sin datos y después
// un corte vuelve a carga, sin quedarse en error.
package com.tabbie.waiter.cobros

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.SolicitudesDePrueba.solicitud
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.eventos.LectorDeEventos
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class CobrosDePagosTest {
    private val despachador = StandardTestDispatcher()
    private val api = mockk<ApiTabbie>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()

    /** Las mesas de Salón que ve Cobros (para T07) y "Pagos". */
    private val mesas = MutableStateFlow<EstadoSalon>(
        EstadoSalon.ConMesas(listOf(MesaActiva(1, 11), MesaActiva(2, 12)))
    )

    /** El instante virtual, en ms, en que salió cada T06. */
    private val consultasT06 = mutableListOf<Long>()

    private val nombreA = "Comensal Inventado Ana"
    private val nombreB = "Comensal Inventado Beto"
    private val jsonA = SolicitudesDePrueba.json("sol-a", 1, 11, userName = nombreA)
    private val jsonB = SolicitudesDePrueba.json("sol-b", 2, 12, userId = "102", userName = nombreB)
    private val solA = solicitud("sol-a", 1, 11, nombre = nombreA)
    private val solB = solicitud("sol-b", 2, 12, userId = "102", nombre = nombreB)

    @Before
    fun preparar() {
        Dispatchers.setMain(despachador)
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
        coEvery { api.cobros(any()) } returns emptyList()
    }

    @After
    fun restaurarMain() {
        Dispatchers.resetMain()
    }

    private fun t06(vararg solicitudes: String): JsonArray =
        Json.parseToJsonElement(solicitudes.joinToString(",", "[", "]")).jsonArray

    private fun sinRed(): Nothing = throw IOException("sin red")

    private fun error500(): Nothing =
        throw HttpException(Response.error<Any>(500, "{}".toResponseBody()))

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

    /** Un repositorio que ya se mantiene al día con [mesas]: su primera T06 sale en el momento. */
    private fun TestScope.repositorioAlDia(): RepositorioDeCobros {
        val repositorio = repositorio()
        backgroundScope.launch { repositorio.mantenerAlDia(mesas) }
        runCurrent()
        return repositorio
    }

    private fun TestScope.avanzar(milisegundos: Long) {
        advanceTimeBy(milisegundos)
        runCurrent()
    }

    /** Una T06 que no responde durante la prueba: lo que cambia, cambia solo por el evento. */
    private suspend fun t06QueNoResponde(vararg solicitudes: String): JsonArray {
        delay(60_000)
        return t06(*solicitudes)
    }

    private fun RepositorioDeCobros.pagos(): EstadoPagos = estadoPagos(mesas.value, estado.value)

    private fun RepositorioDeCobros.ids(): List<String>? = estado.value.solicitudes?.map { it.id }

    // ---------- El nombre del comensal (D2) ----------

    private fun respuesta(codigo: Int, cuerpo: String): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Content-Type", "application/json")
        .body(cuerpo)
        .build()

    @Test
    fun `HU-06_c2 · T06 trae el userName como nombre, y sin userName la solicitud se lee`() {
        val servidor = MockWebServer()
        servidor.start()
        try {
            val sinNombre = SolicitudesDePrueba.json("sol-sin", 2, 12, userId = "102")
            servidor.enqueue(respuesta(200, "[$jsonA,$sinNombre]"))
            val api = ClienteHttp.crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
                .create(ApiTabbie::class.java)
            val repositorio = RepositorioDeCobros(api, sesionEnMemoria, registro.registro)

            val resultado = runBlocking { repositorio.actualizarSolicitudes() }

            val esperadas = listOf(solA, solicitud("sol-sin", 2, 12, userId = "102"))
            assertEquals(ResultadoDeSolicitudes.Solicitudes(esperadas), resultado)
            assertEquals(esperadas, repositorio.estado.value.solicitudes)
            assertEquals(
                listOf(nombreA, null),
                repositorio.estado.value.solicitudes?.map { it.nombre }
            )
            assertEquals(1, servidor.requestCount)
        } finally {
            servidor.close()
        }
    }

    @Test
    fun `HU-06_c2 · el evento in-person-payment-request trae el userName, y sin él se lee igual`() {
        val conNombre = LectorDeEventos.leer(DatosDePrueba.EVENTO_SOLICITUD, jsonA)
        val sinNombre = LectorDeEventos.leer(
            DatosDePrueba.EVENTO_SOLICITUD,
            SolicitudesDePrueba.json("sol-sin", 2, 12, userId = "102")
        )

        assertEquals(EventoDeTabbie.SolicitudPedida(solA), conNombre)
        assertEquals(nombreA, (conNombre as? EventoDeTabbie.SolicitudPedida)?.solicitud?.nombre)
        assertEquals(
            EventoDeTabbie.SolicitudPedida(solicitud("sol-sin", 2, 12, userId = "102")),
            sinNombre
        )
    }

    // ---------- errorSinDatos (D5) ----------

    @Test
    fun `Pagos · error · un 500 sin datos pone errorSinDatos y la T06 siguiente lo quita`() =
        runTest {
            t06Responde({ error500() }, { t06(jsonA) })
            val repositorio = repositorioAlDia()

            assertNull(repositorio.estado.value.solicitudes)
            assertTrue(repositorio.estado.value.errorSinDatos)
            assertEquals(EstadoPagos.Error, repositorio.pagos())

            avanzar(14_999)
            assertTrue(repositorio.estado.value.errorSinDatos)
            avanzar(1)

            assertEquals(listOf(0L, 15_000L), consultasT06)
            assertFalse(repositorio.estado.value.errorSinDatos)
            assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
            assertEquals(
                EstadoPagos.ConMesas(
                    listOf(MesaDePagos(1, 11, listOf(solA)), MesaDePagos(2, 12, emptyList()))
                ),
                repositorio.pagos()
            )
        }

    @Test
    fun `Pagos · error · un cuerpo ilegible sin datos también pone errorSinDatos`() = runTest {
        t06Responde({ throw SerializationException("sin forma") })
        val repositorio = repositorioAlDia()

        assertNull(repositorio.estado.value.solicitudes)
        assertTrue(repositorio.estado.value.errorSinDatos)
        assertEquals(EstadoPagos.Error, repositorio.pagos())
    }

    @Test
    fun `Pagos · carga · un corte sin datos no pone errorSinDatos y sigue en carga`() = runTest {
        t06Responde({ sinRed() }, { error500() })
        val repositorio = repositorioAlDia()

        assertEquals(listOf(0L), consultasT06)
        assertNull(repositorio.estado.value.solicitudes)
        assertFalse(repositorio.estado.value.errorSinDatos)
        assertEquals(EstadoPagos.Cargando, repositorio.pagos())

        // Control positivo: el mismo repositorio, con un 500, sí lo pone.
        avanzar(15_000)
        assertTrue(repositorio.estado.value.errorSinDatos)
    }

    @Test
    fun `Pagos · error · un 500 sin datos y después un corte vuelve a carga`() = runTest {
        t06Responde({ error500() }, { sinRed() })
        val repositorio = repositorioAlDia()

        // Control positivo: el 500 sin datos sí pone errorSinDatos.
        assertNull(repositorio.estado.value.solicitudes)
        assertTrue(repositorio.estado.value.errorSinDatos)
        assertEquals(EstadoPagos.Error, repositorio.pagos())

        avanzar(15_000)

        assertEquals(listOf(0L, 15_000L), consultasT06)
        assertNull(repositorio.estado.value.solicitudes)
        assertFalse(repositorio.estado.value.errorSinDatos)
        assertEquals(EstadoPagos.Cargando, repositorio.pagos())
    }

    @Test
    fun `Pagos · carga · el tope de 4 s vencido sin datos no pone errorSinDatos`() = runTest {
        t06Responde({
            delay(4_000)
            t06(jsonA)
        })
        val repositorio = repositorioAlDia()

        avanzar(4_000)

        assertNull(repositorio.estado.value.solicitudes)
        assertFalse(repositorio.estado.value.errorSinDatos)
        assertEquals(EstadoPagos.Cargando, repositorio.pagos())
    }

    @Test
    fun `Pagos · sin sesión no pone errorSinDatos`() = runTest {
        t06Responde({ error500() })
        val sinSesion = SesionEnMemoria()
        val repositorio = repositorio(sinSesion)

        assertEquals(ResultadoDeSolicitudes.SinSesion, repositorio.actualizarSolicitudes())

        assertFalse(repositorio.estado.value.errorSinDatos)
        assertNull(repositorio.estado.value.solicitudes)
        // Control positivo: con sesión, el mismo 500 sí lo pone.
        sinSesion.guardar(DatosDePrueba.sesion())
        assertEquals(ResultadoDeSolicitudes.Fallida, repositorio.actualizarSolicitudes())
        assertTrue(repositorio.estado.value.errorSinDatos)
    }

    @Test
    fun `Pagos · con datos · un 500 no pone errorSinDatos y se conservan las solicitudes`() =
        runTest {
            t06Responde({ t06(jsonA) }, { error500() })
            val repositorio = repositorioAlDia()
            assertEquals(listOf(solA), repositorio.estado.value.solicitudes)

            avanzar(15_000)

            assertEquals(listOf(0L, 15_000L), consultasT06)
            assertFalse(repositorio.estado.value.errorSinDatos)
            assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        }

    // ---------- volverACargar (D5) ----------

    @Test
    fun `Pagos · error · volver a cargar vuelve a carga y saca la T06 en el momento`() = runTest {
        t06Responde(
            { error500() },
            {
                delay(1_000)
                t06(jsonA)
            }
        )
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        assertEquals(EstadoPagos.Error, repositorio.pagos())

        repositorio.volverACargar()
        runCurrent()

        assertEquals(listOf(0L, 2_000L), consultasT06)
        assertFalse(repositorio.estado.value.errorSinDatos)
        assertEquals(EstadoPagos.Cargando, repositorio.pagos())

        avanzar(1_000)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(1, repositorio.pagos().cantidadDeSolicitudes)
    }

    @Test
    fun `Pagos · con datos · volver a cargar no hace nada`() = runTest {
        t06Responde({ t06(jsonA) })
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        val antes = repositorio.estado.value

        repositorio.volverACargar()
        runCurrent()

        assertEquals(listOf(0L), consultasT06)
        assertEquals(antes, repositorio.estado.value)
        // Control positivo: la periódica sigue a los 15000 ms.
        avanzar(13_000)
        assertEquals(listOf(0L, 15_000L), consultasT06)
    }

    @Test
    fun `Pagos · carga · volver a cargar después de un corte no hace nada`() = runTest {
        t06Responde({ sinRed() })
        val repositorio = repositorioAlDia()
        avanzar(2_000)

        repositorio.volverACargar()
        runCurrent()

        assertEquals(listOf(0L), consultasT06)
        assertFalse(repositorio.estado.value.errorSinDatos)
        assertNull(repositorio.estado.value.solicitudes)
    }

    // ---------- HU-06.h1 ----------

    @Test
    fun `HU-06_h1 · el evento suma la solicitud y el conteo sin esperar a T06`() = runTest {
        t06Responde(
            { t06(jsonA) },
            {
                // La T06 que saca el evento no responde a tiempo para la prueba.
                delay(10_000)
                t06(jsonA, jsonB)
            }
        )
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        assertEquals(1, repositorio.pagos().cantidadDeSolicitudes)

        repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solB))
        runCurrent()

        assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
        assertEquals(
            EstadoPagos.ConMesas(
                listOf(MesaDePagos(1, 11, listOf(solA)), MesaDePagos(2, 12, listOf(solB)))
            ),
            repositorio.pagos()
        )
        assertEquals(2, repositorio.pagos().cantidadDeSolicitudes)
    }

    @Test
    fun `HU-06_h1 · un evento con una de MercadoPago no cambia lo que se ve ni el conteo`() =
        runTest {
            t06Responde({ t06(jsonA) }, { t06QueNoResponde(jsonA) })
            val repositorio = repositorioAlDia()
            avanzar(2_000)
            val antes = repositorio.pagos()
            assertEquals(1, antes.cantidadDeSolicitudes)

            listOf(
                solicitud("sol-m", 2, 12, metodo = "Mercadopago"),
                solicitud("mp-12-34-1700000000", 2, 12, metodo = "POS")
            ).forEach { repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(it)) }
            runCurrent()

            // Control positivo: Cobros las guardó (TK-15 y HU-13 las usan), pero no se ven.
            assertEquals(
                listOf("sol-a", "sol-m", "mp-12-34-1700000000"),
                repositorio.ids()
            )
            assertEquals(antes, repositorio.pagos())
            assertEquals(1, repositorio.pagos().cantidadDeSolicitudes)
        }

    @Test
    fun `HU-06_c1 · una solicitud de una sesión ajena a Salón cuenta recién con su mesa`() =
        runTest {
            t06Responde({ t06(jsonA) }, { t06QueNoResponde(jsonA) })
            val repositorio = repositorioAlDia()
            avanzar(2_000)
            val deLaMesa3 = solicitud("sol-c", 3, 13)

            repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(deLaMesa3))
            runCurrent()

            assertEquals(1, repositorio.pagos().cantidadDeSolicitudes)
            mesas.value = EstadoSalon.ConMesas(
                listOf(MesaActiva(1, 11), MesaActiva(2, 12), MesaActiva(3, 13))
            )
            assertEquals(2, repositorio.pagos().cantidadDeSolicitudes)
        }

    // ---------- HU-06.h3 ----------

    @Test
    fun `HU-06_h3 · el evento de la quitada la saca al instante y el conteo baja`() = runTest {
        t06Responde({ t06(jsonA, jsonB) }, { t06(jsonB) })
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        assertEquals(2, repositorio.pagos().cantidadDeSolicitudes)

        repositorio.alLlegar(EventoDeTabbie.SolicitudQuitada("sol-a"))

        // Al instante, antes de la T06 que saca el evento.
        assertEquals(listOf(solB), repositorio.estado.value.solicitudes)
        assertEquals(1, repositorio.pagos().cantidadDeSolicitudes)
        runCurrent()
        assertEquals(
            EstadoPagos.ConMesas(
                listOf(MesaDePagos(1, 11, emptyList()), MesaDePagos(2, 12, listOf(solB)))
            ),
            repositorio.pagos()
        )
    }

    @Test
    fun `HU-06_h3 · sin evento, la T06 de los 15000 ms la saca, y a los 14999 sigue`() = runTest {
        t06Responde({ t06(jsonA, jsonB) }, { t06(jsonB) })
        val repositorio = repositorioAlDia()
        assertEquals(2, repositorio.pagos().cantidadDeSolicitudes)

        avanzar(14_999)
        assertEquals(listOf("sol-a", "sol-b"), repositorio.ids())

        avanzar(1)
        assertEquals(listOf(0L, 15_000L), consultasT06)
        assertEquals(listOf(solB), repositorio.estado.value.solicitudes)
        assertEquals(1, repositorio.pagos().cantidadDeSolicitudes)
    }

    // ---------- HU-06.h4 ----------

    @Test
    fun `HU-06_h4 · resuelta por otra vía, la T06 siguiente la saca y el conteo baja`() = runTest {
        t06Responde({ t06(jsonA) }, { t06() })
        val repositorio = repositorioAlDia()
        assertEquals(1, repositorio.pagos().cantidadDeSolicitudes)

        avanzar(15_000)

        assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)
        assertEquals(
            EstadoPagos.ConMesas(
                listOf(MesaDePagos(1, 11, emptyList()), MesaDePagos(2, 12, emptyList()))
            ),
            repositorio.pagos()
        )
        assertEquals(0, repositorio.pagos().cantidadDeSolicitudes)
    }

    @Test
    fun `HU-06_h4 · la mesa que sale de T05 se lleva su solicitud aunque T06 la traiga`() =
        runTest {
            t06Responde(
                { t06(jsonA, jsonB) },
                {
                    // Si saliera otra T06, no respondería durante la prueba y traería las dos.
                    delay(60_000)
                    t06(jsonA, jsonB)
                }
            )
            val cobros = repositorioAlDia()
            val salon = mockk<RepositorioDeSalon>()
            every { salon.estado } returns mesas
            val viewModel = PagosViewModel(salon, cobros)
            runCurrent()
            assertEquals(
                EstadoPagos.ConMesas(
                    listOf(MesaDePagos(1, 11, listOf(solA)), MesaDePagos(2, 12, listOf(solB)))
                ),
                viewModel.estado.value
            )

            // La mesa 1 se cerró: sale de T05.
            mesas.value = EstadoSalon.ConMesas(listOf(MesaActiva(2, 12)))
            runCurrent()

            assertEquals(
                EstadoPagos.ConMesas(listOf(MesaDePagos(2, 12, listOf(solB)))),
                viewModel.estado.value
            )
            assertEquals(1, viewModel.estado.value.cantidadDeSolicitudes)
            // Sin esperar a otra T06: Cobros todavía la tiene.
            assertEquals(listOf("sol-a", "sol-b"), cobros.ids())
        }

    // ---------- PagosViewModel ----------

    @Test
    fun `Pagos · el ViewModel va de carga a con datos y delega volver a cargar`() = runTest {
        t06Responde({ t06(jsonA) })
        val salonEstado = MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)
        val salon = mockk<RepositorioDeSalon>()
        every { salon.estado } returns salonEstado
        every { salon.volverACargar() } just Runs
        val cobros = mockk<RepositorioDeCobros>()
        val cobrosEstado = MutableStateFlow(EstadoDeCobros())
        every { cobros.estado } returns cobrosEstado
        every { cobros.volverACargar() } just Runs
        val viewModel = PagosViewModel(salon, cobros)
        runCurrent()
        assertEquals(EstadoPagos.Cargando, viewModel.estado.value)

        salonEstado.value = EstadoSalon.ConMesas(listOf(MesaActiva(1, 11)))
        runCurrent()
        assertEquals(EstadoPagos.Cargando, viewModel.estado.value)
        cobrosEstado.value = EstadoDeCobros(solicitudes = listOf(solA))
        runCurrent()
        assertEquals(
            EstadoPagos.ConMesas(listOf(MesaDePagos(1, 11, listOf(solA)))),
            viewModel.estado.value
        )

        viewModel.volverACargar()

        verify(exactly = 1) { salon.volverACargar() }
        verify(exactly = 1) { cobros.volverACargar() }
    }

    // ---------- HU-06.h5 ----------

    @Test
    fun `HU-06_h5 · al reconectar, la T06 del momento trae la solicitud del corte`() = runTest {
        t06Responde({ t06(jsonA) }, { sinRed() }, { t06(jsonA, jsonB) })
        val repositorio = repositorioAlDia()
        avanzar(15_000)
        // Durante el corte: la T06 de los 15000 ms falló y se conserva lo que había.
        assertEquals(listOf(0L, 15_000L), consultasT06)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(1, repositorio.pagos().cantidadDeSolicitudes)
        avanzar(5_000)

        repositorio.reconectar()
        runCurrent()

        assertEquals(listOf(0L, 15_000L, 20_000L), consultasT06)
        assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
        assertEquals(
            EstadoPagos.ConMesas(
                listOf(MesaDePagos(1, 11, listOf(solA)), MesaDePagos(2, 12, listOf(solB)))
            ),
            repositorio.pagos()
        )
        assertEquals(2, repositorio.pagos().cantidadDeSolicitudes)
    }
}
