// Change tk-06-aviso-y-reconexion (TK-06) · Ayuda de las pruebas de los cortes con MockWebServer
// (DP-122, design D8): la réplica de prueba con las dos formas de corte de walking-skeleton.md,
// sección 4.
// - Sin red: cortarSinRed() suelta los streams y cierra el servidor, que rechaza las conexiones
//   nuevas y cierra las abiertas; levantarDeNuevo() levanta otro en el mismo puerto, con esta misma
//   réplica.
// - No responde: con cortado en true, el servidor lee cada petición y no la contesta nunca
//   (SocketEffect.Stall), y el stream abierto deja de mandar. Lo retenido no se contesta ni al volver.
//   alRetenerMesas corre cada vez que retiene una T05, así una prueba anota la hora de esa petición.
// El primer servidor sale de levantar(), que elige un puerto libre y lo levanta con
// levantarDeNuevo(), nunca de start() sin puerto: MockWebServer pone SO_REUSEADDR (reuseAddress)
// solo cuando el puerto es explícito, y en Linux los sockets del primer servidor que quedan en
// TIME_WAIT hacen fallar con BindException el bind del nuevo en el mismo puerto. En Windows no pasa.
// Cada apertura de /sse/waiters recibe su propio StreamAbierto, así una conexión vieja que el
// servidor todavía no soltó no se queda con los eventos de la nueva. La usan
// RecuperacionDePuntaAPuntaTest y las repeticiones en tiempo real (paquete tiemporeal).
package com.tabbie.waiter

import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect

class ReplicaConCortes(
    private val alResponderMesas: () -> Unit = {},
    /** Corre apenas el servidor recibe una T05 que no va a contestar, con cortado en true. */
    private val alRetenerMesas: () -> Unit = {}
) : Dispatcher() {
    /** Las respuestas de T01, T05, T06 y T07; cada una se puede cambiar durante la prueba. */
    val replica = ReplicaDePrueba()

    private val streams: MutableList<StreamAbierto> = CopyOnWriteArrayList()

    /** Cada petición recibida, como "MÉTODO /ruta", en orden, también las que no se contestan. */
    val peticiones: MutableList<String> = CopyOnWriteArrayList()

    /** Con true, el servidor no responde: lee la petición y no contesta nunca. */
    @Volatile
    var cortado = false

    /** El stream de la última apertura de /sse/waiters. */
    val stream: StreamAbierto
        get() = checkNotNull(streams.lastOrNull()) { "Todavía no se abrió la conexión de eventos" }

    override fun dispatch(request: RecordedRequest): MockResponse {
        val ruta = request.url.encodedPath
        peticiones.add("${request.method} $ruta")
        if (cortado) {
            if (ruta == RUTA_MESAS) alRetenerMesas()
            return MockResponse.Builder().onResponseStart(SocketEffect.Stall).build()
        }
        if (ruta == ReplicaDePrueba.RUTA_EVENTOS) {
            val nuevo = StreamAbierto()
            streams.add(nuevo)
            return nuevo.comoRespuesta()
        }
        val respuesta = replica.dispatch(request)
        if (ruta == RUTA_MESAS) alResponderMesas()
        return respuesta
    }

    /** Termina todos los streams abiertos. Va siempre antes de cerrar un servidor. */
    fun soltarLosStreams() {
        streams.forEach { it.soltar() }
    }

    /** Sin red: el servidor cierra las conexiones abiertas y deja de aceptar nuevas. Bloquea. */
    fun cortarSinRed(servidor: MockWebServer) {
        soltarLosStreams()
        servidor.close()
    }

    /**
     * El primer servidor, con esta réplica, en un puerto libre elegido acá. Va con puerto explícito
     * para que MockWebServer le ponga SO_REUSEADDR, que solo pone con un puerto distinto de 0: sin
     * eso, en Linux, sus sockets en TIME_WAIT impiden que [levantarDeNuevo] vuelva a usar el puerto.
     */
    fun levantar(): MockWebServer {
        val puerto = ServerSocket(0).use { it.localPort }
        return levantarDeNuevo(puerto)
    }

    /** Vuelve la red: otro servidor en el mismo [puerto], con esta réplica. Bloquea. */
    fun levantarDeNuevo(puerto: Int): MockWebServer {
        val servidor = MockWebServer()
        servidor.dispatcher = this
        servidor.start(puerto)
        return servidor
    }

    companion object {
        const val RUTA_MESAS = "/restaurants/${DatosDePrueba.RESTAURANTE_1}/tables/active"
    }
}
