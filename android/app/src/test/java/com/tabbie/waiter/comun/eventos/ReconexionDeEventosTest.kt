// Change tk-06-aviso-y-reconexion (TK-06) · La conexión de eventos que se mantiene abierta
// (Eventos.mantenerAbierta, DP-119, design D4), con MockWebServer como réplica, el cliente real de
// ClienteHttp, el Monitor de conexión real (con el umbral acortado donde hace falta) y la espera
// inyectada, que anota cada espera pedida y no espera de verdad, salvo donde se dice.
// Cubre: WS-c9, la espera creciente con su tope (500, 1000, 2000, 4000 y 4000 ms) cuando se cierra
// sola, con o sin respuesta, y la vuelta a 500 ms después de una apertura 200; cada reapertura,
// anotada con origen reconexion, que entrega sus eventos; el 401, que termina sin reabrir; la
// apertura que no responde en el tope, que se cierra con sin-respuesta y se reabre, y la que responde
// antes, que queda abierta. WS-c5, el aviso del Monitor, que cierra la conexión abierta con
// corte-detectado, y con el que no se abre; y el aviso que sale durante la espera, que no la reabre
// hasta la vuelta. WS-c7, la vuelta que quita el aviso, que la reabre en el momento. WS-c6, una
// vuelta durante la espera, que la reabre sin esperar a que termine, y una vuelta con una apertura
// colgada, que la cierra con sin-respuesta y la reabre en el momento, antes del tope (DP-119). Y la
// colección cancelada, que la cierra con sesion-terminada y no la reabre.
// Las esperas reales son cortas (de 100 a 900 ms) y solo para comprobar que algo no pasó en ese rato,
// salvo el plazo de 2 s de la apertura colgada, que tiene que reabrirse antes del tope de 4 s.
package com.tabbie.waiter.comun.eventos

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.PLAZO
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.StreamAbierto
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.Conexion
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.esperarHasta
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReconexionDeEventosTest {
    private val servidor = MockWebServer()
    private val sesion = DatosDePrueba.sesion()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()
    private val cliente = ClienteHttp.crear(sesionEnMemoria)
    private val streams: MutableList<StreamAbierto> = CopyOnWriteArrayList()

    /** Cada espera que pidió la conexión, en orden. */
    private val esperas: MutableList<Duration> = CopyOnWriteArrayList()

    /** Los eventos que entregó mantenerAbierta(), en orden. */
    private val recibidos: MutableList<EventoDeTabbie> = CopyOnWriteArrayList()

    private val conexion = "${DatosDePrueba.HORA} conexion de eventos"
    private val mostrado = "${DatosDePrueba.HORA} aviso de sin conexion mostrado origen=monitor"
    private val quitado = "${DatosDePrueba.HORA} aviso de sin conexion quitado origen=monitor"

    @Before
    fun arrancar() {
        sesionEnMemoria.guardar(sesion)
        servidor.start()
    }

    @After
    fun detener() {
        streams.forEach { it.soltar() }
        servidor.close()
    }

    private fun abierta(origen: String) =
        "$conexion abierta origen=$origen respuesta=200 vence=2026-11-20T06:00:00Z"

    private fun cerrada(motivo: String) = "$conexion cerrada origen=eventos motivo=$motivo"

    private fun enEspera(milisegundos: Int) =
        "$conexion en espera origen=eventos espera=${milisegundos}ms"

    private fun lineasDeLaConexion() = registro.lineas.filter { it.startsWith("$conexion ") }

    /** Las líneas de la conexión de un tipo: "abierta", "cerrada" o "en espera". */
    private fun lineas(tipo: String) = registro.lineas.filter { it.startsWith("$conexion $tipo ") }

    private fun anoto(linea: String) = registro.lineas.contains(linea)

    private fun nuevoStream(): StreamAbierto = StreamAbierto().also { streams.add(it) }

    /** Un stream 200 que trae [eventos] y que el servidor cierra al terminar. */
    private fun streamQueSeCierra(vararg eventos: String): MockResponse = MockResponse.Builder()
        .code(200)
        .addHeader("Content-Type", "text/event-stream")
        .body(eventos.joinToString(""))
        .build()

    /** El servidor recibe la apertura y corta la conexión sin responder. */
    private fun cortaSinResponder(): MockResponse =
        MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()

    private fun rechazo(codigo: Int): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Content-Type", "application/json")
        .body("""{"statusCode":$codigo,"message":"Rechazada"}""")
        .build()

    private fun evento(pedido: Int) = DatosDePrueba.eventoSse(
        DatosDePrueba.EVENTO_PEDIDO,
        DatosDePrueba.dataDePedido(pedido, numeroDeMesa = 1, sesionId = 11)
    )

    private fun pedido(id: Int) = EventoDeTabbie.PedidoConfirmado(id, mesa = 1, sesionDeMesaId = 11)

    private fun monitor(avisoA: Duration = MonitorDeConexion.AVISO_A) =
        MonitorDeConexion(registro.registro, avisoA)

    private fun eventos(
        monitor: MonitorDeConexion,
        esperar: suspend (Duration) -> Unit = { esperas.add(it) },
        topeDeApertura: Duration = 4.seconds
    ) = Eventos(
        cliente,
        servidor.url("/").toString(),
        registro.registro,
        monitor = monitor,
        esperar = esperar,
        topeDeApertura = topeDeApertura
    )

    private fun CoroutineScope.coleccionDe(eventos: Eventos): Job =
        launch { eventos.mantenerAbierta(sesion).collect { recibidos.add(it) } }

    private fun conPlazo(prueba: suspend CoroutineScope.() -> Unit) = runBlocking {
        withTimeout(PLAZO * 2) {
            prueba()
            coroutineContext.cancelChildren()
        }
    }

    @Test
    fun `WS-c9 · si el servidor la cierra, la reabre tras 500, 1000, 2000, 4000 y 4000 ms`() =
        conPlazo {
            servidor.enqueue(streamQueSeCierra())
            servidor.enqueue(rechazo(500))
            repeat(3) { servidor.enqueue(cortaSinResponder()) }
            servidor.enqueue(nuevoStream().comoRespuesta())

            coleccionDe(eventos(monitor()))
            esperarHasta("la sexta apertura queda abierta") { lineas("abierta").size == 2 }
            esperarHasta("se anotan los cinco cierres") { lineas("cerrada").size == 5 }

            val esperadas = listOf(500, 1_000, 2_000, 4_000, 4_000)
            assertEquals(esperadas.map { it.milliseconds }, esperas)
            assertEquals(esperadas.map { enEspera(it) }, lineas("en espera"))
            assertEquals(listOf(abierta("sesion"), abierta("reconexion")), lineas("abierta"))
            assertEquals(
                listOf(
                    cerrada("cerrada-por-el-servidor"),
                    "${cerrada("respuesta-http")} respuesta=500",
                    cerrada("sin-conexion"),
                    cerrada("sin-conexion"),
                    cerrada("sin-conexion")
                ),
                lineas("cerrada")
            )
            assertEquals(6, servidor.requestCount)
        }

    @Test
    fun `WS-c9 · una apertura 200 vuelve la espera a 500 ms`() = conPlazo {
        repeat(3) { servidor.enqueue(cortaSinResponder()) }
        servidor.enqueue(streamQueSeCierra())
        servidor.enqueue(cortaSinResponder())
        servidor.enqueue(nuevoStream().comoRespuesta())

        coleccionDe(eventos(monitor()))
        esperarHasta("la sexta apertura queda abierta") { lineas("abierta").size == 2 }

        assertEquals(listOf(500, 1_000, 2_000, 500, 1_000).map { it.milliseconds }, esperas)
        assertEquals(listOf(abierta("reconexion"), abierta("reconexion")), lineas("abierta"))
        assertEquals(6, servidor.requestCount)
    }

    @Test
    fun `WS-c9 · cada reapertura se anota con origen reconexion y entrega los eventos`() =
        conPlazo {
            servidor.enqueue(streamQueSeCierra(evento(601)))
            servidor.enqueue(streamQueSeCierra(evento(602)))
            val tercero = nuevoStream()
            servidor.enqueue(tercero.comoRespuesta())

            coleccionDe(eventos(monitor()))
            esperarHasta("la tercera apertura") { lineas("abierta").size == 3 }
            tercero.emitir(
                DatosDePrueba.EVENTO_PEDIDO,
                DatosDePrueba.dataDePedido(603, numeroDeMesa = 1, sesionId = 11)
            )
            esperarHasta("llegan los tres pedidos") { recibidos.size == 3 }

            assertEquals(listOf(pedido(601), pedido(602), pedido(603)), recibidos)
            assertEquals(
                listOf(abierta("sesion"), abierta("reconexion"), abierta("reconexion")),
                lineas("abierta")
            )
            assertEquals(listOf(500.milliseconds, 500.milliseconds), esperas)
            assertEquals(3, servidor.requestCount)
        }

    @Test
    fun `WS-c9 · con 401 termina y no la reabre`() = conPlazo {
        servidor.enqueue(rechazo(401))
        // Si la conexión se reabriera, esta respuesta traería un pedido.
        servidor.enqueue(streamQueSeCierra(evento(601)))

        val entregados = eventos(monitor()).mantenerAbierta(sesion).toList()

        assertEquals(emptyList<EventoDeTabbie>(), entregados)
        esperarHasta("se anota el cierre") { lineas("cerrada").isNotEmpty() }
        assertEquals(
            listOf("${cerrada("respuesta-http")} respuesta=401"),
            lineasDeLaConexion()
        )
        assertEquals(emptyList<Duration>(), esperas)
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `WS-c9 · una apertura que no responde en el tope se cierra y se reabre con espera`() =
        conPlazo {
            servidor.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
            servidor.enqueue(nuevoStream().comoRespuesta())

            coleccionDe(eventos(monitor(), topeDeApertura = 300.milliseconds))
            esperarHasta("la reapertura") { anoto(abierta("reconexion")) }

            assertEquals(listOf(cerrada("sin-respuesta")), lineas("cerrada"))
            assertEquals(listOf(enEspera(500)), lineas("en espera"))
            assertEquals(listOf(abierta("reconexion")), lineas("abierta"))
            assertEquals(listOf(500.milliseconds), esperas)
            assertEquals(2, servidor.requestCount)
        }

    @Test
    fun `WS-c9 · una apertura que responde antes del tope queda abierta`() = conPlazo {
        val stream = nuevoStream()
        servidor.enqueue(
            MockResponse.Builder()
                .code(200)
                .body(stream)
                .removeHeader("Content-Length")
                .addHeader("Content-Type", "text/event-stream")
                .headersDelay(100, TimeUnit.MILLISECONDS)
                .onResponseEnd(SocketEffect.CloseSocket())
                .build()
        )

        coleccionDe(eventos(monitor(), topeDeApertura = 300.milliseconds))
        esperarHasta("la conexión abierta") { lineas("abierta").isNotEmpty() }
        // Pasa el tope con la conexión abierta, y después llega un evento por ella.
        delay(500)
        stream.emitir(
            DatosDePrueba.EVENTO_PEDIDO,
            DatosDePrueba.dataDePedido(601, numeroDeMesa = 1, sesionId = 11)
        )
        esperarHasta("llega el pedido") { recibidos.isNotEmpty() }

        assertEquals(listOf(pedido(601)), recibidos)
        assertEquals(listOf(abierta("sesion")), lineasDeLaConexion())
        assertEquals(emptyList<Duration>(), esperas)
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `WS-c5 · cuando el Monitor muestra el aviso, cierra la conexión abierta por el corte`() =
        conPlazo {
            servidor.enqueue(nuevoStream().comoRespuesta())
            val monitor = monitor(avisoA = 300.milliseconds)
            val coleccion = coleccionDe(eventos(monitor))
            esperarHasta("la conexión abierta") { lineas("abierta").size == 1 }
            assertEquals(1, cliente.dispatcher.runningCallsCount())

            launch { monitor.vigilar() }
            esperarHasta("se cierra por el corte") { anoto(cerrada("corte-detectado")) }
            esperarHasta("la conexión se cierra") { cliente.dispatcher.runningCallsCount() == 0 }

            assertEquals(
                listOf(abierta("sesion"), cerrada("corte-detectado")),
                lineasDeLaConexion()
            )
            assertTrue("El Monitor no anotó el aviso", anoto(mostrado))
            assertEquals(emptyList<Duration>(), esperas)
            assertEquals(1, servidor.requestCount)
            assertTrue("La conexión de eventos dejó de mantenerse", coleccion.isActive)
        }

    @Test
    fun `WS-c5 · con el aviso a la vista no la abre`() = conPlazo {
        val monitor = monitor(avisoA = 100.milliseconds)
        val vigilancia = launch { monitor.vigilar() }
        esperarHasta("el aviso") { monitor.estado.value == Conexion.SIN_CONEXION }
        servidor.enqueue(nuevoStream().comoRespuesta())

        coleccionDe(eventos(monitor))
        delay(500)

        assertEquals(0, servidor.requestCount)
        assertEquals(emptyList<String>(), lineasDeLaConexion())
        assertEquals(emptyList<Duration>(), esperas)

        // Control positivo: con la vuelta, la abre.
        vigilancia.cancelAndJoin()
        monitor.huboRespuesta()
        esperarHasta("la conexión abierta") { lineas("abierta").size == 1 }
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `WS-c5 · si el aviso sale durante la espera, no la reabre hasta la vuelta`() = conPlazo {
        servidor.enqueue(streamQueSeCierra())
        servidor.enqueue(nuevoStream().comoRespuesta())
        val monitor = monitor(avisoA = 100.milliseconds)
        // Esta vez la espera es real: 500 ms.
        coleccionDe(
            eventos(monitor, esperar = {
                esperas.add(it)
                delay(it)
            })
        )
        esperarHasta("la espera") { anoto(enEspera(500)) }

        val vigilancia = launch { monitor.vigilar() }
        esperarHasta("el aviso") { monitor.estado.value == Conexion.SIN_CONEXION }
        // Ya terminó la espera de 500 ms, y con el aviso a la vista no se reabrió.
        delay(900)
        assertEquals(1, servidor.requestCount)

        vigilancia.cancelAndJoin()
        monitor.huboRespuesta()
        esperarHasta("la reapertura") { anoto(abierta("reconexion")) }
        assertEquals(2, servidor.requestCount)
        assertEquals(listOf(500.milliseconds), esperas)
    }

    @Test
    fun `WS-c7 · con la vuelta que quita el aviso la reabre en el momento, con reconexion`() =
        conPlazo {
            servidor.enqueue(nuevoStream().comoRespuesta())
            val segundo = nuevoStream()
            servidor.enqueue(segundo.comoRespuesta())
            val monitor = monitor(avisoA = 300.milliseconds)
            // Cualquier espera la dejaría cerrada para siempre.
            coleccionDe(eventos(monitor, esperar = { awaitCancellation() }))
            esperarHasta("la conexión abierta") { lineas("abierta").size == 1 }
            val vigilancia = launch { monitor.vigilar() }
            esperarHasta("se cierra por el corte") { anoto(cerrada("corte-detectado")) }
            vigilancia.cancelAndJoin()

            monitor.huboRespuesta()

            esperarHasta("la reapertura") { anoto(abierta("reconexion")) }
            segundo.emitir(
                DatosDePrueba.EVENTO_PEDIDO,
                DatosDePrueba.dataDePedido(601, numeroDeMesa = 1, sesionId = 11)
            )
            esperarHasta("llega el pedido por la reabierta") { recibidos.isNotEmpty() }
            assertEquals(
                listOf(abierta("sesion"), cerrada("corte-detectado"), abierta("reconexion")),
                lineasDeLaConexion()
            )
            assertTrue("El Monitor no anotó el aviso quitado", anoto(quitado))
            assertEquals(listOf(pedido(601)), recibidos)
            assertEquals(2, servidor.requestCount)
        }

    @Test
    fun `WS-c6 · una vuelta durante la espera la reabre sin esperar a que termine`() = conPlazo {
        servidor.enqueue(streamQueSeCierra())
        servidor.enqueue(nuevoStream().comoRespuesta())
        val monitor = monitor()
        // La espera no termina nunca: solo la vuelta la reabre.
        coleccionDe(
            eventos(monitor, esperar = {
                esperas.add(it)
                awaitCancellation()
            })
        )
        esperarHasta("la espera") { anoto(enEspera(500)) }
        // Un margen para que la espera empiece de verdad antes de la vuelta.
        delay(100)
        assertEquals(1, servidor.requestCount)

        // Un sondeo sin respuesta y otro con respuesta: la vuelta, sin aviso.
        monitor.sinRespuesta()
        monitor.huboRespuesta()

        esperarHasta("la reapertura") { anoto(abierta("reconexion")) }
        assertEquals(2, servidor.requestCount)
        assertEquals(listOf(500.milliseconds), esperas)
        assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
        assertFalse("Se anotó un aviso que nunca se mostró", anoto(quitado))
    }

    @Test
    fun `WS-c6 · una vuelta con una apertura colgada la reabre en el momento`() = conPlazo {
        servidor.enqueue(streamQueSeCierra())
        // La reapertura tras 500 ms queda colgada: el servidor lee la petición y no contesta.
        servidor.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
        servidor.enqueue(nuevoStream().comoRespuesta())
        val monitor = monitor()
        coleccionDe(eventos(monitor, topeDeApertura = 4.seconds))
        esperarHasta("la apertura colgada llega al servidor") { servidor.requestCount == 2 }
        // Un margen para que la apertura quede esperando la respuesta antes de la vuelta.
        delay(100)

        // Un sondeo sin respuesta y otro con respuesta: la vuelta, sin aviso.
        monitor.sinRespuesta()
        monitor.huboRespuesta()

        // El borde: se reabre bastante antes del tope de 4 s de la colgada. Si esperara el tope y
        // después la espera, la reapertura saldría pasados los 4 s.
        val reabierta = withTimeoutOrNull(2.seconds) {
            while (!anoto(abierta("reconexion"))) delay(10)
            true
        } ?: false
        assertTrue("No la reabrió en el momento, antes del tope de la colgada", reabierta)
        esperarHasta("la colgada se cierra") { cliente.dispatcher.runningCallsCount() == 1 }
        assertEquals(
            listOf(
                abierta("sesion"),
                cerrada("cerrada-por-el-servidor"),
                enEspera(500),
                cerrada("sin-respuesta"),
                abierta("reconexion")
            ),
            lineasDeLaConexion()
        )
        assertEquals(listOf(500.milliseconds), esperas)
        assertEquals(3, servidor.requestCount)
        assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
    }

    @Test
    fun `Eventos · cancelar la colección la cierra con sesion-terminada y no la reabre`() =
        conPlazo {
            servidor.enqueue(nuevoStream().comoRespuesta())
            val coleccion = coleccionDe(eventos(monitor()))
            esperarHasta("la conexión abierta") { lineas("abierta").size == 1 }
            assertEquals(1, cliente.dispatcher.runningCallsCount())

            coleccion.cancelAndJoin()

            esperarHasta("la conexión se cierra") { cliente.dispatcher.runningCallsCount() == 0 }
            delay(300)
            assertEquals(
                listOf(abierta("sesion"), cerrada("sesion-terminada")),
                lineasDeLaConexion()
            )
            assertEquals(emptyList<Duration>(), esperas)
            assertEquals(1, servidor.requestCount)
        }
}
