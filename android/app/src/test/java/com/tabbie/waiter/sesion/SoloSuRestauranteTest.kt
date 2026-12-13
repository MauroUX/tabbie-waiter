// Change tk-11-inicio-de-sesion (TK-11) · Scenario HU-01.h6 en la suite (PA-2): con la sesión
// recuperada del almacén, la consulta de T05 de RepositorioDeSalon (tal como existe, sin cambiarlo)
// va a la ruta del restaurante de esa sesión. Con la API real de ClienteHttp contra MockWebServer,
// el almacén falso (AlmacenDeSesionFalso) con una sesión del restaurante
// 22222222-2222-4222-8222-222222222222, Firebase con MockK, un Clock fijo y un registro real.
package com.tabbie.waiter.sesion

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.comun.almacenamiento.LecturaDeSesion
import com.tabbie.waiter.comun.diagnostico.RegistroEnLogcat
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.salon.ResultadoMesas
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SoloSuRestauranteTest {
    private val ahora: Instant = Instant.parse("2026-12-13T12:00:00Z")
    private val reloj: Clock = Clock.fixed(ahora, ZoneOffset.UTC)
    private val vence: Instant = Instant.parse("2026-12-13T20:00:00Z")
    private val restaurante2 = "22222222-2222-4222-8222-222222222222"

    private val servidor = MockWebServer()
    private val firebase = mockk<AutenticacionFirebase>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val almacen = AlmacenDeSesionFalso()
    private val lineas: MutableList<String> = CopyOnWriteArrayList()
    private val registro = RegistroEnLogcat(reloj) { lineas.add(it) }

    @Before
    fun arrancar() {
        servidor.start()
        every { firebase.cerrarSesion() } just runs
    }

    @After
    fun detener() {
        servidor.close()
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_h6 · con la sesión recuperada del restaurante 2, la consulta de T05 va a la ruta de ese restaurante`() =
        runTest {
            val jwt = DatosDePrueba.jwt(exp = vence)
            val sesion = SesionActiva(
                jwt = jwt,
                vence = vence,
                restaurantId = restaurante2,
                rol = "waiter"
            )
            almacen.lectura = LecturaDeSesion.Guardada(sesion)
            servidor.enqueue(
                MockResponse.Builder()
                    .code(200)
                    .addHeader("Content-Type", "application/json")
                    .body(
                        DatosDePrueba.respuestaDeT05(
                            DatosDePrueba.mesaDeT05(
                                id = 31,
                                numero = 3,
                                sesionId = 41,
                                restaurantId = restaurante2
                            )
                        )
                    )
                    .build()
            )
            val api = ClienteHttp
                .crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
                .create(ApiTabbie::class.java)
            val sesiones =
                RepositorioDeSesion(api, firebase, sesionEnMemoria, almacen, reloj, registro)
            val salon = RepositorioDeSalon(api, sesionEnMemoria, registro)

            sesiones.recuperar()
            val mesas = salon.consultarMesas()

            // Control positivo: la sesión se recuperó y la consulta trajo la mesa.
            assertEquals(EstadoDeSesion.ConSesion(sesion), sesionEnMemoria.estado.value)
            assertTrue("Se esperaban las mesas y llegó: $mesas", mesas is ResultadoMesas.Mesas)
            assertEquals(1, servidor.requestCount)
            val peticion = checkNotNull(servidor.takeRequest(1, TimeUnit.SECONDS))
            assertEquals("GET", peticion.method)
            assertEquals("/restaurants/$restaurante2/tables/active", peticion.url.encodedPath)
            assertEquals("Bearer $jwt", peticion.headers["Authorization"])
        }
}
