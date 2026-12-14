// Change tk-07-cliente-de-acciones (TK-07) · Revisión adversarial del PR #30, hallazgo R4: la
// sesión cambia mientras la actualización de mesas y solicitudes está en curso. MockWebServer hace
// de réplica y retiene la T05 y la T06 hasta que la prueba las suelta; la app es la real: la sesión
// en memoria, el cliente HTTP, el Salón y Cobros (con su tope de IO), y
// ActualizacionDeSalonYCobros(salon, cobros, sesionEnMemoria.sesion), que vigila la sesión. En
// runBlocking: la actualización corre en Dispatchers.Default, y la prueba espera a que T05 y T06
// lleguen a la réplica antes de cambiar la sesión. Con la sesión cambiada, espera a que la
// actualización termine y recién entonces las suelta: el vigilante cancela las consultas desde otro
// hilo, y soltarlas antes deja una carrera entre esa cancelación y la respuesta que se aplica. Cubre:
// - con la sesión del restaurante 1, T05 y T06 retenidas, se guarda la sesión de otro restaurante:
//   actualizar() devuelve Actualizacion(SinSesion, SinSesion) sin esperar las respuestas, y una vez
//   sueltas (T05 con la mesa 1 activa) el Salón no pasa a ConMesas;
// - con ClienteDeAcciones encima: la línea de la actualización dice mesas=sin-sesion
//   solicitudes=sin-sesion, y sigue accion terminada;
// - controles: sin cambio de sesión, la misma actualización aplica la mesa y devuelve Mesas(...); y
//   si quien llama cancela, la cancelación sale hacia quien llama, no se convierte en SinSesion.
// Change tk-14-pagos-solicitudes (TK-14): la solicitud esperada lleva el nombre que manda el JSON (userName), que Cobros ahora lee.
// Change tk-10-tarjeta-y-cronometro (TK-10) · La mesa esperada suma lo que ya traía su sesión de
// mesaDeT05 (comensales, pagado, ocupación, ayuda y umbrales) y el confirmedAt del pedido 501.
package com.tabbie.waiter.comun.red

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.cobros.ResultadoDeSolicitudes
import com.tabbie.waiter.cobros.SolicitudDeCobro
import com.tabbie.waiter.salon.Comensales
import com.tabbie.waiter.salon.EstadoDePedido
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.Pedido
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.salon.ResultadoMesas
import com.tabbie.waiter.salon.Umbrales
import com.tabbie.waiter.sesion.SesionActiva
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.math.BigDecimal
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CambioDeSesionEnLaActualizacionTest {
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA
    private val otroRestaurante = "22222222-2222-4222-8222-222222222222"

    /** Responde T05 con la mesa 1 activa y T06 con sol-1, cada una retenida hasta [soltar]. */
    private class ReplicaQueRetiene : Dispatcher() {
        val peticiones: MutableList<String> = CopyOnWriteArrayList()

        /** Se libera cuando llegaron la T05 y la T06. */
        val llegaronLasDos = CountDownLatch(2)

        /** Suelta las respuestas retenidas. */
        val soltar = CountDownLatch(1)

        private fun json(codigo: Int, cuerpo: String): MockResponse = MockResponse.Builder()
            .code(codigo)
            .addHeader("Content-Type", "application/json")
            .body(cuerpo)
            .build()

        override fun dispatch(request: RecordedRequest): MockResponse {
            val peticion = "${request.method} ${request.url.encodedPath}"
            peticiones.add(peticion)
            val respuesta = when (peticion) {
                PETICION_T05 -> json(
                    200,
                    DatosDePrueba.respuestaDeT05(
                        DatosDePrueba.mesaDeT05(id = 21, numero = 1, sesionId = 11)
                    )
                )

                PETICION_T06 -> json(
                    200,
                    "[${DatosDePrueba.solicitud("sol-1", numeroDeMesa = 1, sesionId = 11)}]"
                )

                else -> return json(404, "{}")
            }
            llegaronLasDos.countDown()
            soltar.await(PLAZO_EN_SEGUNDOS, TimeUnit.SECONDS)
            return respuesta
        }
    }

    private val replica = ReplicaQueRetiene()
    private val servidor = MockWebServer()
    private val sesionEnMemoria = SesionEnMemoria()

    @Before
    fun arrancar() {
        servidor.dispatcher = replica
        servidor.start()
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    @After
    fun detener() {
        replica.soltar.countDown()
        servidor.close()
    }

    private val api by lazy {
        ClienteHttp.crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
            .create(ApiTabbie::class.java)
    }
    private val salon by lazy { RepositorioDeSalon(api, sesionEnMemoria, registro.registro) }
    private val cobros by lazy { RepositorioDeCobros(api, sesionEnMemoria, registro.registro) }
    private val actualizacion by lazy {
        ActualizacionDeSalonYCobros(salon, cobros, sesionEnMemoria.sesion)
    }

    private val sesionDeOtroRestaurante = SesionActiva(
        jwt = DatosDePrueba.jwt(exp = DatosDePrueba.VENCE),
        vence = DatosDePrueba.VENCE,
        restaurantId = otroRestaurante,
        rol = "waiter"
    )

    private val mesa1 = MesaActiva(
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
    private val sinSesion =
        Actualizacion(ResultadoMesas.SinSesion, ResultadoDeSolicitudes.SinSesion)

    /** Espera, sin ocupar el hilo de la prueba, a que T05 y T06 lleguen a la réplica. */
    private suspend fun esperarQueLleguenLasDos() {
        val llegaron = withContext(Dispatchers.IO) {
            replica.llegaronLasDos.await(PLAZO_EN_SEGUNDOS, TimeUnit.SECONDS)
        }
        assertTrue("T05 y T06 no llegaron a la réplica: ${replica.peticiones}", llegaron)
        assertEquals(
            listOf(PETICION_T05, PETICION_T06).sorted(),
            replica.peticiones.toList().sorted()
        )
    }

    @Test
    fun `R4 · la sesión cambia con T05 y T06 en curso, el Salón no cambia y es SinSesion`() =
        runBlocking {
            val antes = salon.estado.value
            val enCurso = async(Dispatchers.Default) { actualizacion.actualizar() }
            esperarQueLleguenLasDos()

            sesionEnMemoria.guardar(sesionDeOtroRestaurante)
            val resultado = enCurso.await()
            replica.soltar.countDown()

            assertEquals(sinSesion, resultado)
            assertEquals(antes, salon.estado.value)
            assertFalse(
                "El Salón aplicó la mesa del restaurante anterior: ${salon.estado.value}",
                salon.estado.value is EstadoSalon.ConMesas
            )
            assertNull(
                "Cobros aplicó las solicitudes del restaurante anterior",
                cobros.estado.value.solicitudes
            )
        }

    @Test
    fun `R4 · con el cliente de las acciones, la actualización anota sin-sesion y termina`() =
        runBlocking {
            val acciones = ClienteDeAcciones(actualizacion, registro.registro)
            val enCurso = async(Dispatchers.Default) {
                acciones.ejecutar("T11") { enviar { "hecha" } }
            }
            esperarQueLleguenLasDos()

            sesionEnMemoria.guardar(sesionDeOtroRestaurante)
            val terminada = enCurso.await()
            replica.soltar.countDown()

            assertEquals(ResultadoDeAccion.Hecha("hecha"), terminada.envio)
            assertEquals(sinSesion, terminada.actualizacion)
            assertEquals(
                listOf(
                    "$hora actualizacion antes de terminar origen=accion accion=T11 " +
                        "mesas=sin-sesion solicitudes=sin-sesion",
                    "$hora accion terminada origen=accion accion=T11"
                ),
                registro.lineas.filter { it.contains(" accion=T11") }.takeLast(2)
            )
        }

    @Test
    fun `R4 · control, sin cambio de sesión la actualización aplica la mesa y devuelve Mesas`() =
        runBlocking {
            val enCurso = async(Dispatchers.Default) { actualizacion.actualizar() }
            esperarQueLleguenLasDos()

            replica.soltar.countDown()
            val resultado = enCurso.await()

            assertEquals(
                Actualizacion(
                    ResultadoMesas.Mesas(listOf(mesa1)),
                    ResultadoDeSolicitudes.Solicitudes(listOf(sol1))
                ),
                resultado
            )
            assertEquals(EstadoSalon.ConMesas(listOf(mesa1)), salon.estado.value)
        }

    @Test
    fun `R4 · control, si quien llama cancela, la cancelación sale y no es SinSesion`() =
        runBlocking {
            var devuelta: Actualizacion? = null
            var salida: Throwable? = null
            val trabajo = launch(Dispatchers.Default) {
                try {
                    devuelta = actualizacion.actualizar()
                } catch (e: CancellationException) {
                    salida = e
                    throw e
                }
            }
            esperarQueLleguenLasDos()

            trabajo.cancel()
            trabajo.join()

            assertTrue(trabajo.isCancelled)
            assertNull("actualizar() devolvió $devuelta en vez de cancelarse", devuelta)
            assertTrue(
                "Se esperaba la cancelación de quien llama y llegó: $salida",
                salida is CancellationException
            )
        }

    private companion object {
        /** Plazo de seguridad para las esperas entre hilos; ninguna prueba lo agota. */
        const val PLAZO_EN_SEGUNDOS = 5L
    }
}
