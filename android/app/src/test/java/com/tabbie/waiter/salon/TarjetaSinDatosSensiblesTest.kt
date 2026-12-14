// Change tk-10-tarjeta-y-cronometro (TK-10) · HU-02.h5 de punta a punta en la suite (design D1 y
// D2, DP-84, PA-6): T05 trae la mesa 1 con emails, un invitado sin nombre, un nombre en blanco, un
// nombre que es un email y el restaurante con los tokens de MercadoPago de mentira (O4). Salón lee
// con la API real de ClienteHttp contra MockWebServer y anota en un registro real; la pantalla se
// dibuja con ese estado, con Compose UI test sobre Robolectric.
// Cubre: HU-02.h5 (la fila dice "4 comensales · Ana" en las dos pestañas; ningún nodo tiene un
// texto ni una descripción con @, con invitado. ni con los tokens; las líneas del registro de esa
// consulta no tienen "Ana", @ ni los tokens; MesaActiva.toString(), Comensales.toString() y
// ComensalDeRed.toString() no tienen el nombre; sin ningún nombre que se pueda mostrar, la fila dice
// "4 comensales").
package com.tabbie.waiter.salon

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.ComensalDeRed
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.time.Instant
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class TarjetaSinDatosSensiblesTest {
    @get:Rule
    val compose = createComposeRule()

    private val servidor = MockWebServer()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()

    private val hora: Instant = Instant.parse("2026-11-19T22:00:00Z")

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

    // ---------- La respuesta de T05 de HU-02.h5 ----------

    private fun comensal(id: Int, nombre: String, email: String) =
        "{\"id\":$id,\"email\":\"$email\",\"role\":\"user\",\"isGuest\":false," +
            "\"name\":$nombre,\"restaurant\":null}"

    /**
     * La mesa 1 con [usuarios] (cada uno, de [comensal]), un pedido confirmado y otro en cocina,
     * y el restaurante con las credenciales de cobro de mentira.
     */
    private fun mesa1(vararg usuarios: String): String {
        val restaurante = listOf(
            "\"id\":\"${DatosDePrueba.RESTAURANTE_1}\"",
            "\"name\":\"Restaurante Inventado Uno\"",
            "\"mercadoPagoToken\":\"${DatosDePrueba.MP_TOKEN_FALSO}\"",
            "\"mercadoPagoRefreshToken\":\"${DatosDePrueba.MP_REFRESH_FALSO}\"",
            "\"mercadoPagoUserId\":\"1000000001\"",
            "\"yellowTicketSeconds\":300,\"redTicketSeconds\":420,\"redPulseTicketSeconds\":600"
        ).joinToString(separator = ",", prefix = "{", postfix = "}")
        val pedidoConfirmado = "{\"id\":601,\"status\":\"confirmed\"," +
            "\"confirmedAt\":\"2026-11-19T21:58:00.000Z\",\"items\":[" +
            DatosDePrueba.itemDeT05(7001, 1, "Provoleta", "Entradas") + "]}"
        val pedidoEnCocina = "{\"id\":602,\"status\":\"in_kitchen\"," +
            "\"confirmedAt\":\"2026-11-19T21:55:00.000Z\",\"items\":[" +
            DatosDePrueba.itemDeT05(7002, 1, "Milanesa napolitana", "Principales") + "]}"
        return "[{\"id\":21,\"number\":1,\"restaurant\":$restaurante,\"activeSessionId\":11," +
            "\"activeSession\":{\"id\":11,\"tableId\":21,\"total\":\"4500.00\"," +
            "\"amountPaid\":\"0.00\",\"requestingHelp\":false," +
            "\"createdAt\":\"2026-11-19T21:35:00.000Z\"," +
            "\"users\":[${usuarios.joinToString(",")}]," +
            "\"orders\":[$pedidoConfirmado,$pedidoEnCocina]},\"isBusy\":true}]"
    }

    private val ana = comensal(201, "\"Ana\"", "ana@example.com")
    private val invitado = comensal(202, "null", "invitado.g-1@example.com")
    private val enBlanco = comensal(203, "\"  \"", "blanco.inventado@example.com")
    private val conArroba = comensal(204, "\"beto@example.com\"", "beto.inventado@example.com")

    /** Lo que no puede llegar ni a la pantalla ni al registro. */
    private val prohibidos = listOf(
        "@",
        "invitado.",
        "beto",
        "FALSO-NO-ES-MERCADOPAGO",
        DatosDePrueba.MP_TOKEN_FALSO,
        DatosDePrueba.MP_REFRESH_FALSO
    )

    /** Consulta T05 una vez y devuelve el estado con las mesas. */
    private fun consultar(cuerpo: String): EstadoSalon {
        servidor.enqueue(respuesta(cuerpo))
        val resultado = runBlocking { repositorio().consultarMesas() }
        val mesas = (resultado as? ResultadoMesas.Mesas)?.mesas
            ?: throw AssertionError("La consulta no dio las mesas: $resultado")
        return EstadoSalon.ConMesas(mesas)
    }

    // ---------- Lo que se mira en la pantalla ----------

    private var pestana by mutableStateOf(Pestana.PENDIENTES)

    private fun mostrar(estado: EstadoSalon) {
        compose.setContent {
            TabbieTheme {
                PantallaOrdenes(
                    estado = estado,
                    pestana = pestana,
                    alElegirPestana = { pestana = it },
                    alVolverACargar = {},
                    ahora = { hora }
                )
            }
        }
    }

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    /** Hay un nodo con exactamente [texto] que es [tag] o está dentro. */
    private fun dice(tag: String, texto: String) {
        compose.onAllNodes(
            hasText(texto) and (hasTestTag(tag) or dentroDe(tag)),
            useUnmergedTree = true
        ).assertCountEquals(1)
    }

    /** Todos los textos y las descripciones de la pantalla. */
    private fun textosDeLaPantalla(): List<String> = compose
        .onAllNodes(SemanticsMatcher("cualquier nodo") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { nodo ->
            nodo.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                nodo.config.getOrNull(SemanticsProperties.EditableText)?.text.let {
                    listOfNotNull(it)
                } +
                nodo.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }

    private fun ningunoProhibidoEnLaPantalla() {
        val textos = textosDeLaPantalla()
        prohibidos.forEach { valor ->
            val conValor = textos.filter { it.contains(valor, ignoreCase = true) }
            assertTrue("Hay textos con «$valor» en la pantalla: $conValor", conValor.isEmpty())
        }
    }

    // ---------- HU-02.h5 ----------

    @Test
    fun `HU-02_h5 · la fila dice 4 comensales · Ana, sin @ ni tokens, en las dos pestañas`() {
        mostrar(consultar(mesa1(ana, invitado, enBlanco, conArroba)))

        listOf(
            Pestana.PENDIENTES to "1 × Provoleta",
            Pestana.INGRESADAS to "1 × Milanesa napolitana"
        ).forEach { (cada, producto) ->
            pestana = cada
            compose.waitForIdle()
            // Control positivo: la tarjeta está dibujada con sus pedidos.
            dice("mesa-1", producto)
            dice("comensales-mesa-1", "4 comensales · Ana")
            ningunoProhibidoEnLaPantalla()
        }
    }

    @Test
    fun `HU-02_h5 · sin ningún nombre que se pueda mostrar, la fila dice 4 comensales`() {
        val otroEnBlanco = comensal(205, "\"\"", "vacio.inventado@example.com")
        mostrar(consultar(mesa1(invitado, enBlanco, conArroba, otroEnBlanco)))

        dice("comensales-mesa-1", "4 comensales")
        compose.onAllNodes(
            hasText("·", substring = true) and
                (hasTestTag("comensales-mesa-1") or dentroDe("comensales-mesa-1")),
            useUnmergedTree = true
        ).assertCountEquals(0)
        ningunoProhibidoEnLaPantalla()
    }

    @Test
    fun `HU-02_h5 · las líneas del registro de la consulta no tienen Ana, @ ni los tokens`() {
        val estado = consultar(mesa1(ana, invitado, enBlanco, conArroba))

        // Control positivo: Salón leyó el nombre, y el registro anotó la consulta.
        val mesa = (estado as? EstadoSalon.ConMesas)?.mesas?.singleOrNull()
        assertEquals(Comensales(cantidad = 4, nombres = listOf("Ana")), mesa?.comensales)
        assertTrue(
            "El registro no anotó la consulta: ${registro.lineas}",
            registro.lineas.any {
                it.contains(" mesas actualizadas origen=consulta cantidad=1 sesiones=[11]")
            }
        )
        registro.lineas.forEachIndexed { indice, linea ->
            (prohibidos + "Ana").forEach { valor ->
                assertFalse("La línea $indice contiene «$valor»", linea.contains(valor))
            }
        }
    }

    @Test
    fun `HU-02_h5 · el toString de la mesa, de los comensales y del de red no tiene Ana`() {
        val estado = consultar(mesa1(ana, invitado, enBlanco, conArroba))
        val mesa = (estado as? EstadoSalon.ConMesas)?.mesas?.singleOrNull()
            ?: throw AssertionError("No llegó la mesa 1: $estado")

        // Control positivo: la mesa lleva el nombre.
        assertEquals(listOf("Ana"), mesa.comensales.nombres)
        val textos = mapOf(
            "MesaActiva" to mesa.toString(),
            "EstadoSalon" to estado.toString(),
            "Comensales" to Comensales(cantidad = 2, nombres = listOf("Ana", "Beto")).toString(),
            "ComensalDeRed" to ComensalDeRed(name = "Ana").toString()
        )
        textos.forEach { (que, texto) ->
            assertFalse("$que tiene el nombre: $texto", texto.contains("Ana"))
            assertFalse("$que tiene el otro nombre: $texto", texto.contains("Beto"))
            prohibidos.forEach { valor ->
                assertFalse("$que tiene «$valor»: $texto", texto.contains(valor))
            }
        }
    }
}
