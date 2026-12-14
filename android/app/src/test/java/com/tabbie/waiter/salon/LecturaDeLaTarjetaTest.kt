// Change tk-10-tarjeta-y-cronometro (TK-10) · Salón lee de T05 lo que necesita la tarjeta (design
// D1 y D2, DP-195 y DP-196), con la API real de ClienteHttp contra MockWebServer, uno por test, y
// un registro real con Clock fijo. Las respuestas de T05 se escriben acá, con la forma de la suite
// de contrato (fechas en UTC con milisegundos) y lo que trae la réplica por O4.
// Cubre: HU-02.c4 (de la mesa, los tres umbrales de restaurant; de la sesión, amountPaid,
// createdAt, requestingHelp y el name de cada usuario; de cada pedido, confirmedAt), los comensales (todos
// cuentan, y solo se guardan los nombres que se pueden mostrar, en el orden de T05) y los bordes:
// cada campo ausente, nulo o con una fecha ilegible no tira la consulta; restaurant nulo, sin
// umbrales o con un solo umbral da los valores por defecto (300, 420 y 600 s) en lo que falta; las
// fechas sin milisegundos o con +00:00; y amountPaid ilegible deja la consulta como fallida.
package com.tabbie.waiter.salon

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.math.BigDecimal
import java.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LecturaDeLaTarjetaTest {
    private val servidor = MockWebServer()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()

    @Before
    fun arrancar() {
        servidor.start()
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    @After
    fun detener() {
        servidor.close()
    }

    private fun respuesta(cuerpo: String): MockResponse = MockResponse.Builder()
        .code(200)
        .addHeader("Content-Type", "application/json")
        .body(cuerpo)
        .build()

    private fun repositorio(): RepositorioDeSalon {
        val api = ClienteHttp
            .crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
            .create(ApiTabbie::class.java)
        return RepositorioDeSalon(api, sesionEnMemoria, registro.registro)
    }

    // ---------- Las respuestas de T05 ----------

    /**
     * El restaurante de la mesa, con lo que trae la réplica por O4 y los umbrales [umbrales] ya en
     * JSON (por ejemplo, `"yellowTicketSeconds":60`), o sin ningún umbral.
     */
    private fun restaurante(umbrales: String = UMBRALES_60_120_180): String = listOf(
        "\"id\":\"${DatosDePrueba.RESTAURANTE_1}\"",
        "\"name\":\"Restaurante Inventado Uno\"",
        "\"mercadoPagoToken\":\"${DatosDePrueba.MP_TOKEN_FALSO}\"",
        "\"mercadoPagoRefreshToken\":\"${DatosDePrueba.MP_REFRESH_FALSO}\"",
        "\"mercadoPagoUserId\":\"1000000001\"",
        "\"isActive\":true",
        "\"paymentStyle\":\"after-order\""
    ).plus(listOfNotNull(umbrales.takeIf { it.isNotEmpty() }))
        .joinToString(separator = ",", prefix = "{", postfix = "}")

    /** Un comensal de T05 (esquema User) con [nombre] ya en JSON (`"\"Ana\""`, `null`). */
    private fun comensal(id: Int, nombre: String, email: String) =
        "{\"id\":$id,\"email\":\"$email\",\"role\":\"user\",\"isGuest\":false," +
            "\"name\":$nombre,\"restaurant\":null}"

    /** Un pedido de T05 sin ítems, con [confirmado] ya en JSON (`"\"2026-…Z\""`, `null`). */
    private fun pedido(id: Int, estado: String, confirmado: String) =
        "{\"id\":$id,\"items\":[],\"type\":\"main_course\",\"status\":\"$estado\"," +
            "\"createdAt\":\"2026-11-19T21:35:00.000Z\",\"confirmedAt\":$confirmado," +
            "\"sentToKitchenAt\":null,\"canceledAt\":null,\"isPaid\":false}"

    /**
     * Una mesa ocupada de T05 (esquema Table): [restaurante] es el campo entero ya en JSON
     * (`"\"restaurant\":{…},"`, `"\"restaurant\":null,"` o vacío para que no venga), y [sesion], los
     * campos de la sesión además de id y tableId.
     */
    private fun mesa(numero: Int, restaurante: String, sesion: String) =
        "{\"id\":${20 + numero},\"number\":$numero,\"seats\":4,$restaurante" +
            "\"activeSessionId\":${10 + numero}," +
            "\"activeSession\":{\"id\":${10 + numero},\"tableId\":${20 + numero},$sesion}," +
            "\"isBusy\":true}"

    /** La mesa 4 de HU-02.c4, con todos los campos que lee la tarjeta. */
    private fun mesa4Completa() = mesa(
        4,
        "\"restaurant\":${restaurante()},",
        listOf(
            "\"total\":\"5000.00\"",
            "\"amountPaid\":\"2000.00\"",
            "\"tips\":\"0.00\"",
            "\"requestingHelp\":true",
            "\"createdAt\":\"2026-11-19T21:35:00.000Z\"",
            "\"closedAt\":null",
            "\"users\":[" +
                comensal(201, "\"Ana\"", "ana.inventada@example.com") + "," +
                comensal(202, "\"Beto\"", "beto.inventado@example.com") + "]",
            "\"orders\":[" +
                pedido(641, "confirmed", "\"2026-11-19T21:48:00.000Z\"") + "," +
                pedido(642, "in_kitchen", "\"2026-11-19T21:47:55.000Z\"") + "]"
        ).joinToString(",")
    )

    /** La mesa 4 de HU-02.c4 como la tiene que armar Salón. */
    private val mesa4Leida = MesaActiva(
        numero = 4,
        sesionDeMesaId = 14,
        pedidos = listOf(
            Pedido(
                641,
                EstadoDePedido.CONFIRMADO,
                confirmadoEn = Instant.parse("2026-11-19T21:48:00Z")
            ),
            Pedido(
                642,
                EstadoDePedido.EN_COCINA,
                confirmadoEn = Instant.parse("2026-11-19T21:47:55Z")
            )
        ),
        total = BigDecimal("5000.00"),
        comensales = Comensales(cantidad = 2, nombres = listOf("Ana", "Beto")),
        pagado = BigDecimal("2000.00"),
        ocupadaDesde = Instant.parse("2026-11-19T21:35:00Z"),
        pideAyuda = true,
        umbrales = Umbrales(amarillo = 60, rojo = 120, rojoParpadeante = 180)
    )

    private fun mesasDe(resultado: ResultadoMesas): List<MesaActiva> =
        (resultado as? ResultadoMesas.Mesas)?.mesas.orEmpty()

    // ---------- HU-02.c4 ----------

    @Test
    fun `HU-02_c4 · Salón lee comensales, pagado, ocupación, ayuda, umbrales y confirmedAt`() =
        runTest {
            servidor.enqueue(respuesta("[${mesa4Completa()}]"))

            val resultado = repositorio().consultarMesas()

            assertEquals(ResultadoMesas.Mesas(listOf(mesa4Leida)), resultado)
            assertEquals(1, servidor.requestCount)
        }

    @Test
    fun `HU-02_c4 · todos los comensales cuentan, y los nombres van en el orden de T05`() =
        runTest {
            val usuarios = listOf(
                comensal(301, "\"Beto\"", "beto.inventado@example.com"),
                comensal(302, "\"  \"", "blanco.inventado@example.com"),
                comensal(303, "\"Ana\"", "ana.inventada@example.com"),
                comensal(304, "\"beto@example.com\"", "beto.otro@example.com"),
                comensal(305, "null", "invitado.g-1@example.com"),
                "{\"id\":306,\"email\":\"sin.nombre@example.com\"}",
                comensal(307, "\"Beto\"", "beto.segundo@example.com")
            )
            val cuerpo = mesa(
                1,
                "\"restaurant\":${restaurante()},",
                "\"total\":\"3000.00\",\"users\":[${usuarios.joinToString(",")}],\"orders\":[]"
            )
            servidor.enqueue(respuesta("[$cuerpo]"))

            val mesas = mesasDe(repositorio().consultarMesas())

            assertEquals(1, mesas.size)
            // Siete usuarios; se muestran los dos Beto y Ana, en el orden de T05.
            assertEquals(
                Comensales(cantidad = 7, nombres = listOf("Beto", "Ana", "Beto")),
                mesas[0].comensales
            )
        }

    // ---------- Bordes: lo que falta no tira la consulta ----------

    @Test
    fun `Borde de campos · sin restaurant ni los campos nuevos, la mesa llega con sus defectos`() =
        runTest {
            val sinNada = mesa(
                1,
                "",
                "\"total\":\"5000.00\",\"orders\":[{\"id\":611,\"status\":\"confirmed\"}]"
            )
            // Control positivo: en la misma respuesta, la mesa 4 trae todo, y se lee.
            servidor.enqueue(respuesta("[$sinNada,${mesa4Completa()}]"))

            val resultado = repositorio().consultarMesas()

            val porDefecto = MesaActiva(
                numero = 1,
                sesionDeMesaId = 11,
                pedidos = listOf(Pedido(611, EstadoDePedido.CONFIRMADO)),
                total = BigDecimal("5000.00"),
                comensales = Comensales(cantidad = 0, nombres = emptyList()),
                pagado = null,
                ocupadaDesde = null,
                pideAyuda = false,
                umbrales = Umbrales(amarillo = 300, rojo = 420, rojoParpadeante = 600)
            )
            assertEquals(ResultadoMesas.Mesas(listOf(porDefecto, mesa4Leida)), resultado)
        }

    @Test
    fun `Borde de campos · con los campos nuevos en null, la mesa llega con sus defectos`() =
        runTest {
            val enNull = mesa(
                1,
                "\"restaurant\":null,",
                listOf(
                    "\"total\":\"5000.00\"",
                    "\"amountPaid\":null",
                    "\"requestingHelp\":null",
                    "\"createdAt\":null",
                    "\"users\":[${comensal(201, "null", "invitado.g-1@example.com")}]",
                    "\"orders\":[${pedido(611, "confirmed", "null")}]"
                ).joinToString(",")
            )
            servidor.enqueue(respuesta("[$enNull]"))

            val resultado = repositorio().consultarMesas()

            assertEquals(
                ResultadoMesas.Mesas(
                    listOf(
                        MesaActiva(
                            numero = 1,
                            sesionDeMesaId = 11,
                            pedidos = listOf(Pedido(611, EstadoDePedido.CONFIRMADO)),
                            total = BigDecimal("5000.00"),
                            comensales = Comensales(cantidad = 1, nombres = emptyList()),
                            pagado = null,
                            ocupadaDesde = null,
                            pideAyuda = false,
                            umbrales = Umbrales()
                        )
                    )
                ),
                resultado
            )
        }

    @Test
    fun `Borde de ayuda · requestingHelp en false es false, y en true es true`() = runTest {
        val sinAyuda = mesa(1, "", "\"requestingHelp\":false,\"orders\":[]")
        val conAyuda = mesa(2, "", "\"requestingHelp\":true,\"orders\":[]")
        servidor.enqueue(respuesta("[$sinAyuda,$conAyuda]"))

        val mesas = mesasDe(repositorio().consultarMesas())

        assertEquals(listOf(1 to false, 2 to true), mesas.map { it.numero to it.pideAyuda })
    }

    @Test
    fun `Borde de fechas · createdAt y confirmedAt ilegibles quedan nulos sin tirar la consulta`() =
        runTest {
            val ilegibles = mesa(
                1,
                "",
                listOf(
                    "\"total\":\"5000.00\"",
                    "\"createdAt\":\"ayer a la noche\"",
                    "\"orders\":[" +
                        pedido(611, "confirmed", "\"2026-13-45T99:00:00.000Z\"") + "," +
                        pedido(612, "in_kitchen", "\"2026-11-19T21:47:55.000Z\"") + "]"
                ).joinToString(",")
            )
            servidor.enqueue(respuesta("[$ilegibles]"))

            val resultado = repositorio().consultarMesas()

            assertEquals(
                ResultadoMesas.Mesas(
                    listOf(
                        MesaActiva(
                            numero = 1,
                            sesionDeMesaId = 11,
                            pedidos = listOf(
                                Pedido(611, EstadoDePedido.CONFIRMADO, confirmadoEn = null),
                                // Control positivo: la fecha legible del mismo cuerpo se lee.
                                Pedido(
                                    612,
                                    EstadoDePedido.EN_COCINA,
                                    confirmadoEn = Instant.parse("2026-11-19T21:47:55Z")
                                )
                            ),
                            total = BigDecimal("5000.00"),
                            ocupadaDesde = null
                        )
                    )
                ),
                resultado
            )
        }

    @Test
    fun `Borde de fechas · con milisegundos, sin ellos y con +00_00 es el mismo instante`() =
        runTest {
            val pedidos = listOf(
                pedido(611, "confirmed", "\"2026-11-19T21:48:00.000Z\""),
                pedido(612, "confirmed", "\"2026-11-19T21:48:00Z\""),
                pedido(613, "confirmed", "\"2026-11-19T21:48:00+00:00\"")
            )
            val cuerpo = mesa(
                1,
                "",
                "\"createdAt\":\"2026-11-19T21:35:00+00:00\"," +
                    "\"orders\":[${pedidos.joinToString(",")}]"
            )
            servidor.enqueue(respuesta("[$cuerpo]"))

            val mesas = mesasDe(repositorio().consultarMesas())

            val esperado = Instant.parse("2026-11-19T21:48:00Z")
            assertEquals(1, mesas.size)
            assertEquals(
                listOf(611 to esperado, 612 to esperado, 613 to esperado),
                mesas[0].pedidos.map { it.id to it.confirmadoEn }
            )
            assertEquals(Instant.parse("2026-11-19T21:35:00Z"), mesas[0].ocupadaDesde)
        }

    // ---------- Bordes de los umbrales ----------

    @Test
    fun `Borde de umbrales · restaurant nulo da 300, 420 y 600 s`() = runTest {
        val sinRestaurante = mesa(1, "\"restaurant\":null,", "\"orders\":[]")
        // Control positivo: en la misma respuesta, la mesa 2 trae 60, 120 y 180, y se leen.
        val conUmbrales = mesa(2, "\"restaurant\":${restaurante()},", "\"orders\":[]")
        servidor.enqueue(respuesta("[$sinRestaurante,$conUmbrales]"))

        val mesas = mesasDe(repositorio().consultarMesas())

        assertEquals(
            listOf(1 to Umbrales(300, 420, 600), 2 to Umbrales(60, 120, 180)),
            mesas.map { it.numero to it.umbrales }
        )
    }

    @Test
    fun `Borde de umbrales · restaurant sin umbrales, o con ellos en null, da 300, 420 y 600 s`() =
        runTest {
            val sinUmbrales = mesa(1, "\"restaurant\":${restaurante("")},", "\"orders\":[]")
            val enNull = mesa(
                2,
                "\"restaurant\":${restaurante(
                    "\"yellowTicketSeconds\":null,\"redTicketSeconds\":null," +
                        "\"redPulseTicketSeconds\":null"
                )},",
                "\"orders\":[]"
            )
            // Control positivo: en la misma respuesta, la mesa 3 trae 60, 120 y 180, y se leen.
            val conUmbrales = mesa(3, "\"restaurant\":${restaurante()},", "\"orders\":[]")
            servidor.enqueue(respuesta("[$sinUmbrales,$enNull,$conUmbrales]"))

            val mesas = mesasDe(repositorio().consultarMesas())

            assertEquals(
                listOf(
                    1 to Umbrales(300, 420, 600),
                    2 to Umbrales(300, 420, 600),
                    3 to Umbrales(60, 120, 180)
                ),
                mesas.map { it.numero to it.umbrales }
            )
        }

    @Test
    fun `Borde de umbrales · con un solo umbral, los otros dos son los de por defecto`() = runTest {
        val soloElRojo = mesa(
            1,
            "\"restaurant\":${restaurante("\"redTicketSeconds\":90")},",
            "\"orders\":[]"
        )
        servidor.enqueue(respuesta("[$soloElRojo]"))

        val mesas = mesasDe(repositorio().consultarMesas())

        assertEquals(listOf(Umbrales(300, 90, 600)), mesas.map { it.umbrales })
    }

    // ---------- Borde de amountPaid ----------

    @Test
    fun `Borde de pagado · amountPaid ilegible deja la consulta como fallida`() = runTest {
        val ilegible = mesa(
            1,
            "",
            "\"total\":\"5000.00\",\"amountPaid\":\"dos mil\",\"orders\":[]"
        )
        servidor.enqueue(respuesta("[$ilegible]"))

        val resultado = repositorio().consultarMesas()

        assertEquals(ResultadoMesas.Fallida, resultado)
        assertTrue(
            "El registro no anota la consulta fallida: ${registro.lineas}",
            registro.lineas.any { it.contains(" consulta de mesas fallida origen=consulta ") }
        )
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `Borde de pagado · amountPaid legible se lee del texto, sin punto flotante`() = runTest {
        // "99999999.99" como Float da 1.0E8; como Double, otra escala.
        val legibles = listOf(
            mesa(1, "", "\"total\":\"5000.00\",\"amountPaid\":\"2000.00\",\"orders\":[]"),
            mesa(2, "", "\"total\":\"99999999.99\",\"amountPaid\":\"99999999.99\",\"orders\":[]")
        )
        servidor.enqueue(respuesta("[${legibles.joinToString(",")}]"))

        val mesas = mesasDe(repositorio().consultarMesas())

        assertEquals(
            listOf(1 to BigDecimal("2000.00"), 2 to BigDecimal("99999999.99")),
            mesas.map { it.numero to it.pagado }
        )
    }

    private companion object {
        const val UMBRALES_60_120_180 =
            "\"yellowTicketSeconds\":60,\"redTicketSeconds\":120,\"redPulseTicketSeconds\":180"
    }
}
