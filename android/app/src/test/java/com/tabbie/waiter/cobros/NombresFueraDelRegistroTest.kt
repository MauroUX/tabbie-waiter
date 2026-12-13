// Change tk-14-pagos-solicitudes (TK-14) · HU-06.h6 en el registro: el nombre del comensal, que
// Cobros ahora lee (userName, DP-84), no llega al registro de diagnóstico (PA-6), ni por la
// representación en texto de una solicitud o de su evento (design D2).
// La sincronización entera (Eventos, Salón, Cobros y el Monitor) corre contra MockWebServer, que hace
// de réplica: T05, T06, T07 y los eventos traen nombres y emails de comensales distintivos y las
// credenciales de cobro del restaurante (O4); también una solicitud de T06 que no se puede leer y un
// evento de solicitud ilegible, con su nombre y su email. Las esperas son siempre con plazo.
package com.tabbie.waiter.cobros

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.PLAZO
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.ReplicaDePrueba
import com.tabbie.waiter.Sincronizacion
import com.tabbie.waiter.cobros.SolicitudesDePrueba.solicitud
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.eventos.Eventos
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.esperarHasta
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

class NombresFueraDelRegistroTest {
    private val servidor = MockWebServer()
    private val replica = ReplicaDePrueba()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()

    // Nombres y emails que no se parecen a nada del registro.
    private val nombreT06 = "Zoilo Inventadísimo Por Consulta"
    private val emailT06 = "zoilo.inventado@example.com"
    private val nombreEvento = "Wenceslao Inventadísimo Por Evento"
    private val emailEvento = "wenceslao.inventado@example.com"
    private val nombreIlegible = "Eulalia Inventadísima Ilegible"
    private val emailIlegible = "eulalia.ilegible@example.com"
    private val nombreSinComensal = "Casimiro Inventadísimo Invitado"

    /** Una solicitud que además trae el email del comensal y credenciales de cobro (O4). */
    private fun conDatosSensibles(
        id: String,
        mesa: Int,
        sesion: Int,
        userId: String,
        nombre: String,
        email: String
    ) = SolicitudesDePrueba.json(
        id,
        mesa,
        sesion,
        userId = userId,
        userName = nombre,
        amount = "1650",
        noTipAmount = "1500",
        method = "POS",
        extras = listOf(
            "\"userEmail\":\"$email\"",
            "\"mercadoPagoToken\":\"${DatosDePrueba.MP_TOKEN_FALSO}\""
        )
    )

    @Before
    fun arrancar() {
        servidor.dispatcher = replica
        servidor.start()
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    @After
    fun detener() {
        replica.stream.soltar()
        servidor.close()
    }

    @Test
    fun `HU-06_h6 · el registro no tiene los nombres ni los emails de los comensales`() =
        runBlocking {
            replica.mesas = DatosDePrueba.respuestaDeT05(
                DatosDePrueba.mesaDeT05(id = 21, numero = 1, sesionId = 11),
                DatosDePrueba.mesaDeT05(id = 22, numero = 2, sesionId = 12),
                DatosDePrueba.mesaDeT05(id = 23, numero = 3, sesionId = 13)
            )
            val deT06 = conDatosSensibles("sol-t06", 1, 11, "101", nombreT06, emailT06)
            val sinComensal =
                conDatosSensibles("sol-guest", 3, 13, "\"guest\"", nombreSinComensal, emailT06)
            val ilegible = "{\"userName\":\"$nombreIlegible\",\"email\":\"$emailIlegible\"}"
            replica.solicitudes = "[$deT06,$sinComensal,$ilegible]"
            replica.cobros = "[${DatosDePrueba.cobroDeT07(id = 1, sesionId = 11)}]"
            val urlBase = servidor.url("/").toString()
            val api = ClienteHttp.crearRetrofit(urlBase, sesionEnMemoria)
                .create(ApiTabbie::class.java)
            val monitor = MonitorDeConexion(registro.registro)
            val cobros = RepositorioDeCobros(api, sesionEnMemoria, registro.registro)
            val sincronizacion = Sincronizacion(
                sesionEnMemoria.sesion,
                Eventos(
                    ClienteHttp.crear(sesionEnMemoria),
                    urlBase,
                    registro.registro,
                    monitor = monitor
                ),
                RepositorioDeSalon(api, sesionEnMemoria, registro.registro, monitor = monitor),
                cobros,
                monitor
            )

            withTimeout(PLAZO) {
                val app = launch { sincronizacion.correr() }
                esperarHasta("la solicitud de T06 con su nombre en el estado") {
                    cobros.estado.value.solicitudes.orEmpty().any {
                        it.id == "sol-t06" && it.nombre == nombreT06
                    }
                }
                esperarHasta("la conexión de eventos abierta") {
                    seAnoto(" conexion de eventos abierta origen=sesion respuesta=200 ")
                }
                val evento = conDatosSensibles("sol-evt", 2, 12, "102", nombreEvento, emailEvento)
                // T06 cambia justo antes de cada evento, como en la réplica: la T06 que el evento
                // saca ya ve el cambio.
                replica.stream.emitir(DatosDePrueba.EVENTO_SOLICITUD, evento) {
                    replica.solicitudes = "[$deT06,$sinComensal,$evento,$ilegible]"
                }
                replica.stream.emitir(DatosDePrueba.EVENTO_SOLICITUD, ilegible)
                replica.stream.emitir(
                    DatosDePrueba.EVENTO_SOLICITUD_QUITADA,
                    DatosDePrueba.dataDeSolicitudQuitada("sol-guest")
                ) { replica.solicitudes = "[$deT06,$evento,$ilegible]" }
                // Control positivo: cada solicitud llegó, con su nombre, y el registro la anotó.
                esperarHasta("la solicitud del evento con su nombre en el estado") {
                    cobros.estado.value.solicitudes.orEmpty().any {
                        it.id == "sol-evt" && it.nombre == nombreEvento
                    }
                }
                listOf(
                    " solicitud agregada origen=consulta solicitud=sol-t06 mesa=1 sesion=11",
                    " solicitud agregada origen=evento solicitud=sol-evt mesa=2 sesion=12",
                    " solicitud quitada origen=evento solicitud=sol-guest mesa=3 sesion=13",
                    " evento de solicitud ilegible origen=evento"
                ).forEach { texto -> esperarHasta(texto) { seAnoto(texto) } }
                esperarHasta("la T06 con una solicitud ilegible anotada") {
                    seAnoto(" ilegibles=1")
                }
                app.cancelAndJoin()
            }

            val prohibidos = mapOf(
                "el nombre de T06" to nombreT06,
                "el nombre del evento" to nombreEvento,
                "el nombre de la solicitud ilegible" to nombreIlegible,
                "el nombre de la solicitud sin comensal" to nombreSinComensal,
                "un apellido inventado" to "Inventadísim",
                "el email de T06" to emailT06,
                "el email del evento" to emailEvento,
                "el email de la solicitud ilegible" to emailIlegible,
                "un email" to "@",
                "el nombre de un comensal de T05" to DatosDePrueba.nombreDeComensal(1),
                "el email de un comensal de T05" to DatosDePrueba.emailDeComensal(1),
                "una credencial de cobro" to "FALSO-NO-ES-MERCADOPAGO",
                "el token de MercadoPago" to DatosDePrueba.MP_TOKEN_FALSO,
                "el refresh token de MercadoPago" to DatosDePrueba.MP_REFRESH_FALSO
            )
            registro.lineas.forEachIndexed { indice, linea ->
                prohibidos.forEach { (que, valor) ->
                    assertFalse("La línea $indice contiene $que", linea.contains(valor))
                }
            }
        }

    @Test
    fun `HU-06_h6 · el toString de la solicitud y de su evento no tiene el nombre`() {
        val leida = solicitud("sol-1", 1, 11, nombre = nombreEvento)
        val evento = EventoDeTabbie.SolicitudPedida(leida)

        // Control positivo: la solicitud lleva el nombre.
        assertEquals(nombreEvento, evento.solicitud.nombre)
        listOf(leida.toString(), evento.toString()).forEach { texto ->
            assertFalse("Tiene el nombre: $texto", texto.contains(nombreEvento))
            assertFalse("Tiene parte del nombre: $texto", texto.contains("Wenceslao"))
        }
    }

    private fun seAnoto(texto: String): Boolean = registro.lineas.any { it.contains(texto) }
}
