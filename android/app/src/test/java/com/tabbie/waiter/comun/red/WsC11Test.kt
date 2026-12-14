// Change tk-07-cliente-de-acciones (TK-07) · El scenario WS-c11 en la suite, una vez con cada forma
// (spec app-base, "WS-c11 · Un cobro manual de $100 que no responde o se corta llega una sola vez";
// design D3, D5, D6, D7 y D8).
// MockWebServer hace de réplica (ReplicaDeT11) y la app es la real (AppDeT11): la sesión del mozo,
// su cliente HTTP, su Salón y su Cobros. La prueba, sin pantalla, pide al cliente de las acciones
// un cobro manual de $100 en la mesa 1 (T11, declarada solo en PruebaT11). Comprueba, con cada
// forma: una sola T11 con ese cuerpo; el resultado (sin respuesta a los 10 s, o fallida); una T05 y
// una T06 después de la T11 y antes de que la acción vuelva, con lo que respondieron en lo que
// devuelve; el registro con una sola "accion enviada", su resultado, la actualización y la acción
// terminada, sin el cuerpo, la URL, el JWT ni nada de PA-6; y que la acción no le habló al Monitor
// de conexión.
// - Retiene: en runTest, con el tope de la acción en tiempo virtual (contextoDelTope vacío). Para
//   que la T11 llegue a MockWebServer antes de que salte el tiempo virtual, la petición arranca la
//   llamada y bloquea el hilo de la prueba hasta que la réplica la recibió (plazo de 5 s); recién
//   después se suspende a esperar la respuesta. T05 y T06 van en tiempo real, con el contexto de IO
//   del Salón y de Cobros, y responden en el momento.
// - Se desconecta: en runBlocking, todo con el contexto por defecto (IO): el corte llega en
//   milisegundos, y en runTest el tope virtual le ganaría.
// Las 10 repeticiones de cada forma, en tiempo real y en paralelo, están en
// tiemporeal/WsC11EnTiempoRealTest.
// Change tk-14-pagos-solicitudes (TK-14): la solicitud esperada lleva el nombre que manda el JSON (userName), que Cobros ahora lee.
// Change tk-10-tarjeta-y-cronometro (TK-10) · La mesa esperada suma lo que ya traía su sesión de
// mesaDeT05 (comensales, pagado, ocupación, ayuda y umbrales) y el confirmedAt de su pedido.
package com.tabbie.waiter.comun.red

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.ResultadoDeSolicitudes
import com.tabbie.waiter.cobros.SolicitudDeCobro
import com.tabbie.waiter.salon.Comensales
import com.tabbie.waiter.salon.EstadoDePedido
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.Pedido
import com.tabbie.waiter.salon.ResultadoMesas
import com.tabbie.waiter.salon.Umbrales
import io.mockk.verify
import java.math.BigDecimal
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WsC11Test {
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA
    private var servidorAbierto: MockWebServer? = null

    @After
    fun detener() {
        servidorAbierto?.close()
    }

    private fun levantar(forma: FormaDeT11): Pair<ReplicaDeT11, MockWebServer> {
        val replica = ReplicaDeT11(forma)
        val nuevo = MockWebServer()
        nuevo.dispatcher = replica
        nuevo.start()
        servidorAbierto = nuevo
        return replica to nuevo
    }

    private val mesasEsperadas = ResultadoMesas.Mesas(
        listOf(
            MesaActiva(
                1,
                11,
                listOf(
                    Pedido(
                        501,
                        EstadoDePedido.CONFIRMADO,
                        confirmadoEn = Instant.parse("2026-11-19T21:36:00Z")
                    )
                ),
                total = BigDecimal("4500.00"),
                comensales = Comensales(
                    cantidad = 1,
                    nombres = listOf(DatosDePrueba.nombreDeComensal(1))
                ),
                pagado = BigDecimal("0.00"),
                ocupadaDesde = Instant.parse("2026-11-19T21:30:00Z"),
                pideAyuda = false,
                umbrales = Umbrales(amarillo = 300, rojo = 600, rojoParpadeante = 900)
            )
        )
    )
    private val solicitudesEsperadas = ResultadoDeSolicitudes.Solicitudes(
        listOf(
            SolicitudDeCobro(
                id = "sol-1",
                mesa = 1,
                sesionDeMesaId = 11,
                userId = "101",
                monto = BigDecimal("1500"),
                montoSinPropina = BigDecimal("1400"),
                metodo = "Cash",
                nombre = DatosDePrueba.nombreDeComensal(1)
            )
        )
    )

    /** Lo que no puede aparecer en el registro: el cuerpo, la URL, el JWT y lo de PA-6 (O4). */
    private fun prohibidos(servidor: MockWebServer) = listOf(
        "add-payment",
        "table-sessions",
        "amount",
        "noTipAmount",
        "http://",
        "https://",
        servidor.url("/").toString(),
        DatosDePrueba.jwt(exp = DatosDePrueba.VENCE),
        "@",
        DatosDePrueba.emailDeComensal(1),
        DatosDePrueba.nombreDeComensal(1),
        DatosDePrueba.MP_TOKEN_FALSO,
        DatosDePrueba.MP_REFRESH_FALSO,
        "1000000001"
    )

    /** Lo que se comprueba igual con las dos formas. */
    private fun comprobarComun(
        replica: ReplicaDeT11,
        servidor: MockWebServer,
        app: AppDeT11,
        terminada: AccionTerminada<ResultadoDeAccion<JsonObject>>,
        vistasAlVolver: List<String>,
        lineaDelResultado: String
    ) {
        // Una sola T11, con el cuerpo del cobro manual de $100.
        assertEquals(1, replica.peticiones.count { it == PETICION_T11 })
        assertEquals(1, replica.cuerposDeT11.size)
        assertEquals(CUERPO_DE_T11, Json.parseToJsonElement(replica.cuerposDeT11.first()))
        assertEquals(3, servidor.requestCount)

        // T05 y T06 después de la T11, y todas antes de que la acción volviera.
        assertEquals(PETICION_T11, vistasAlVolver.firstOrNull())
        assertEquals(listOf(PETICION_T05, PETICION_T06).sorted(), vistasAlVolver.drop(1).sorted())
        assertEquals(vistasAlVolver, replica.peticiones.toList())

        // Lo que devolvió la acción trae lo que respondieron.
        assertEquals(Actualizacion(mesasEsperadas, solicitudesEsperadas), terminada.actualizacion)

        // El registro de la acción, en orden.
        assertEquals(
            listOf(
                "$hora accion enviada origen=accion accion=T11",
                lineaDelResultado,
                "$hora actualizacion antes de terminar origen=accion accion=T11 mesas=ok " +
                    "solicitudes=ok",
                "$hora accion terminada origen=accion accion=T11"
            ),
            registro.lineas.filter { it.contains(" accion=T11") }
        )
        prohibidos(servidor).forEach { prohibido ->
            assertFalse(
                "El registro contiene «$prohibido»: ${registro.lineas}",
                registro.lineas.any { it.contains(prohibido) }
            )
        }

        // La acción no le habla al Monitor; la T05 de la actualización, sí (control positivo).
        verify(exactly = 0) { app.monitor.sinRespuesta() }
        verify(exactly = 1) { app.monitor.huboRespuesta() }
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `WS-c11 · retiene la respuesta, una sola T11 sin respuesta a los 10 s, y antes de terminar actualizó mesas y solicitudes`() =
        runTest {
            val (replica, servidor) = levantar(FormaDeT11.RETIENE)
            val app = AppDeT11(
                servidor.url("/").toString(),
                registro.registro,
                contextoDelTope = EmptyCoroutineContext
            )
            var llegoAntesDelTope = false
            val alActualizar = mutableListOf<Pair<ResultadoDeAccion<JsonObject>, Long>>()

            val terminada = app.acciones.ejecutar<ResultadoDeAccion<JsonObject>>(
                "T11",
                alActualizar = { envio -> alActualizar += envio to testScheduler.currentTime }
            ) {
                enviar {
                    coroutineScope {
                        // Arranca la llamada en este hilo, hasta que OkHttp la encola.
                        val llamada = async(start = CoroutineStart.UNDISPATCHED) {
                            app.pruebaT11.registrarCobro(SESION_DE_LA_MESA_1, CUERPO_DE_T11)
                        }
                        // Bloquea el hilo de la prueba: el tiempo virtual no avanza hasta que
                        // la réplica recibió la T11.
                        llegoAntesDelTope = replica.t11Recibida.await(5, TimeUnit.SECONDS)
                        llamada.await()
                    }
                }
            }
            val vistasAlVolver = replica.peticiones.toList()

            assertTrue("La T11 no llegó a la réplica en 5 s", llegoAntesDelTope)
            assertEquals(ResultadoDeAccion.SinRespuesta, terminada.envio)
            // No antes de los 10 s: alActualizar se llamó una vez, a los 10000 ms virtuales.
            assertEquals(listOf(ResultadoDeAccion.SinRespuesta to 10_000L), alActualizar)
            comprobarComun(
                replica,
                servidor,
                app,
                terminada,
                vistasAlVolver,
                "$hora resultado de la accion origen=accion accion=T11 resultado=sin-respuesta"
            )
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `WS-c11 · se desconecta, una sola T11 fallida, y antes de terminar actualizó mesas y solicitudes`() =
        runBlocking {
            val (replica, servidor) = levantar(FormaDeT11.SE_DESCONECTA)
            val app = AppDeT11(servidor.url("/").toString(), registro.registro)
            val alActualizar = mutableListOf<ResultadoDeAccion<JsonObject>>()

            val terminada = app.acciones.ejecutar<ResultadoDeAccion<JsonObject>>(
                "T11",
                alActualizar = { envio -> alActualizar += envio }
            ) {
                enviar { app.pruebaT11.registrarCobro(SESION_DE_LA_MESA_1, CUERPO_DE_T11) }
            }
            val vistasAlVolver = replica.peticiones.toList()

            val fallida = ResultadoDeAccion.Fallida("conexion-cortada")
            assertEquals(fallida, terminada.envio)
            assertEquals(listOf<ResultadoDeAccion<JsonObject>>(fallida), alActualizar)
            comprobarComun(
                replica,
                servidor,
                app,
                terminada,
                vistasAlVolver,
                "$hora resultado de la accion origen=accion accion=T11 resultado=fallida " +
                    "motivo=conexion-cortada"
            )
        }
}
