// Change tk-05-eventos-y-consulta-periodica (TK-05) · WS-c2 y WS-c3 de punta a punta, en local: la
// sincronización, los repositorios y la conexión de eventos reales contra MockWebServer, que hace de
// réplica. Los 2 s y las 20 repeticiones se miden en el emulador, contra la réplica.
// Cubre: el pedido que llega por un evento y entra al estado por T05, con origen evento; el evento
// ilegible, que no corta la conexión; y la solicitud de cobro que entra y sale por evento.
// Change tk-06-aviso-y-reconexion (TK-06): el armado comparte un Monitor de conexión entre el Salón,
// Eventos y la sincronización (DP-123). Con T05 cada 1 s (DP-115), en el pedido que llega por evento
// y en el evento ilegible la réplica agrega cada pedido a T05 justo antes de escribir su evento, así
// la T05 que el evento dispara ya lo ve y la periódica no lo trae antes.
// Change tk-14-pagos-solicitudes (TK-14): la solicitud esperada lleva el nombre que manda el JSON (userName), que Cobros ahora lee.
// Change tk-10-tarjeta-y-cronometro (TK-10) · Cada pedido esperado lleva el confirmedAt de
// pedidoDeT05 (confirmadoEn). mesaConPedidos no trae restaurante, comensales, pagado, createdAt ni
// ayuda, así que lo demás de la mesa queda con sus valores por defecto.
package com.tabbie.waiter

import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.cobros.SolicitudDeCobro
import com.tabbie.waiter.comun.eventos.Eventos
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.salon.EstadoDePedido
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.Pedido
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.math.BigDecimal
import java.time.Instant
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class EventosDePuntaAPuntaTest {
    private val replica = ReplicaDePrueba()
    private val servidor = MockWebServer()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA
    private val sinPedidos = EstadoSalon.ConMesas(listOf(MesaActiva(1, 11)))

    private lateinit var salon: RepositorioDeSalon
    private lateinit var cobros: RepositorioDeCobros
    private lateinit var sincronizacion: Sincronizacion

    @Before
    fun arrancar() {
        servidor.dispatcher = replica
        servidor.start()
        replica.mesas = mesaCon()
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
        val urlBase = servidor.url("/").toString()
        val api = ClienteHttp.crearRetrofit(urlBase, sesionEnMemoria).create(ApiTabbie::class.java)
        val monitor = MonitorDeConexion(registro.registro)
        val eventos = Eventos(
            ClienteHttp.crear(sesionEnMemoria),
            urlBase,
            registro.registro,
            monitor = monitor
        )
        salon = RepositorioDeSalon(api, sesionEnMemoria, registro.registro, monitor = monitor)
        cobros = RepositorioDeCobros(api, sesionEnMemoria, registro.registro)
        sincronizacion = Sincronizacion(sesionEnMemoria.sesion, eventos, salon, cobros, monitor)
    }

    @After
    fun detener() {
        replica.stream.soltar()
        servidor.close()
    }

    /** T05 con la mesa 1, sesión 11, y [confirmados] en ella. */
    private fun mesaCon(vararg confirmados: Int): String {
        val pedidos = confirmados.map { DatosDePrueba.pedidoDeT05(it, "confirmed", 1) }
        return DatosDePrueba.respuestaDeT05(
            DatosDePrueba.mesaConPedidos(21, 1, 11, *pedidos.toTypedArray())
        )
    }

    private fun estadoCon(vararg confirmados: Int) = EstadoSalon.ConMesas(
        listOf(
            MesaActiva(
                1,
                11,
                confirmados.map {
                    Pedido(
                        it,
                        EstadoDePedido.CONFIRMADO,
                        confirmadoEn = Instant.parse("2026-11-19T21:36:00Z")
                    )
                }
            )
        )
    )

    /** La app con la sesión iniciada, con su primera consulta hecha y la conexión abierta. */
    private fun conLaAppAbierta(prueba: suspend () -> Unit) = runBlocking {
        withTimeout(PLAZO) {
            val app = launch { sincronizacion.correr() }
            esperarHasta("la primera consulta de mesas, sin pedidos") {
                salon.estado.value == sinPedidos
            }
            esperarHasta("la primera consulta de solicitudes, vacía") {
                cobros.estado.value.solicitudes == emptyList<SolicitudDeCobro>()
            }
            esperarHasta("la conexión de eventos abierta") {
                cuantas(
                    "conexion de eventos abierta origen=sesion respuesta=200 " +
                        "vence=2026-11-20T06:00:00Z"
                ) == 1
            }
            prueba()
            assertEquals(
                "La app abrió más de una conexión de eventos",
                1,
                replica.rutas.count { it == ReplicaDePrueba.RUTA_EVENTOS }
            )
            app.cancelAndJoin()
        }
    }

    /** Cuántas líneas del registro son exactamente [texto], después de la hora. */
    private fun cuantas(texto: String): Int = registro.lineas.count { it == "$hora $texto" }

    private fun cuantasDicen(texto: String): Int = registro.lineas.count { it.contains(texto) }

    private suspend fun seAnotaUnaVez(texto: String) {
        esperarHasta("el registro anota: $texto") { cuantas(texto) > 0 }
        assertEquals("Se anotó más de una vez: $texto", 1, cuantas(texto))
    }

    @Test
    fun `WS-c2 · un pedido confirmado llega por evento y queda en el estado`() = conLaAppAbierta {
        // Control positivo: antes del evento, el pedido no estaba.
        assertEquals(0, cuantasDicen("pedido confirmado"))

        // T05 trae el pedido justo antes de que se escriba el evento: si no, la periódica lo traería
        // antes, y si fuera después, la T05 del evento todavía no lo vería.
        replica.stream.emitir(
            DatosDePrueba.EVENTO_PEDIDO,
            DatosDePrueba.dataDePedido(601, numeroDeMesa = 1, sesionId = 11),
            antesDeEscribir = { replica.mesas = mesaCon(601) }
        )

        esperarHasta("el pedido en el estado") { salon.estado.value == estadoCon(601) }
        seAnotaUnaVez("evento de pedido recibido origen=evento pedido=601 mesa=1 sesion=11")
        seAnotaUnaVez("pedido confirmado origen=evento pedido=601 mesa=1 sesion=11")
        assertEquals(1, cuantasDicen("pedido confirmado"))
    }

    @Test
    fun `WS-c2 · un evento ilegible consulta las mesas y la conexión sigue`() = conLaAppAbierta {
        replica.stream.emitir(
            DatosDePrueba.EVENTO_PEDIDO,
            "esto no es JSON",
            antesDeEscribir = { replica.mesas = mesaCon(601) }
        )

        esperarHasta("el primer pedido en el estado") { salon.estado.value == estadoCon(601) }
        seAnotaUnaVez("evento de pedido ilegible origen=evento")
        seAnotaUnaVez("pedido confirmado origen=evento pedido=601 mesa=1 sesion=11")

        replica.stream.emitir(
            DatosDePrueba.EVENTO_PEDIDO,
            DatosDePrueba.dataDePedido(602, numeroDeMesa = 1, sesionId = 11),
            antesDeEscribir = { replica.mesas = mesaCon(601, 602) }
        )

        esperarHasta("el segundo pedido en el estado") {
            salon.estado.value == estadoCon(601, 602)
        }
        seAnotaUnaVez("pedido confirmado origen=evento pedido=602 mesa=1 sesion=11")
        assertEquals(0, cuantasDicen("conexion de eventos cerrada"))
    }

    @Test
    fun `WS-c3 · una solicitud de cobro llega por evento, y otro evento la quita`() =
        conLaAppAbierta {
            val json = DatosDePrueba.solicitud("sol-1", numeroDeMesa = 1, sesionId = 11)
            replica.solicitudes = "[$json]"

            replica.stream.emitir(DatosDePrueba.EVENTO_SOLICITUD, json)

            val solicitud = SolicitudDeCobro(
                id = "sol-1",
                mesa = 1,
                sesionDeMesaId = 11,
                userId = "101",
                monto = BigDecimal("1500"),
                montoSinPropina = BigDecimal("1400"),
                metodo = "Cash",
                nombre = DatosDePrueba.nombreDeComensal(1)
            )
            esperarHasta("la solicitud en el estado") {
                cobros.estado.value.solicitudes == listOf(solicitud)
            }
            seAnotaUnaVez("solicitud agregada origen=evento solicitud=sol-1 mesa=1 sesion=11")
            esperarHasta("T06 después del evento") {
                replica.rutas.count { it == ReplicaDePrueba.RUTA_SOLICITUDES } >= 2
            }

            replica.solicitudes = "[]"
            replica.stream.emitir(
                DatosDePrueba.EVENTO_SOLICITUD_QUITADA,
                DatosDePrueba.dataDeSolicitudQuitada("sol-1")
            )

            esperarHasta("la solicitud fuera del estado") {
                cobros.estado.value.solicitudes == emptyList<SolicitudDeCobro>()
            }
            seAnotaUnaVez("solicitud quitada origen=evento solicitud=sol-1 mesa=1 sesion=11")
            assertEquals(1, cuantasDicen("solicitud agregada"))
        }
}
