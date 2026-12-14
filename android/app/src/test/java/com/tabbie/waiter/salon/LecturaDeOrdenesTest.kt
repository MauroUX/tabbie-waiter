// Change tk-09-ordenes (TK-09) · Salón lee de T05 lo que necesita "Órdenes" (DP-140, DP-143), con la
// API real de ClienteHttp contra MockWebServer, uno por test, y un registro real con Clock fijo.
// Cubre: HU-02.c2 (cada ítem con su cantidad, su producto, su categoría y sus opciones en orden; las
// mesas libres no llegan; ni los emails, ni los nombres, ni los tokens de MercadoPago de T05 llegan
// al estado ni a la pantalla), HU-02.h8 (el pedido cancelado sale de las dos pestañas en la consulta
// siguiente y el total baja; el total se lee del texto del JSON, sin punto flotante) y los bordes:
// el total y los ítems ausentes o presentes, y un estado que la app no conoce (served) o confirmed.
// Las pruebas que miran el estado del repositorio lo mantienen al día con mantenerAlDia(), en tiempo
// real, y esperan con una condición y un plazo (esperarHasta).
// Change tk-10-tarjeta-y-cronometro (TK-10) · Las mesas esperadas que salen de mesaConOrdenesDeT05
// suman lo que ya traía su sesión de T05 (conLaSesionDeT05) y el confirmedAt de cada pedido; y los
// nombres de los comensales dejan de estar prohibidos en el estado y en la pantalla, porque HU-02.h5
// pide mostrarlos. Los emails y los tokens siguen prohibidos.
package com.tabbie.waiter.salon

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.DatosDePrueba.OpcionDeT05
import com.tabbie.waiter.DatosDePrueba.ValorDeT05
import com.tabbie.waiter.DatosDePrueba.itemDeT05
import com.tabbie.waiter.DatosDePrueba.mesaConOrdenesDeT05
import com.tabbie.waiter.DatosDePrueba.pedidoConItemsDeT05
import com.tabbie.waiter.PLAZO
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.esperarHasta
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.math.BigDecimal
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LecturaDeOrdenesTest {
    @get:Rule
    val compose = createComposeRule()

    private val servidor = MockWebServer()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()
    private val actualizadas = "2026-11-19T22:00:00Z mesas actualizadas origen=consulta"

    /** El confirmedAt de cada pedido de pedidoConItemsDeT05 (TK-10). */
    private val confirmadoEnT05 = Instant.parse("2026-11-19T21:36:00Z")

    /**
     * La mesa con lo que trae la sesión de mesaConOrdenesDeT05 desde TK-10: un comensal con su
     * nombre, amountPaid "0.00", createdAt 21:30, requestingHelp false y los umbrales 300, 600 y 900
     * del restaurante.
     */
    private fun MesaActiva.conLaSesionDeT05() = copy(
        comensales = Comensales(
            cantidad = 1,
            nombres = listOf(DatosDePrueba.nombreDeComensal(numero))
        ),
        pagado = BigDecimal("0.00"),
        ocupadaDesde = Instant.parse("2026-11-19T21:30:00Z"),
        pideAyuda = false,
        umbrales = Umbrales(amarillo = 300, rojo = 600, rojoParpadeante = 900)
    )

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

    /** T05 responde siempre lo que devuelve [cuerpo] en el momento de cada petición. */
    private fun t05Responde(cuerpo: () -> String) {
        servidor.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = respuesta(cuerpo())
        }
    }

    /** Mantiene al día un repositorio mientras corre [prueba], con el plazo de dos [PLAZO]. */
    private fun conElSalonAlDia(prueba: suspend (RepositorioDeSalon) -> Unit) = runBlocking {
        val repositorio = repositorio()
        val alDia = launch(Dispatchers.IO) { repositorio.mantenerAlDia() }
        try {
            withTimeout(PLAZO * 2) { prueba(repositorio) }
        } finally {
            alDia.cancelAndJoin()
        }
    }

    private fun mesasDe(estado: EstadoSalon): List<MesaActiva> =
        (estado as? EstadoSalon.ConMesas)?.mesas.orEmpty()

    private fun mesaDe(repositorio: RepositorioDeSalon, numero: Int): MesaActiva? =
        mesasDe(repositorio.estado.value).firstOrNull { it.numero == numero }

    private fun productosEn(mesa: MesaActiva, pestana: Pestana): List<String?> =
        mesa.gruposEn(pestana).flatMap { grupo -> grupo.filas.map { it.producto } }

    private fun BigDecimal?.vale(texto: String): Boolean =
        this != null && compareTo(BigDecimal(texto)) == 0

    // ---------- HU-02.c2 ----------

    @Test
    fun `HU-02_c2 · Salón lee cada ítem con cantidad, producto, categoría y opciones`() = runTest {
        // Las opciones llegan desordenadas: van por id de la opción elegida y por id del valor.
        val opciones = listOf(
            OpcionDeT05(32, listOf(ValorDeT05(321, "Bien dorada"))),
            OpcionDeT05(
                31,
                listOf(ValorDeT05(312, "Con orégano"), ValorDeT05(311, "Con chimichurri"))
            )
        )
        val mesa = mesaConOrdenesDeT05(
            21,
            1,
            11,
            "\"6000.00\"",
            pedidoConItemsDeT05(601, "confirmed", 1, itemDeT05(7001, 2, "Limonada", "Bebidas")),
            pedidoConItemsDeT05(
                602,
                "confirmed",
                1,
                itemDeT05(7002, 1, "Provoleta", "Entradas", opciones),
                itemDeT05(7003, 1, null)
            )
        )
        servidor.enqueue(respuesta(DatosDePrueba.respuestaDeT05(mesa)))

        val resultado = repositorio().consultarMesas()

        val provoleta = ItemDePedido(
            7002,
            1,
            "Provoleta",
            "Entradas",
            listOf("Con chimichurri", "Con orégano", "Bien dorada")
        )
        assertEquals(
            ResultadoMesas.Mesas(
                listOf(
                    MesaActiva(
                        numero = 1,
                        sesionDeMesaId = 11,
                        pedidos = listOf(
                            Pedido(
                                601,
                                EstadoDePedido.CONFIRMADO,
                                listOf(ItemDePedido(7001, 2, "Limonada", "Bebidas")),
                                confirmadoEn = confirmadoEnT05
                            ),
                            Pedido(
                                602,
                                EstadoDePedido.CONFIRMADO,
                                listOf(provoleta, ItemDePedido(7003, 1, null, null)),
                                confirmadoEn = confirmadoEnT05
                            )
                        ),
                        total = BigDecimal("6000.00")
                    ).conLaSesionDeT05()
                )
            ),
            resultado
        )
        assertEquals(1, servidor.requestCount)
    }

    private fun mesaOcupada(id: Int, numero: Int, producto: String, categoria: String) =
        mesaConOrdenesDeT05(
            id,
            numero,
            10 + numero,
            "\"1000.00\"",
            pedidoConItemsDeT05(
                500 + numero,
                "confirmed",
                numero,
                itemDeT05(7000 + numero, 1, producto, categoria)
            )
        )

    @Test
    fun `HU-02_c2 · de cinco mesas, las libres 3 y 5 no llegan y Pendientes trae 1, 2 y 4`() {
        val cuerpo = DatosDePrueba.respuestaDeT05(
            mesaOcupada(24, 4, "Pollo al verdeo", "Principales"),
            DatosDePrueba.mesaDeT05(id = 23, numero = 3, sesionId = null),
            mesaOcupada(21, 1, "Limonada", "Bebidas"),
            DatosDePrueba.mesaDeT05(id = 25, numero = 5, sesionId = null),
            mesaOcupada(22, 2, "Flan casero", "Postres")
        )
        t05Responde { cuerpo }

        conElSalonAlDia { repositorio ->
            esperarHasta("el Salón con mesas") { repositorio.estado.value is EstadoSalon.ConMesas }
            val mesas = mesasDe(repositorio.estado.value)

            assertEquals(listOf(1, 2, 4), mesas.map { it.numero }.sorted())
            assertEquals(listOf(1, 2, 4), mesas.mesasEn(Pestana.PENDIENTES).map { it.numero })
            val mesa1 = mesas.first { it.numero == 1 }
            assertEquals(listOf("Bebidas"), mesa1.gruposEn(Pestana.PENDIENTES).map { it.categoria })
        }
    }

    @Test
    fun `HU-02_c2 · ni los emails ni los tokens de T05 llegan al estado ni a la pantalla`() {
        val cuerpo = DatosDePrueba.respuestaDeT05(
            mesaConOrdenesDeT05(
                21,
                1,
                11,
                "\"6000.00\"",
                pedidoConItemsDeT05(
                    601,
                    "confirmed",
                    1,
                    itemDeT05(7001, 1, "Provoleta", "Entradas")
                ),
                pedidoConItemsDeT05(
                    602,
                    "in_kitchen",
                    1,
                    itemDeT05(7002, 1, "Milanesa napolitana", "Principales")
                )
            ),
            mesaConOrdenesDeT05(
                22,
                2,
                12,
                "\"1500.00\"",
                pedidoConItemsDeT05(603, "confirmed", 2, itemDeT05(7003, 2, "Limonada", "Bebidas"))
            )
        )
        t05Responde { cuerpo }
        var estado: EstadoSalon = EstadoSalon.Cargando
        conElSalonAlDia { repositorio ->
            esperarHasta("las dos mesas en el Salón") {
                mesasDe(repositorio.estado.value).size == 2
            }
            estado = repositorio.estado.value
        }
        val prohibidos = listOf(
            DatosDePrueba.emailDeComensal(1),
            DatosDePrueba.emailDeComensal(2),
            "FALSO-NO-ES-MERCADOPAGO",
            DatosDePrueba.MP_TOKEN_FALSO,
            DatosDePrueba.MP_REFRESH_FALSO
        )

        // En el estado: control positivo, los productos sí llegaron.
        val textoDelEstado = estado.toString()
        assertTrue(
            "El estado no trae los productos: $textoDelEstado",
            "Provoleta" in textoDelEstado
        )
        prohibidos.forEach { assertFalse("El estado trae $it", textoDelEstado.contains(it)) }

        // En la pantalla, en las dos pestañas.
        var pestana by mutableStateOf(Pestana.PENDIENTES)
        compose.setContent {
            TabbieTheme {
                PantallaOrdenes(
                    estado = estado,
                    pestana = pestana,
                    alElegirPestana = {},
                    alVolverACargar = {}
                )
            }
        }
        listOf(
            Pestana.PENDIENTES to "1 × Provoleta",
            Pestana.INGRESADAS to "1 × Milanesa napolitana"
        ).forEach { (cada, producto) ->
            pestana = cada
            compose.waitForIdle()
            // Control positivo: la pestaña está dibujada con sus pedidos.
            compose.onAllNodes(hasText(producto), useUnmergedTree = true).assertCountEquals(1)
            (prohibidos + "@").forEach { valor ->
                compose.onAllNodes(hasText(valor, substring = true), useUnmergedTree = true)
                    .assertCountEquals(0)
                compose.onAllNodes(
                    hasContentDescription(valor, substring = true),
                    useUnmergedTree = true
                ).assertCountEquals(0)
            }
        }
    }

    // ---------- HU-02.h8 ----------

    @Test
    fun `HU-02_h8 · el pedido cancelado sale de las dos pestañas y el total baja`() {
        val cancelada = AtomicBoolean(false)
        t05Responde {
            val provoleta = pedidoConItemsDeT05(
                601,
                if (cancelada.get()) "canceled" else "confirmed",
                2,
                itemDeT05(7001, 1, "Provoleta", "Entradas", precio = "4500")
            )
            val agua = pedidoConItemsDeT05(
                602,
                "confirmed",
                2,
                itemDeT05(7002, 1, "Agua mineral", "Bebidas", precio = "1500")
            )
            val total = if (cancelada.get()) "\"1500.00\"" else "\"6000.00\""
            DatosDePrueba.respuestaDeT05(mesaConOrdenesDeT05(22, 2, 12, total, provoleta, agua))
        }

        conElSalonAlDia { repositorio ->
            esperarHasta("la mesa 2 con el total en 6000.00") {
                mesaDe(repositorio, 2)?.total.vale("6000.00")
            }
            val antes = checkNotNull(mesaDe(repositorio, 2))
            assertEquals(BigDecimal("6000.00"), antes.total)
            assertEquals(
                listOf("Agua mineral", "Provoleta"),
                productosEn(antes, Pestana.PENDIENTES)
            )

            cancelada.set(true)
            esperarHasta("la mesa 2 con el total en 1500.00") {
                mesaDe(repositorio, 2)?.total.vale("1500.00")
            }
            val despues = checkNotNull(mesaDe(repositorio, 2))

            assertEquals(BigDecimal("1500.00"), despues.total)
            assertEquals(listOf("Agua mineral"), productosEn(despues, Pestana.PENDIENTES))
            assertEquals(emptyList<String?>(), productosEn(despues, Pestana.INGRESADAS))
        }
    }

    @Test
    fun `HU-02_h8 · el total se lee del texto del JSON, sin pasar por punto flotante`() {
        // "6000.00" leído como Double daría 6000.0; "99999999.99" como Float, 1.0E8.
        val cuerpo = DatosDePrueba.respuestaDeT05(
            mesaConOrdenesDeT05(21, 1, 11, "\"6000.00\""),
            mesaConOrdenesDeT05(22, 2, 12, "\"1500.00\""),
            mesaConOrdenesDeT05(23, 3, 13, "1500"),
            mesaConOrdenesDeT05(24, 4, 14, "\"99999999.99\"")
        )
        t05Responde { cuerpo }

        conElSalonAlDia { repositorio ->
            esperarHasta("las cuatro mesas en el Salón") {
                mesasDe(repositorio.estado.value).size == 4
            }

            assertEquals(BigDecimal("6000.00"), mesaDe(repositorio, 1)?.total)
            assertEquals(BigDecimal("1500.00"), mesaDe(repositorio, 2)?.total)
            assertTrue(
                "El total 1500 (número) no vale lo mismo que \"1500.00\"",
                mesaDe(repositorio, 3)?.total.vale("1500.00")
            )
            assertEquals(BigDecimal("99999999.99"), mesaDe(repositorio, 4)?.total)
        }
    }

    // ---------- Bordes ----------

    /** Una mesa de T05 mínima, con [sesion] como los campos de la sesión, ya en JSON. */
    private fun mesaMinima(sesion: String) = "[{\"id\":21,\"number\":1,\"activeSessionId\":11," +
        "\"activeSession\":{\"id\":11,\"tableId\":21,$sesion},\"isBusy\":true}]"

    @Test
    fun `Borde de total · sin total ni ítems, la consulta da la mesa con total nulo`() = runTest {
        // Control positivo: en la misma respuesta, la mesa 2 trae total e ítem, y se leen.
        val conTotalEItem = mesaConOrdenesDeT05(
            22,
            2,
            12,
            "\"6000.00\"",
            pedidoConItemsDeT05(602, "confirmed", 2, itemDeT05(7002, 1, "Agua mineral", "Bebidas"))
        )
        val sinTotalNiItems = mesaMinima("\"orders\":[{\"id\":601,\"status\":\"confirmed\"}]")
        servidor.enqueue(respuesta(sinTotalNiItems.removeSuffix("]") + ",$conTotalEItem]"))

        val resultado = repositorio().consultarMesas()

        val leida = MesaActiva(
            2,
            12,
            listOf(
                Pedido(
                    602,
                    EstadoDePedido.CONFIRMADO,
                    listOf(ItemDePedido(7002, 1, "Agua mineral", "Bebidas")),
                    confirmadoEn = confirmadoEnT05
                )
            ),
            total = BigDecimal("6000.00")
        ).conLaSesionDeT05()
        assertEquals(
            ResultadoMesas.Mesas(
                listOf(
                    MesaActiva(1, 11, listOf(Pedido(601, EstadoDePedido.CONFIRMADO)), total = null),
                    leida
                )
            ),
            resultado
        )
        assertEquals(actualizadas + " cantidad=2 sesiones=[11,12]", registro.lineas.first())
    }

    @Test
    fun `Borde de total · con total e ítems, la consulta los trae`() = runTest {
        val item = itemDeT05(7001, 1, "Provoleta", "Entradas")
        val pedido = "{\"id\":601,\"status\":\"confirmed\",\"items\":[$item]}"
        servidor.enqueue(respuesta(mesaMinima("\"total\":\"4500.00\",\"orders\":[$pedido]")))

        val resultado = repositorio().consultarMesas()

        assertEquals(
            ResultadoMesas.Mesas(
                listOf(
                    MesaActiva(
                        1,
                        11,
                        listOf(
                            Pedido(
                                601,
                                EstadoDePedido.CONFIRMADO,
                                listOf(ItemDePedido(7001, 1, "Provoleta", "Entradas"))
                            )
                        ),
                        total = BigDecimal("4500.00")
                    )
                )
            ),
            resultado
        )
    }

    private fun mesaConUnPedido(estado: String) = DatosDePrueba.respuestaDeT05(
        mesaConOrdenesDeT05(
            21,
            1,
            11,
            "\"4500.00\"",
            pedidoConItemsDeT05(601, estado, 1, itemDeT05(7001, 1, "Provoleta", "Entradas"))
        )
    )

    @Test
    fun `Borde de estado · un pedido served, que la app no conoce, se descarta`() = runTest {
        servidor.enqueue(respuesta(mesaConUnPedido("served")))

        val resultado = repositorio().consultarMesas()

        assertEquals(
            ResultadoMesas.Mesas(
                listOf(MesaActiva(1, 11, emptyList(), BigDecimal("4500.00")).conLaSesionDeT05())
            ),
            resultado
        )
    }

    @Test
    fun `Borde de estado · un pedido confirmed entra con sus ítems`() = runTest {
        servidor.enqueue(respuesta(mesaConUnPedido("confirmed")))

        val resultado = repositorio().consultarMesas()

        val pedido = Pedido(
            601,
            EstadoDePedido.CONFIRMADO,
            listOf(ItemDePedido(7001, 1, "Provoleta", "Entradas")),
            confirmadoEn = confirmadoEnT05
        )
        assertEquals(
            ResultadoMesas.Mesas(
                listOf(MesaActiva(1, 11, listOf(pedido), BigDecimal("4500.00")).conLaSesionDeT05())
            ),
            resultado
        )
    }
}
