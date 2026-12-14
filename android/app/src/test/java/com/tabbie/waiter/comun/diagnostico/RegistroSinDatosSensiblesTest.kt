// Change tk-04-app-base (TK-04) · El registro de diagnóstico no anota datos sensibles (PA-6; WS-c1,
// en parte; DoD propia del ticket).
// Recorre el flujo completo, inicio de sesión y primera consulta de mesas, con MockWebServer como
// réplica y respuestas que traen todo lo que excluye PA-6: el JWT, el email y el nombre del mozo,
// los emails y nombres de los comensales y las credenciales de cobro del restaurante (O4).
// Change tk-05-eventos-y-consulta-periodica (TK-05): se le suma el flujo con la conexión de eventos,
// T06 y T07, con nombres y emails en todo, y con eventos ilegibles que también los traen (WS-c2, WS-c3).
// Change tk-06-aviso-y-reconexion (TK-06): la sincronización se arma con un Monitor de conexión
// compartido por el Salón y Eventos (DP-123). Lo que afirma no cambia.
// Change tk-11-inicio-de-sesion (TK-11): RepositorioDeSesion recibe además el almacén de la sesión
// y un Clock (design D3): se construye con el almacén falso (AlmacenDeSesionFalso) y el reloj fijo
// de DatosDePrueba, y Firebase responde a cerrarSesion() (D4). Lo que afirma no cambia; que
// "sesion recuperada" no lleva el JWT lo comprueba RecuperacionDeLaSesionTest.
package com.tabbie.waiter.comun.diagnostico

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.PLAZO
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.ReplicaDePrueba
import com.tabbie.waiter.Sincronizacion
import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.comun.eventos.Eventos
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.esperarHasta
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.salon.ResultadoMesas
import com.tabbie.waiter.sesion.AlmacenDeSesionFalso
import com.tabbie.waiter.sesion.AutenticacionFirebase
import com.tabbie.waiter.sesion.RepositorioDeSesion
import com.tabbie.waiter.sesion.ResultadoFirebase
import com.tabbie.waiter.sesion.ResultadoInicioDeSesion
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RegistroSinDatosSensiblesTest {
    private val servidor = MockWebServer()
    private val firebase = mockk<AutenticacionFirebase>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val almacen = AlmacenDeSesionFalso()
    private val registro = RegistroEnLista()
    private val jwt = DatosDePrueba.jwt(exp = DatosDePrueba.VENCE)
    private val replica = ReplicaDePrueba()
    private val nombreIlegible = "Comensal Inventado Del Evento Ilegible"
    private val emailIlegible = "comensal.ilegible@example.com"

    @Before
    fun arrancar() {
        servidor.start()
        every { firebase.cerrarSesion() } just runs
    }

    @After
    fun detener() {
        replica.stream.soltar()
        servidor.close()
    }

    private fun respuesta(codigo: Int, cuerpo: String): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Content-Type", "application/json")
        .body(cuerpo)
        .build()

    private fun repositorioDeSesion(api: ApiTabbie) = RepositorioDeSesion(
        api,
        firebase,
        sesionEnMemoria,
        almacen,
        DatosDePrueba.RELOJ,
        registro.registro
    )

    /** Lo que ninguna línea puede contener, con una descripción que no lo repite. */
    private fun prohibidos(): Map<String, String> {
        val partesDelJwt = jwt.split('.')
        return buildMap {
            put("el JWT", jwt)
            put("el encabezado del JWT", partesDelJwt[0])
            put("el payload del JWT", partesDelJwt[1])
            put("la firma del JWT", partesDelJwt[2])
            put(
                "el payload del JWT sin codificar",
                DatosDePrueba.payloadDelJwt(DatosDePrueba.VENCE)
            )
            put("Bearer", "Bearer")
            put("token=", "token=")
            put("access_token", "access_token")
            put("el ID token", DatosDePrueba.ID_TOKEN_SINTETICO)
            put("la contraseña", DatosDePrueba.CONTRASENA_SINTETICA)
            put("un email", "@")
            put("el email del mozo", DatosDePrueba.EMAIL_MOZO)
            put("el nombre del mozo", DatosDePrueba.NOMBRE_MOZO)
            for (numero in 1..2) {
                put(
                    "el email del comensal de la mesa $numero",
                    DatosDePrueba.emailDeComensal(numero)
                )
                put(
                    "el nombre del comensal de la mesa $numero",
                    DatosDePrueba.nombreDeComensal(numero)
                )
            }
            put("una credencial de cobro", "FALSO-NO-ES-MERCADOPAGO")
            put("el token de MercadoPago", DatosDePrueba.MP_TOKEN_FALSO)
            put("el refresh token de MercadoPago", DatosDePrueba.MP_REFRESH_FALSO)
            put("la URL del servidor", servidor.url("/").toString())
            put("el host y el puerto del servidor", "${servidor.hostName}:${servidor.port}")
            put("una ruta de la API", "/restaurants/")
            put("un cuerpo de respuesta", "{")
        }
    }

    @Test
    fun `WS-c1 · el registro del inicio de sesión y las mesas no tiene datos sensibles`() =
        runTest {
            coEvery {
                firebase.iniciarSesion(DatosDePrueba.EMAIL_MOZO, DatosDePrueba.CONTRASENA_SINTETICA)
            } returns ResultadoFirebase.IdToken(DatosDePrueba.ID_TOKEN_SINTETICO)
            servidor.enqueue(respuesta(201, DatosDePrueba.respuestaDeCanje(jwt)))
            servidor.enqueue(
                respuesta(
                    200,
                    DatosDePrueba.respuestaDeT05(
                        DatosDePrueba.mesaDeT05(id = 21, numero = 1, sesionId = 11),
                        DatosDePrueba.mesaDeT05(id = 22, numero = 2, sesionId = 12)
                    )
                )
            )
            val api = ClienteHttp
                .crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
                .create(ApiTabbie::class.java)
            val sesion = repositorioDeSesion(api)
            val salon = RepositorioDeSalon(api, sesionEnMemoria, registro.registro)

            val inicio = sesion.iniciarSesion(
                DatosDePrueba.EMAIL_MOZO,
                DatosDePrueba.CONTRASENA_SINTETICA
            )
            val mesas = salon.consultarMesas()

            // Control positivo: el flujo pasó y el registro anotó las dos líneas.
            assertEquals(ResultadoInicioDeSesion.Iniciada, inicio)
            assertTrue("Se esperaban las mesas y llegó: $mesas", mesas is ResultadoMesas.Mesas)
            val lineas = registro.lineas.toList()
            assertTrue("Se esperaban al menos 2 líneas", lineas.size >= 2)
            assertTrue(lineas.any { it.contains(" sesion iniciada origen=inicio-de-sesion ") })
            assertTrue(lineas.any { it.contains(" mesas actualizadas origen=consulta ") })

            lineas.forEachIndexed { indice, linea ->
                prohibidos().forEach { (que, valor) ->
                    assertFalse("La línea $indice contiene $que", linea.contains(valor))
                }
            }
        }

    /** Un body de pedido confirmado que además trae el nombre y el email del comensal. */
    private fun pedidoConDatosPersonales(conPedido: Boolean): String {
        val body = buildJsonObject {
            if (conPedido) put("orderId", 501)
            put("tableNumber", 1)
            put("tableSessionId", 11)
            put("userName", nombreIlegible)
            put("email", emailIlegible)
        }
        return buildJsonObject { put("body", body.toString()) }.toString()
    }

    private fun emitirLosEventos() {
        val stream = replica.stream
        val sinId = "{\"userName\":\"$nombreIlegible\",\"email\":\"$emailIlegible\"}"
        stream.emitir(DatosDePrueba.EVENTO_PEDIDO, pedidoConDatosPersonales(conPedido = true))
        stream.emitir(DatosDePrueba.EVENTO_PEDIDO, pedidoConDatosPersonales(conPedido = false))
        stream.emitir(DatosDePrueba.EVENTO_PEDIDO, "$nombreIlegible $emailIlegible")
        stream.emitir(
            DatosDePrueba.EVENTO_SOLICITUD,
            DatosDePrueba.solicitud("sol-2", numeroDeMesa = 2, sesionId = 12)
        )
        stream.emitir(DatosDePrueba.EVENTO_SOLICITUD, sinId)
        stream.emitir(DatosDePrueba.EVENTO_SOLICITUD_QUITADA, sinId)
        stream.emitir(
            DatosDePrueba.EVENTO_SOLICITUD_QUITADA,
            DatosDePrueba.dataDeSolicitudQuitada("sol-1")
        )
        stream.emitir("otro-evento", sinId)
    }

    @Test
    fun `WS-c3 · el registro de los eventos y los cobros no tiene datos sensibles`() = runBlocking {
        coEvery {
            firebase.iniciarSesion(DatosDePrueba.EMAIL_MOZO, DatosDePrueba.CONTRASENA_SINTETICA)
        } returns ResultadoFirebase.IdToken(DatosDePrueba.ID_TOKEN_SINTETICO)
        replica.canje = DatosDePrueba.respuestaDeCanje(jwt)
        replica.mesas = DatosDePrueba.respuestaDeT05(
            DatosDePrueba.mesaDeT05(id = 21, numero = 1, sesionId = 11),
            DatosDePrueba.mesaDeT05(id = 22, numero = 2, sesionId = 12)
        )
        // T06 trae también una que no se puede leer, con el nombre del comensal.
        replica.solicitudes = "[" +
            DatosDePrueba.solicitud("sol-1", numeroDeMesa = 1, sesionId = 11) + "," +
            "{\"userName\":\"$nombreIlegible\",\"email\":\"$emailIlegible\"}]"
        replica.cobros = "[${DatosDePrueba.cobroDeT07(id = 1, sesionId = 11)}]"
        servidor.dispatcher = replica
        val urlBase = servidor.url("/").toString()
        val api = ClienteHttp.crearRetrofit(urlBase, sesionEnMemoria)
            .create(ApiTabbie::class.java)
        val monitor = MonitorDeConexion(registro.registro)
        val sincronizacion = Sincronizacion(
            sesionEnMemoria.sesion,
            Eventos(
                ClienteHttp.crear(sesionEnMemoria),
                urlBase,
                registro.registro,
                monitor = monitor
            ),
            RepositorioDeSalon(api, sesionEnMemoria, registro.registro, monitor = monitor),
            RepositorioDeCobros(api, sesionEnMemoria, registro.registro),
            monitor
        )

        withTimeout(PLAZO) {
            val app = launch { sincronizacion.correr() }
            repositorioDeSesion(api)
                .iniciarSesion(DatosDePrueba.EMAIL_MOZO, DatosDePrueba.CONTRASENA_SINTETICA)
            // Control positivo: pasó todo, y el registro lo anotó.
            val antes = listOf(
                " conexion de eventos abierta origen=sesion respuesta=200 vence=",
                " mesas actualizadas origen=consulta cantidad=2 ",
                " solicitudes actualizadas origen=consulta cantidad=1 ilegibles=1",
                " solicitud agregada origen=consulta solicitud=sol-1 ",
                " cobros actualizados origen=consulta sesion=12 cantidad=1"
            )
            antes.forEach { texto -> esperarHasta(texto) { seAnoto(texto) } }
            emitirLosEventos()
            val despues = listOf(
                " evento de pedido recibido origen=evento pedido=501 mesa=1 sesion=11",
                " solicitud agregada origen=evento solicitud=sol-2 mesa=2 sesion=12",
                " solicitud quitada origen=evento solicitud=sol-1 mesa=1 sesion=11"
            )
            despues.forEach { texto -> esperarHasta(texto) { seAnoto(texto) } }
            esperarHasta("los eventos ilegibles") {
                cuantos(" evento de pedido ilegible origen=evento") == 2 &&
                    cuantos(" evento de solicitud ilegible origen=evento") == 2
            }
            app.cancelAndJoin()
        }

        val quePide = prohibidos() + mapOf(
            "el nombre de un evento ilegible" to nombreIlegible,
            "el email de un evento ilegible" to emailIlegible,
            "la ruta del stream" to "/sse/waiters",
            "la ruta de las solicitudes" to "/payments",
            "la ruta de los cobros" to "/table-sessions"
        )
        registro.lineas.forEachIndexed { indice, linea ->
            quePide.forEach { (que, valor) ->
                assertFalse("La línea $indice contiene $que", linea.contains(valor))
            }
        }
    }

    private fun seAnoto(texto: String): Boolean = cuantos(texto) > 0

    private fun cuantos(texto: String): Int = registro.lineas.count { it.contains(texto) }
}
