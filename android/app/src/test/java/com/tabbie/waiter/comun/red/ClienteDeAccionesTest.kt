// Change tk-07-cliente-de-acciones (TK-07) · La lógica y los bordes del cliente de las acciones
// (scenario WS-c11, "La lógica y los bordes se prueban en la suite"; design D2, D3, D4, D5, D6 y
// D7). Todo en el tiempo virtual de runTest: ClienteDeAcciones con contextoDelTope vacío, un
// Actualizador de prueba que anota cuándo lo llaman y devuelve una Actualizacion fija, y peticiones
// de prueba que esperan con delay. Cubre:
// - el tope de la petición: responde a los 9999 ms y es hecha; a los 10000 sigue sin responder y es
//   sin respuesta;
// - cada excepción y su resultado, con su línea del registro (DP-151);
// - la actualización después del envío y antes de volver, con cada uno de los cuatro resultados, y
//   lo que anota de cada valor de mesas y solicitudes;
// - alActualizar, una vez, con lo que devolvió el bloque y antes de actualizar;
// - el bloque que lanza (actualiza y vuelve a lanzar) y la cancelación desde afuera (no actualiza);
// - varias peticiones en serie, que siguen aunque una falle, con una sola actualización (DP-32);
// - el registro sin el mensaje de la excepción, la URL ni emails (PA-6).
// Con la actualización real (ActualizacionDeSalonYCobros sobre el Salón y Cobros, con ApiTabbie de
// MockK y el tope de cada consulta también en tiempo virtual): el borde de la actualización (T05 y
// T06 a la vez, 3999 y 4000 ms, no 8000), el origen accion de las consultas, el total de 14 s
// (13999 y 14000 ms) y el Monitor de conexión, que no oye a la acción y sí a la T05 de la
// actualización (DP-116). Las listas de T05 se leen con el cliente real antes de runTest, como
// TopeDeConsultaTest.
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
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.Pedido
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.salon.ResultadoMesas
import com.tabbie.waiter.salon.Umbrales
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import java.io.IOException
import java.io.InterruptedIOException
import java.math.BigDecimal
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.UnknownServiceException
import java.time.Instant
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ClienteDeAccionesTest {
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA

    private val actualizacionFija = Actualizacion(
        ResultadoMesas.Mesas(listOf(MesaActiva(1, 11))),
        ResultadoDeSolicitudes.Solicitudes(emptyList())
    )

    /**
     * Un Actualizador de prueba: anota el instante virtual de cada llamada, corre [alLlamar], tarda
     * [demora] ms y devuelve [respuesta].
     */
    private class ActualizadorDePrueba(
        private val ahora: () -> Long,
        private val respuesta: Actualizacion,
        private val demora: Long,
        private val alLlamar: () -> Unit
    ) : Actualizador {
        val llamadas = mutableListOf<Long>()

        override suspend fun actualizar(): Actualizacion {
            llamadas += ahora()
            alLlamar()
            delay(demora)
            return respuesta
        }
    }

    private fun TestScope.actualizador(
        respuesta: Actualizacion = actualizacionFija,
        demora: Long = 0,
        alLlamar: () -> Unit = {}
    ) = ActualizadorDePrueba({ testScheduler.currentTime }, respuesta, demora, alLlamar)

    // Sin el contexto de IO del valor por defecto: el tope corre en el tiempo virtual de runTest.
    private fun cliente(actualizador: Actualizador) =
        ClienteDeAcciones(actualizador, registro.registro, contextoDelTope = EmptyCoroutineContext)

    private fun enviada(accion: String = "T11") =
        "$hora accion enviada origen=accion accion=$accion"

    private fun resultado(datos: String, accion: String = "T11") =
        "$hora resultado de la accion origen=accion accion=$accion resultado=$datos"

    private fun actualizada(
        mesas: String = "ok",
        solicitudes: String = "ok",
        accion: String = "T11"
    ) = "$hora actualizacion antes de terminar origen=accion accion=$accion mesas=$mesas " +
        "solicitudes=$solicitudes"

    private fun terminada(accion: String = "T11") =
        "$hora accion terminada origen=accion accion=$accion"

    private fun errorHttp(codigo: Int, cuerpo: String = "{}"): HttpException =
        HttpException(Response.error<Any>(codigo, cuerpo.toResponseBody()))

    // ---------- El tope de la petición (DP-26, DP-152) ----------

    @Test
    fun `Tope de la acción · la petición responde a los 9999 ms y es hecha`() = runTest {
        val actualizador = actualizador()
        var veces = 0
        var alTerminarElEnvio: Long? = null

        val accion = cliente(actualizador).ejecutar("T11") {
            val envio = enviar {
                veces++
                delay(9_999)
                "cobro registrado"
            }
            alTerminarElEnvio = currentTime
            envio
        }

        assertEquals(ResultadoDeAccion.Hecha("cobro registrado"), accion.envio)
        assertEquals(9_999L, alTerminarElEnvio)
        assertEquals(1, veces)
        assertEquals(listOf(9_999L), actualizador.llamadas)
        assertEquals(actualizacionFija, accion.actualizacion)
        assertEquals(
            listOf(enviada(), resultado("hecha"), actualizada(), terminada()),
            registro.lineas
        )
    }

    @Test
    fun `Tope de la acción · a los 10000 ms sin respuesta es sin respuesta`() = runTest {
        val actualizador = actualizador()
        var veces = 0
        var alTerminarElEnvio: Long? = null

        val accion = cliente(actualizador).ejecutar("T11") {
            val envio = enviar<String> {
                veces++
                awaitCancellation()
            }
            alTerminarElEnvio = currentTime
            envio
        }

        assertEquals(ResultadoDeAccion.SinRespuesta, accion.envio)
        assertEquals(10_000L, alTerminarElEnvio)
        assertEquals(1, veces)
        assertEquals(listOf(10_000L), actualizador.llamadas)
        assertEquals(
            listOf(enviada(), resultado("sin-respuesta"), actualizada(), terminada()),
            registro.lineas
        )
    }

    // ---------- Cada excepción y su resultado (DP-151) ----------

    /** La petición tarda 300 ms y lanza [excepcion]: una sola vez, con [esperado] y su línea. */
    private fun comprobarExcepcion(
        excepcion: Exception,
        esperado: ResultadoDeAccion<String>,
        datosDelResultado: String
    ) = runTest {
        val actualizador = actualizador()
        var veces = 0

        val accion = cliente(actualizador).ejecutar("T11") {
            enviar<String> {
                veces++
                delay(300)
                throw excepcion
            }
        }

        assertEquals(esperado, accion.envio)
        assertEquals(1, veces)
        assertEquals(listOf(300L), actualizador.llamadas)
        assertEquals(
            listOf(enviada(), resultado(datosDelResultado), actualizada(), terminada()),
            registro.lineas
        )
    }

    @Test
    fun `Resultado · un 409 es rechazada con su código`() = comprobarExcepcion(
        errorHttp(409),
        ResultadoDeAccion.Rechazada(409),
        "rechazada codigo=409"
    )

    @Test
    fun `Resultado · un 401 es rechazada con su código`() = comprobarExcepcion(
        errorHttp(401),
        ResultadoDeAccion.Rechazada(401),
        "rechazada codigo=401"
    )

    @Test
    fun `Resultado · un segundo envío bloqueado es rechazada con el código de la primera`() =
        comprobarExcepcion(
            SegundoEnvioBloqueado(307),
            ResultadoDeAccion.Rechazada(307),
            "rechazada codigo=307 motivo=segundo-envio-bloqueado"
        )

    @Test
    fun `Resultado · una InterruptedIOException es sin respuesta`() = comprobarExcepcion(
        InterruptedIOException("timeout"),
        ResultadoDeAccion.SinRespuesta,
        "sin-respuesta"
    )

    @Test
    fun `Resultado · una SocketTimeoutException es sin respuesta`() = comprobarExcepcion(
        SocketTimeoutException("timeout"),
        ResultadoDeAccion.SinRespuesta,
        "sin-respuesta"
    )

    @Test
    fun `Resultado · una ConnectException es fallida sin conexión`() = comprobarExcepcion(
        ConnectException("Connection refused"),
        ResultadoDeAccion.Fallida("sin-conexion"),
        "fallida motivo=sin-conexion"
    )

    @Test
    fun `Resultado · una UnknownHostException es fallida sin conexión`() = comprobarExcepcion(
        UnknownHostException("replica.invalid"),
        ResultadoDeAccion.Fallida("sin-conexion"),
        "fallida motivo=sin-conexion"
    )

    @Test
    fun `Resultado · una UnknownServiceException es fallida por HTTP sin cifrar`() =
        comprobarExcepcion(
            UnknownServiceException("CLEARTEXT communication not permitted"),
            ResultadoDeAccion.Fallida("http-sin-cifrar-bloqueado"),
            "fallida motivo=http-sin-cifrar-bloqueado"
        )

    @Test
    fun `Resultado · cualquier otra IOException es fallida por conexión cortada`() =
        comprobarExcepcion(
            IOException("unexpected end of stream"),
            ResultadoDeAccion.Fallida("conexion-cortada"),
            "fallida motivo=conexion-cortada"
        )

    @Test
    fun `Resultado · una SerializationException es fallida por respuesta inválida`() =
        comprobarExcepcion(
            SerializationException("respuesta sin forma"),
            ResultadoDeAccion.Fallida("respuesta-invalida"),
            "fallida motivo=respuesta-invalida"
        )

    @Test
    fun `Resultado · cualquier otra excepción es fallida por error inesperado`() =
        comprobarExcepcion(
            IllegalStateException("inesperado"),
            ResultadoDeAccion.Fallida("error-inesperado"),
            "fallida motivo=error-inesperado"
        )

    // ---------- La actualización, después del envío y antes de volver (DP-153) ----------

    /**
     * La petición corre [peticion], que termina a los [finDelEnvio] ms; la actualización tarda 2000
     * ms. Actualiza una vez, cuando terminó la petición, y la acción vuelve después de actualizar.
     */
    private fun comprobarActualizacion(
        peticion: suspend () -> String,
        finDelEnvio: Long,
        esperado: ResultadoDeAccion<String>
    ) = runTest {
        var peticionTerminada = false
        var terminadaAlActualizar: Boolean? = null
        val actualizador = actualizador(demora = 2_000) {
            terminadaAlActualizar = peticionTerminada
        }

        val accion = cliente(actualizador).ejecutar("T11") {
            enviar {
                try {
                    peticion()
                } finally {
                    peticionTerminada = true
                }
            }
        }

        assertEquals(esperado, accion.envio)
        assertEquals(listOf(finDelEnvio), actualizador.llamadas)
        assertEquals(true, terminadaAlActualizar)
        assertEquals(finDelEnvio + 2_000, currentTime)
        assertEquals(actualizacionFija, accion.actualizacion)
        assertEquals(listOf(actualizada(), terminada()), registro.lineas.takeLast(2))
    }

    @Test
    fun `Actualización · sale después del envío y antes de volver, con la acción hecha`() =
        comprobarActualizacion(
            peticion = {
                delay(1_000)
                "hecha"
            },
            finDelEnvio = 1_000,
            esperado = ResultadoDeAccion.Hecha("hecha")
        )

    @Test
    fun `Actualización · sale después del envío y antes de volver, con la acción rechazada`() =
        comprobarActualizacion(
            peticion = {
                delay(1_000)
                throw errorHttp(409)
            },
            finDelEnvio = 1_000,
            esperado = ResultadoDeAccion.Rechazada(409)
        )

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Actualización · sale después del envío y antes de volver, con la acción sin respuesta`() =
        comprobarActualizacion(
            peticion = { awaitCancellation() },
            finDelEnvio = 10_000,
            esperado = ResultadoDeAccion.SinRespuesta
        )

    @Test
    fun `Actualización · sale después del envío y antes de volver, con la acción fallida`() =
        comprobarActualizacion(
            peticion = {
                delay(1_000)
                throw IOException("corte")
            },
            finDelEnvio = 1_000,
            esperado = ResultadoDeAccion.Fallida("conexion-cortada")
        )

    @Test
    fun `Registro · la actualización anota lo que encontró en mesas y en solicitudes`() = runTest {
        val casos = listOf(
            Actualizacion(ResultadoMesas.SinConexion, ResultadoDeSolicitudes.Fallida) to
                actualizada("sin-conexion", "fallida", accion = "A1"),
            Actualizacion(ResultadoMesas.Fallida, ResultadoDeSolicitudes.SinSesion) to
                actualizada("fallida", "sin-sesion", accion = "A2"),
            Actualizacion(ResultadoMesas.SinSesion, ResultadoDeSolicitudes.SinConexion) to
                actualizada("sin-sesion", "sin-conexion", accion = "A3"),
            actualizacionFija to actualizada("ok", "ok", accion = "A4")
        )

        casos.forEachIndexed { indice, (encontrada, linea) ->
            val accion = cliente(actualizador(respuesta = encontrada))
                .ejecutar("A${indice + 1}") { enviar { "hecha" } }

            assertEquals(encontrada, accion.actualizacion)
            assertTrue(
                "Falta «$linea» en ${registro.lineas}",
                registro.lineas.contains(linea)
            )
        }
        assertEquals(4, registro.lineas.count { it.contains(" actualizacion antes de terminar ") })
    }

    // ---------- alActualizar, el bloque que lanza y la cancelación (D3) ----------

    @Test
    fun `alActualizar · se llama una vez, con lo que devolvió el bloque, antes de actualizar`() =
        runTest {
            val orden = mutableListOf<String>()
            val recibidos = mutableListOf<List<ResultadoDeAccion<String>>>()
            val actualizador = actualizador { orden += "actualizar" }

            val accion = cliente(actualizador).ejecutar<List<ResultadoDeAccion<String>>>(
                "T08",
                alActualizar = { envio ->
                    orden += "alActualizar"
                    recibidos += envio
                }
            ) {
                listOf(
                    enviar { "primera" },
                    enviar<String> { throw IOException("corte") }
                )
            }

            val esperado = listOf(
                ResultadoDeAccion.Hecha("primera"),
                ResultadoDeAccion.Fallida("conexion-cortada")
            )
            assertEquals(esperado, accion.envio)
            assertEquals(listOf(esperado), recibidos)
            assertEquals(listOf("alActualizar", "actualizar"), orden)
        }

    @Test
    fun `Bloque que lanza · actualiza una vez, no llama alActualizar y vuelve a lanzar`() =
        runTest {
            val actualizador = actualizador()
            var llamadasAlActualizar = 0

            val lanzada = runCatching {
                cliente(actualizador).ejecutar<String>(
                    "T11",
                    alActualizar = { llamadasAlActualizar++ }
                ) {
                    enviar { "hecha" }
                    throw IllegalStateException("falla del bloque")
                }
            }.exceptionOrNull()

            assertTrue(
                "Se esperaba la del bloque y llegó: $lanzada",
                lanzada is IllegalStateException
            )
            assertEquals("falla del bloque", lanzada?.message)
            assertEquals(1, actualizador.llamadas.size)
            assertEquals(0, llamadasAlActualizar)
        }

    @Test
    fun `Cancelación · cancelada desde afuera durante el envío no actualiza`() = runTest {
        val actualizador = actualizador()
        var llamadasAlActualizar = 0
        var empezadas = 0

        val trabajo = launch {
            cliente(actualizador).ejecutar<ResultadoDeAccion<String>>(
                "T11",
                alActualizar = { llamadasAlActualizar++ }
            ) {
                enviar {
                    empezadas++
                    awaitCancellation()
                }
            }
        }
        advanceTimeBy(1_000)
        runCurrent()
        // Control positivo: la petición salió y está en curso.
        assertEquals(1, empezadas)
        assertEquals(listOf(enviada()), registro.lineas)

        trabajo.cancel()
        advanceUntilIdle()

        assertTrue(trabajo.isCancelled)
        assertEquals(emptyList<Long>(), actualizador.llamadas)
        assertEquals(0, llamadasAlActualizar)
        assertEquals(1, empezadas)
    }

    // ---------- Varias peticiones (DP-32) ----------

    @Test
    fun `Varias peticiones · van en serie, siguen aunque una falle y actualizan una vez`() =
        runTest {
            val actualizador = actualizador()
            val inicios = mutableListOf<Long>()

            val accion = cliente(actualizador).ejecutar("T08") {
                listOf(
                    enviar {
                        inicios += currentTime
                        delay(1_000)
                        "primera"
                    },
                    enviar<String> {
                        inicios += currentTime
                        delay(500)
                        throw IOException("corte")
                    },
                    enviar {
                        inicios += currentTime
                        delay(200)
                        "tercera"
                    }
                )
            }

            assertEquals(
                listOf(
                    ResultadoDeAccion.Hecha("primera"),
                    ResultadoDeAccion.Fallida("conexion-cortada"),
                    ResultadoDeAccion.Hecha("tercera")
                ),
                accion.envio
            )
            assertEquals(listOf(0L, 1_000L, 1_500L), inicios)
            assertEquals(listOf(1_700L), actualizador.llamadas)
            assertEquals(
                listOf(
                    enviada("T08"),
                    resultado("hecha", "T08"),
                    enviada("T08"),
                    resultado("fallida motivo=conexion-cortada", "T08"),
                    enviada("T08"),
                    resultado("hecha", "T08"),
                    actualizada(accion = "T08"),
                    terminada("T08")
                ),
                registro.lineas
            )
        }

    // ---------- El registro sin PA-6 (D7) ----------

    @Test
    fun `Registro · no anota el mensaje de la excepción, la URL ni emails`() = runTest {
        val email = DatosDePrueba.emailDeComensal(1)
        val url = "https://replica.example.com/table-sessions/11/add-payment"

        cliente(actualizador()).ejecutar("T11") {
            listOf(
                enviar<String> { throw IOException("se cortó $url con $email") },
                enviar<String> { throw errorHttp(409, """{"message":"ya pagó $email"}""") },
                enviar<String> { throw IllegalStateException("inesperado en $url de $email") }
            )
        }

        // Control positivo: se anotaron las tres peticiones, sus resultados y el final.
        assertEquals(8, registro.lineas.size)
        assertTrue(registro.lineas.contains(resultado("rechazada codigo=409")))
        listOf(
            email,
            "@",
            "example.com",
            "https",
            "table-sessions",
            "add-payment",
            "se cortó",
            "ya pagó",
            "inesperado en",
            "IOException",
            "IllegalStateException",
            "HttpException"
        ).forEach { prohibido ->
            assertFalse(
                "El registro contiene «$prohibido»: ${registro.lineas}",
                registro.lineas.any { it.contains(prohibido) }
            )
        }
    }

    // ---------- Con la actualización real: Salón y Cobros (D4, D5, D6) ----------

    private val api = mockk<ApiTabbie>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val monitor = spyk(MonitorDeConexion(registro.registro))

    /** El instante virtual, en ms, en que salió cada T05 y cada T06. */
    private val consultasT05 = mutableListOf<Long>()
    private val consultasT06 = mutableListOf<Long>()

    private val jsonA = DatosDePrueba.solicitud("sol-a", numeroDeMesa = 1, sesionId = 11)
    private val solA = SolicitudDeCobro(
        id = "sol-a",
        mesa = 1,
        sesionDeMesaId = 11,
        userId = "101",
        monto = BigDecimal("1500"),
        montoSinPropina = BigDecimal("1400"),
        metodo = "Cash",
        nombre = DatosDePrueba.nombreDeComensal(1)
    )
    private val mesa1 = ResultadoMesas.Mesas(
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

    @Before
    fun iniciarSesion() {
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    /**
     * La lista de T05 con la mesa 1 (sesión 11), leída con el cliente real. Así el test no arma a
     * mano los campos del modelo de red de T05. Se lee antes de runTest, para que no cuente en el
     * tiempo virtual.
     */
    private fun mesasDeT05() = MockWebServer().use { servidor ->
        servidor.start()
        servidor.enqueue(
            MockResponse.Builder()
                .code(200)
                .addHeader("Content-Type", "application/json")
                .body(
                    DatosDePrueba.respuestaDeT05(
                        DatosDePrueba.mesaDeT05(id = 21, numero = 1, sesionId = 11)
                    )
                )
                .build()
        )
        runBlocking {
            ClienteHttp
                .crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
                .create(ApiTabbie::class.java)
                .mesasActivas(DatosDePrueba.RESTAURANTE_1)
        }
    }

    /** T05 y T06 responden a los [milisegundos] de salir, cada vez. */
    private fun TestScope.t05yT06RespondenA(milisegundos: Long, mesas: List<MesaDeRed>) {
        coEvery { api.mesasActivas(DatosDePrueba.RESTAURANTE_1) } coAnswers {
            consultasT05 += currentTime
            delay(milisegundos)
            mesas
        }
        coEvery { api.solicitudes() } coAnswers {
            consultasT06 += currentTime
            delay(milisegundos)
            Json.parseToJsonElement("[$jsonA]").jsonArray
        }
    }

    // Sin el contexto de IO del valor por defecto: los tres topes corren en el tiempo virtual.
    private fun clienteConLaActualizacionReal(): ClienteDeAcciones {
        val salon = RepositorioDeSalon(
            api,
            sesionEnMemoria,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext,
            monitor = monitor
        )
        val cobros = RepositorioDeCobros(
            api,
            sesionEnMemoria,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
        return ClienteDeAcciones(
            ActualizacionDeSalonYCobros(salon, cobros),
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Actualización · T05 y T06 a la vez responden a los 3999 ms y traen mesas y solicitudes`() {
        val mesas = mesasDeT05()

        runTest {
            t05yT06RespondenA(3_999, mesas)

            val accion = clienteConLaActualizacionReal().ejecutar("T11") { enviar { "hecha" } }

            assertEquals(ResultadoDeAccion.Hecha("hecha"), accion.envio)
            assertEquals(
                Actualizacion(mesa1, ResultadoDeSolicitudes.Solicitudes(listOf(solA))),
                accion.actualizacion
            )
            assertEquals(3_999L, currentTime)
            assertEquals(listOf(0L), consultasT05)
            assertEquals(listOf(0L), consultasT06)
            // El Salón y Cobros anotan con el origen accion.
            assertTrue(
                registro.lineas.contains(
                    "$hora mesas actualizadas origen=accion cantidad=1 sesiones=[11]"
                )
            )
            assertTrue(
                registro.lineas.contains("$hora solicitudes actualizadas origen=accion cantidad=1")
            )
            assertEquals(listOf(actualizada("ok", "ok"), terminada()), registro.lineas.takeLast(2))
            coVerify(exactly = 0) { api.cobros(any()) }
        }
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Actualización · sin respuesta de T05 ni de T06 termina a los 4000 ms, no a los 8000`() {
        val mesas = mesasDeT05()

        runTest {
            t05yT06RespondenA(4_000, mesas)

            val accion = clienteConLaActualizacionReal().ejecutar("T11") { enviar { "hecha" } }

            assertEquals(
                Actualizacion(ResultadoMesas.SinConexion, ResultadoDeSolicitudes.SinConexion),
                accion.actualizacion
            )
            assertEquals(4_000L, currentTime)
            assertEquals(listOf(0L), consultasT05)
            assertEquals(listOf(0L), consultasT06)
            assertTrue(
                registro.lineas.contains(
                    "$hora consulta de mesas fallida origen=accion motivo=sin-respuesta"
                )
            )
            assertTrue(
                registro.lineas.contains(
                    "$hora consulta de solicitudes fallida origen=accion motivo=sin-respuesta"
                )
            )
            assertEquals(
                listOf(actualizada("sin-conexion", "sin-conexion"), terminada()),
                registro.lineas.takeLast(2)
            )
            coVerify(exactly = 1) { api.mesasActivas(DatosDePrueba.RESTAURANTE_1) }
            coVerify(exactly = 1) { api.solicitudes() }
        }
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Total · sin respuesta de la petición ni de la actualización, a los 13999 ms no terminó y a los 14000 sí`() {
        val mesas = mesasDeT05()

        runTest {
            t05yT06RespondenA(60_000, mesas)
            var accion: AccionTerminada<ResultadoDeAccion<String>>? = null

            val trabajo = launch {
                accion = clienteConLaActualizacionReal().ejecutar("T11") {
                    enviar<String> { awaitCancellation() }
                }
            }
            advanceTimeBy(13_999)
            runCurrent()
            assertFalse(trabajo.isCompleted)
            assertNull(accion)

            advanceTimeBy(1)
            runCurrent()
            assertTrue(trabajo.isCompleted)
            val terminadaALos14 = checkNotNull(accion) { "La acción no devolvió nada" }
            assertEquals(ResultadoDeAccion.SinRespuesta, terminadaALos14.envio)
            assertEquals(
                Actualizacion(ResultadoMesas.SinConexion, ResultadoDeSolicitudes.SinConexion),
                terminadaALos14.actualizacion
            )
            assertEquals(listOf(10_000L), consultasT05)
            assertEquals(listOf(10_000L), consultasT06)
        }
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Monitor · una acción sin respuesta o fallida no le avisa, y la T05 de la actualización sí`() {
        val mesas = mesasDeT05()

        runTest {
            t05yT06RespondenA(0, mesas)
            val cliente = clienteConLaActualizacionReal()

            val sinRespuesta = cliente.ejecutar("T11") { enviar<String> { awaitCancellation() } }
            val fallida = cliente.ejecutar("T11") {
                enviar<String> { throw ConnectException("Connection refused") }
            }

            assertEquals(ResultadoDeAccion.SinRespuesta, sinRespuesta.envio)
            assertEquals(ResultadoDeAccion.Fallida("sin-conexion"), fallida.envio)
            assertEquals(listOf(10_000L, 10_000L), consultasT05)
            verify(exactly = 0) { monitor.sinRespuesta() }
            // Control positivo: las dos T05 de la actualización respondieron, y eso sí le llega.
            verify(exactly = 2) { monitor.huboRespuesta() }
        }
    }
}
