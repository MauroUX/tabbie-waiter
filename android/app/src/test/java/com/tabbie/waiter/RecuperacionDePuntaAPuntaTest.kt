// Change tk-06-aviso-y-reconexion (TK-06) · WS-c7 de punta a punta, en la suite (DP-122, design D8):
// la app real (la sincronización, el Monitor con el umbral acortado a 1500 ms, el Salón, Cobros y
// Eventos) contra MockWebServer, que hace de réplica con dos mesas, y una prueba por forma de corte.
// - Sin red: MockWebServer se cierra y vuelve a levantarse en el mismo puerto.
// - No responde: MockWebServer lee cada petición y no la contesta nunca; lo retenido sigue sin
//   contestarse al volver.
// Cubre: aparece el aviso; al volver, sin que la prueba toque la app, se anotan las mesas, las
// solicitudes y los cobros de las dos sesiones con origen reconexion, la conexión de eventos
// reabierta y el aviso quitado; todas las peticiones son GET; y el registro no tiene nada de PA-6.
// Los 5 s y las 10 repeticiones se miden en tiempo real, fuera de la CI (CortesEnTiempoRealTest).
package com.tabbie.waiter

import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.comun.eventos.Eventos
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RecuperacionDePuntaAPuntaTest {
    private val cortes = ReplicaConCortes()
    private var servidor = MockWebServer()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()
    private val jwt = DatosDePrueba.jwt(exp = DatosDePrueba.VENCE)
    private val emailIlegible = "comensal.ilegible@example.com"
    private lateinit var sincronizacion: Sincronizacion

    @Before
    fun arrancar() {
        cortes.replica.mesas = DatosDePrueba.respuestaDeT05(
            DatosDePrueba.mesaDeT05(id = 21, numero = 1, sesionId = 11),
            DatosDePrueba.mesaDeT05(id = 22, numero = 2, sesionId = 12)
        )
        // T06 trae también una que no se puede leer, con un email.
        cortes.replica.solicitudes = "[" +
            DatosDePrueba.solicitud("sol-1", numeroDeMesa = 1, sesionId = 11) + "," +
            "{\"userName\":\"Comensal Inventado Ilegible\",\"email\":\"$emailIlegible\"}]"
        cortes.replica.cobros = "[${DatosDePrueba.cobroDeT07(id = 1, sesionId = 11)}]"
        servidor.dispatcher = cortes
        servidor.start()
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
        val urlBase = servidor.url("/").toString()
        val api = ClienteHttp.crearRetrofit(urlBase, sesionEnMemoria).create(ApiTabbie::class.java)
        val monitor = MonitorDeConexion(registro.registro, avisoA = 1_500.milliseconds)
        sincronizacion = Sincronizacion(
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
    }

    @After
    fun detener() {
        cortes.soltarLosStreams()
        servidor.close()
    }

    private fun anoto(texto: String) = registro.lineas.any { it.contains(texto) }

    private fun cuantas(texto: String) = registro.lineas.count { it.contains(texto) }

    /** La app con la sesión iniciada y al día: la conexión abierta y la primera de cada consulta. */
    private val alDia = listOf(
        " conexion de eventos abierta origen=sesion respuesta=200 ",
        " mesas actualizadas origen=consulta cantidad=2 sesiones=[11,12]",
        " solicitudes actualizadas origen=consulta cantidad=1 ilegibles=1",
        " cobros actualizados origen=consulta sesion=11 cantidad=1",
        " cobros actualizados origen=consulta sesion=12 cantidad=1"
    )

    /** Lo que anota la recuperación, en cualquier orden. */
    private val recuperacion = listOf(
        " mesas actualizadas origen=reconexion cantidad=2 sesiones=[11,12]",
        " solicitudes actualizadas origen=reconexion cantidad=1 ilegibles=1",
        " cobros actualizados origen=reconexion sesion=11 cantidad=1",
        " cobros actualizados origen=reconexion sesion=12 cantidad=1",
        " conexion de eventos abierta origen=reconexion respuesta=200 vence=2026-11-20T06:00:00Z",
        " aviso de sin conexion quitado origen=monitor"
    )

    private val mostrado = " aviso de sin conexion mostrado origen=monitor"

    /** Arranca la app, corta con [cortar], espera el aviso, restablece con [restablecer] y espera la recuperación. */
    private fun cortarYVolver(
        cortar: () -> Unit,
        restablecer: () -> Unit,
        cierraPorElCorte: Boolean
    ) = runBlocking {
        withTimeout(40.seconds) {
            val app = launch { sincronizacion.correr() }
            alDia.forEach { texto -> esperarHasta("al día: $texto") { anoto(texto) } }
            // Control positivo: antes del corte no hay nada de la recuperación.
            assertFalse(recuperacion.any { anoto(it) })
            val peticionesAntes = cortes.peticiones.size

            withContext(Dispatchers.IO) { cortar() }
            esperarHasta("aparece el aviso") { anoto(mostrado) }
            if (cierraPorElCorte) {
                esperarHasta("se cierra la conexión de eventos por el corte") {
                    anoto(" conexion de eventos cerrada origen=eventos motivo=corte-detectado")
                }
            }
            val desde = registro.lineas.size

            withContext(Dispatchers.IO) { restablecer() }
            recuperacion.forEach { texto ->
                esperarHasta("la recuperación: $texto") {
                    registro.lineas.drop(desde).any { it.contains(texto) }
                }
            }
            app.cancelAndJoin()

            assertEquals("El aviso se anotó más de una vez", 1, cuantas(mostrado))
            assertEquals(1, cuantas(" aviso de sin conexion quitado origen=monitor"))
            val desdeElCorte = cortes.peticiones.drop(peticionesAntes)
            assertTrue("No llegó ninguna petición después del corte", desdeElCorte.isNotEmpty())
            val noGet = cortes.peticiones.filterNot { it.startsWith("GET ") }
            assertEquals("Llegaron peticiones que no son GET", emptyList<String>(), noGet)
        }
        sinDatosSensibles()
    }

    private fun sinDatosSensibles() {
        val partesDelJwt = jwt.split('.')
        val prohibidos = mapOf(
            "un email" to "@",
            "Bearer" to "Bearer",
            "token" to "token",
            "el JWT" to jwt,
            "el encabezado del JWT" to partesDelJwt[0],
            "el payload del JWT" to partesDelJwt[1],
            "la firma del JWT" to partesDelJwt[2]
        )
        registro.lineas.forEachIndexed { indice, linea ->
            prohibidos.forEach { (que, valor) ->
                assertFalse("La línea $indice contiene $que", linea.contains(valor))
            }
        }
    }

    @Test
    fun `WS-c7 · sin red, aparece el aviso y al volver se recupera entero, solo con GET`() {
        val puerto = servidor.port
        cortarYVolver(
            cortar = { cortes.cortarSinRed(servidor) },
            restablecer = { servidor = cortes.levantarDeNuevo(puerto) },
            cierraPorElCorte = false
        )
    }

    @Test
    fun `WS-c7 · no responde, aparece el aviso y al volver se recupera entero, solo con GET`() {
        cortarYVolver(
            cortar = { cortes.cortado = true },
            restablecer = { cortes.cortado = false },
            cierraPorElCorte = true
        )
    }
}
