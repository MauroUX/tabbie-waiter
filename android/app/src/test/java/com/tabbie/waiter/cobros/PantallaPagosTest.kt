// Change tk-14-pagos-solicitudes (TK-14) · La pantalla "Pagos" (design D5 a D7 y D9), con
// Compose UI test sobre Robolectric, a 960 × 600 dp, y cada estado puesto directo en PantallaPagos.
// Cubre los estados (carga, error con "Volver a cargar", vacío y con datos); HU-06.c1 (las tarjetas
// pagos-mesa-1 y pagos-mesa-2 en la grilla, en ese orden, y "Sin solicitudes de cobro" sin ningún
// ítem); HU-06.c2 (el ítem con el nombre, el monto, la propina y el medio de pago, y los dos
// botones, que llaman a su acción con el requestId y nada más; sin propina no hay línea de propina);
// HU-06.h6 (los nombres a la vista y ningún texto con "@"); HU-06.h7 (con userId "guest", "0",
// vacío o ausente, "Comensal sin identificar" en lugar del nombre, la explicación y "Confirmar pago"
// deshabilitado; con "1", el nombre); y "Comensal sin nombre".
// Además, con PagosConectada y un PagosViewModel real sobre Cobros contra MockWebServer: tocar
// "Confirmar pago" y "Eliminar" no manda ninguna petición hasta TK-15 (design D6).
// Los textos y los botones se buscan dentro de solicitud-<requestId>, en el árbol sin fusionar.
// Por la disputa aceptada por el humano: en HU-06.h7 con userId 0, vacío o ausente, cada solicitud
// va en su mesa, porque tres tarjetas sin comensal en una sola mesa no entran en 960 × 600 dp.
// Revisión adversarial del PR #34 (hallazgo 3, HU-06.h6, DP-186): un comensal identificado con un
// userName con forma de email dice "Comensal sin nombre", con "Confirmar pago" habilitado, y
// ningún texto tiene "@".
package com.tabbie.waiter.cobros

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.ReplicaDePrueba
import com.tabbie.waiter.cobros.SolicitudesDePrueba.solicitud
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class PantallaPagosTest {
    @get:Rule
    val compose = createComposeRule()

    private val nbsp = " "
    private val cargando = "Cargando pagos…"
    private val errorTitulo = "No se pudieron cargar los pagos"
    private val errorLinea = "La app vuelve a consultar sola en unos segundos."
    private val volverACargar = "Volver a cargar"
    private val sinMesas = "No hay mesas ocupadas"
    private val sinMesasLinea = "Cuando un comensal ocupe una mesa, aparece acá."
    private val sinSolicitudes = "Sin solicitudes de cobro"
    private val sinIdentificar = "Comensal sin identificar"
    private val sinNombre = "Comensal sin nombre"
    private val explicacion = "No se puede confirmar sin comensal. Registra el monto como cobro " +
        "manual y después elimina esta solicitud."
    private val confirmar = "Confirmar pago"
    private val eliminar = "Eliminar"
    private val mensajes = listOf(cargando, errorTitulo, sinMesas, volverACargar)

    private val tagPantalla = "pantalla-pagos"
    private val tagGrilla = "grilla-pagos"

    private var estado by mutableStateOf<EstadoPagos>(EstadoPagos.Cargando)
    private var vecesVolverACargar = 0
    private val confirmados = mutableListOf<String>()
    private val eliminados = mutableListOf<String>()

    // ---------- Las solicitudes de los tests (nombres del salón de ejemplo, inventados) ----------

    private val gonzalo = solicitud(
        "sol-gonzalo",
        mesa = 1,
        sesion = 101,
        userId = "101",
        nombre = "Gonzalo",
        monto = "1650",
        montoSinPropina = "1500",
        metodo = "POS"
    )
    private val carla = solicitud(
        "sol-carla",
        mesa = 2,
        sesion = 102,
        userId = "102",
        nombre = "Carla",
        monto = "1000",
        montoSinPropina = "1000",
        metodo = "Cash"
    )

    private fun sinComensal(id: String, userId: String?, mesa: Int = 3, sesion: Int = 103) =
        solicitud(
            id,
            mesa = mesa,
            sesion = sesion,
            userId = userId,
            nombre = "Nombre Que No Se Ve",
            monto = "500",
            montoSinPropina = "500",
            metodo = "Cash"
        )

    // ---------- Cómo se muestra ----------

    private fun mostrar(inicial: EstadoPagos) {
        estado = inicial
        compose.setContent {
            TabbieTheme {
                PantallaPagos(
                    estado = estado,
                    alVolverACargar = { vecesVolverACargar++ },
                    alConfirmar = { confirmados += it },
                    alEliminar = { eliminados += it }
                )
            }
        }
    }

    private fun conMesas(vararg mesas: MesaDePagos) = EstadoPagos.ConMesas(mesas.toList())

    // ---------- Lo que se mira ----------

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun tarjeta(numero: Int) = "pagos-mesa-$numero"

    private fun item(id: String) = "solicitud-$id"

    private val esItem = SemanticsMatcher("testTag que empieza por solicitud-") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("solicitud-") == true
    }

    private fun texto(tag: String, texto: String) =
        compose.onNode(hasText(texto) and dentroDe(tag), useUnmergedTree = true)

    private fun dice(tag: String, vararg textos: String) {
        textos.forEach { texto(tag, it).assertIsDisplayed() }
    }

    private fun noDice(tag: String, vararg textos: String) {
        textos.forEach {
            compose.onAllNodes(
                hasText(it, substring = true) and (hasTestTag(tag) or dentroDe(tag)),
                useUnmergedTree = true
            ).assertCountEquals(0)
        }
    }

    /** El botón con [rotulo] del ítem [id]: el nodo que se toca, con el rótulo en él o adentro. */
    private fun boton(id: String, rotulo: String) = compose.onNode(
        hasClickAction() and
            (hasText(rotulo) or hasAnyDescendant(hasText(rotulo))) and
            dentroDe(item(id)),
        useUnmergedTree = true
    )

    private fun hayTarjeta(numero: Int) {
        compose.onNode(hasTestTag(tarjeta(numero)) and dentroDe(tagGrilla), useUnmergedTree = true)
            .assertIsDisplayed()
        dice(tarjeta(numero), "Mesa $numero")
    }

    private fun muestraSolo(mensaje: String?) {
        mensajes.forEach {
            if (it == mensaje) {
                compose.onNodeWithText(it).assertIsDisplayed()
            } else {
                compose.onNodeWithText(it).assertDoesNotExist()
            }
        }
    }

    /** Todos los textos del árbol sin fusionar: los escritos y las descripciones. */
    private fun textosDeLaPantalla(): List<String> = compose
        .onAllNodes(SemanticsMatcher("cualquiera") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { nodo ->
            nodo.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                nodo.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                listOfNotNull(nodo.config.getOrNull(SemanticsProperties.EditableText)?.text)
        }

    // ---------- Estados ----------

    @Test
    fun `Pagos · carga · muestra que los pagos están llegando`() {
        mostrar(EstadoPagos.Cargando)

        compose.onNodeWithTag(tagPantalla).assertIsDisplayed()
        muestraSolo(cargando)
        compose.onNodeWithTag(tagGrilla).assertDoesNotExist()
    }

    @Test
    fun `Pagos · error · dice qué falló y cómo sigue, y Volver a cargar va una vez`() {
        mostrar(EstadoPagos.Error)

        compose.onNodeWithTag(tagPantalla).assertIsDisplayed()
        compose.onNodeWithText(errorTitulo).assertIsDisplayed()
        compose.onNodeWithText(errorLinea).assertIsDisplayed()
        compose.onNodeWithText(cargando).assertDoesNotExist()
        compose.onNodeWithText(sinMesas).assertDoesNotExist()
        compose.onNodeWithTag(tagGrilla).assertDoesNotExist()
        compose.onNodeWithText(volverACargar).assertIsDisplayed().performClick()

        assertEquals(1, vecesVolverACargar)
        assertEquals(emptyList<String>(), confirmados + eliminados)
    }

    @Test
    fun `Pagos · vacío · sin mesas ocupadas dice No hay mesas ocupadas`() {
        mostrar(EstadoPagos.SinMesas)

        compose.onNodeWithTag(tagPantalla).assertIsDisplayed()
        muestraSolo(sinMesas)
        compose.onNodeWithText(sinMesasLinea).assertIsDisplayed()
        compose.onNodeWithTag(tagGrilla).assertDoesNotExist()
    }

    @Test
    fun `Pagos · con datos · la grilla con las tarjetas y ningún mensaje de estado`() {
        mostrar(conMesas(MesaDePagos(1, 101, listOf(gonzalo))))

        compose.onNodeWithTag(tagPantalla).assertIsDisplayed()
        compose.onNode(hasTestTag(tagGrilla) and dentroDe(tagPantalla), useUnmergedTree = true)
            .assertIsDisplayed()
        hayTarjeta(1)
        muestraSolo(null)
    }

    // ---------- HU-06.c1 ----------

    @Test
    fun `HU-06_c1 · dos mesas dan dos tarjetas en orden, y la 2 dice Sin solicitudes de cobro`() {
        mostrar(conMesas(MesaDePagos(1, 101, listOf(gonzalo)), MesaDePagos(2, 102, emptyList())))

        hayTarjeta(1)
        hayTarjeta(2)
        compose.onNodeWithTag(tarjeta(3), useUnmergedTree = true).assertDoesNotExist()
        val uno = compose.onNodeWithTag(tarjeta(1), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val dos = compose.onNodeWithTag(tarjeta(2), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue(
            "pagos-mesa-1 no va antes que pagos-mesa-2",
            uno.top < dos.top || (uno.top == dos.top && uno.left < dos.left)
        )
        compose.onNode(
            hasTestTag("sin-solicitudes") and dentroDe(tarjeta(2)),
            useUnmergedTree = true
        ).assertIsDisplayed()
        dice(tarjeta(2), sinSolicitudes)
        compose.onAllNodes(esItem and dentroDe(tarjeta(2)), useUnmergedTree = true)
            .assertCountEquals(0)
        // Control positivo: la mesa 1 tiene su ítem y no dice "Sin solicitudes de cobro".
        compose.onAllNodes(esItem and dentroDe(tarjeta(1)), useUnmergedTree = true)
            .assertCountEquals(1)
        noDice(tarjeta(1), sinSolicitudes)
    }

    @Test
    fun `HU-06_c1 · con varias solicitudes en una mesa, van todas en su tarjeta, en orden`() {
        val otra = solicitud("sol-ines", 1, 101, userId = "105", nombre = "Inés", metodo = "POS")
        mostrar(conMesas(MesaDePagos(1, 101, listOf(gonzalo, otra))))

        val primero = compose.onNode(
            hasTestTag(item(gonzalo.id)) and dentroDe(tarjeta(1)),
            useUnmergedTree = true
        ).assertIsDisplayed().getUnclippedBoundsInRoot()
        val segundo = compose.onNode(
            hasTestTag(item(otra.id)) and dentroDe(tarjeta(1)),
            useUnmergedTree = true
        ).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("La más antigua no va arriba", primero.bottom <= segundo.top)
    }

    // ---------- HU-06.c2 ----------

    @Test
    fun `HU-06_c2 · el ítem de 1500 por POS tiene nombre, monto, propina, POS y dos botones`() {
        mostrar(conMesas(MesaDePagos(1, 101, listOf(gonzalo))))

        compose.onNode(
            hasTestTag(item(gonzalo.id)) and dentroDe(tarjeta(1)),
            useUnmergedTree = true
        ).assertIsDisplayed()
        dice(item(gonzalo.id), "Gonzalo", "$${nbsp}1.500,00", "Propina $${nbsp}150,00", "POS")
        boton(gonzalo.id, confirmar).assertIsDisplayed().assertIsEnabled()
        boton(gonzalo.id, eliminar).assertIsDisplayed().assertIsEnabled()
        noDice(item(gonzalo.id), sinIdentificar, explicacion)
    }

    @Test
    fun `HU-06_c2 · Confirmar pago y Eliminar llaman a su acción una vez con el requestId`() {
        mostrar(conMesas(MesaDePagos(1, 101, listOf(gonzalo))))

        boton(gonzalo.id, confirmar).performClick()
        compose.waitForIdle()
        assertEquals(listOf(gonzalo.id), confirmados)
        assertEquals(emptyList<String>(), eliminados)

        boton(gonzalo.id, eliminar).performClick()
        compose.waitForIdle()
        assertEquals(listOf(gonzalo.id), confirmados)
        assertEquals(listOf(gonzalo.id), eliminados)
        assertEquals(0, vecesVolverACargar)
        // La pantalla no cambia: el ítem sigue igual.
        dice(item(gonzalo.id), "Gonzalo", "$${nbsp}1.500,00", "Propina $${nbsp}150,00", "POS")
    }

    @Test
    fun `HU-06_c2 · sin propina no hay línea de propina, y Cash dice Efectivo`() {
        mostrar(conMesas(MesaDePagos(2, 102, listOf(carla))))

        dice(item(carla.id), "Carla", "$${nbsp}1.000,00", "Efectivo")
        noDice(item(carla.id), "Propina")
        boton(carla.id, confirmar).assertIsEnabled()
        boton(carla.id, eliminar).assertIsEnabled()
    }

    @Test
    fun `HU-06_c2 · sin noTipAmount se ve el amount, sin propina, y otro método va tal cual`() {
        val otra = solicitud(
            "sol-otra",
            mesa = 1,
            sesion = 101,
            nombre = "Gonzalo",
            monto = "1200",
            montoSinPropina = null,
            metodo = "Transferencia"
        )
        mostrar(conMesas(MesaDePagos(1, 101, listOf(otra))))

        dice(item(otra.id), "Gonzalo", "$${nbsp}1.200,00", "Transferencia")
        noDice(item(otra.id), "Propina")
    }

    // ---------- HU-06.h6 ----------

    @Test
    fun `HU-06_h6 · los comensales aparecen por su nombre y ningún texto tiene @`() {
        mostrar(
            conMesas(
                MesaDePagos(1, 101, listOf(gonzalo)),
                MesaDePagos(2, 102, listOf(carla)),
                MesaDePagos(3, 103, listOf(sinComensal("sol-guest", "guest")))
            )
        )

        dice(item(gonzalo.id), "Gonzalo")
        dice(item(carla.id), "Carla")
        val textos = textosDeLaPantalla()
        // Control positivo: el árbol tiene los textos de la pantalla.
        assertTrue("No se leyó el árbol: $textos", textos.contains("Gonzalo"))
        assertEquals(emptyList<String>(), textos.filter { it.contains("@") })
    }

    @Test
    fun `HU-06_h6 · un userName con forma de email dice Comensal sin nombre y no muestra el @`() {
        val conEmail = solicitud(
            "sol-email",
            mesa = 1,
            sesion = 101,
            userId = "7",
            nombre = "ana@example.com",
            monto = "1500",
            montoSinPropina = "1500",
            metodo = "Cash"
        )
        mostrar(conMesas(MesaDePagos(1, 101, listOf(conEmail))))

        dice(item(conEmail.id), sinNombre)
        noDice(item(conEmail.id), sinIdentificar, explicacion)
        boton(conEmail.id, confirmar).assertIsEnabled()
        val textos = textosDeLaPantalla()
        // Control positivo: el árbol tiene los textos de la pantalla.
        assertTrue("No se leyó el árbol: $textos", textos.contains(sinNombre))
        assertEquals(emptyList<String>(), textos.filter { it.contains("@") })
    }

    // ---------- HU-06.h7 ----------

    @Test
    fun `HU-06_h7 · con userId guest dice Comensal sin identificar y no el nombre`() {
        val guest = sinComensal("sol-guest", "guest")
        mostrar(conMesas(MesaDePagos(3, 103, listOf(guest))))

        dice(item(guest.id), sinIdentificar, "$${nbsp}500,00", "Efectivo", explicacion)
        compose.onAllNodes(hasText("Nombre Que No Se Ve", substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
        boton(guest.id, confirmar).assertIsDisplayed().assertIsNotEnabled()
        boton(guest.id, eliminar).assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun `HU-06_h7 · sin comensal, Confirmar pago no llama a nada y Eliminar sí`() {
        val guest = sinComensal("sol-guest", "guest")
        mostrar(conMesas(MesaDePagos(3, 103, listOf(guest))))

        boton(guest.id, confirmar).performClick()
        compose.waitForIdle()
        boton(guest.id, eliminar).performClick()
        compose.waitForIdle()

        assertEquals(emptyList<String>(), confirmados)
        assertEquals(listOf(guest.id), eliminados)
    }

    @Test
    fun `HU-06_h7 · con userId 0, vacío o ausente también dice Comensal sin identificar`() {
        // Una por mesa: cada tarjeta sin comensal mide como en P-05, y tres en una sola mesa no
        // entran en la ventana de 960 × 600 dp.
        val cero = sinComensal("sol-cero", "0", mesa = 3, sesion = 103)
        val vacio = sinComensal("sol-vacio", "", mesa = 5, sesion = 105)
        val ausente = sinComensal("sol-ausente", null, mesa = 6, sesion = 106)
        val sinIdentificarTodas = listOf(cero, vacio, ausente)
        mostrar(
            conMesas(
                MesaDePagos(3, 103, listOf(cero)),
                MesaDePagos(5, 105, listOf(vacio)),
                MesaDePagos(6, 106, listOf(ausente))
            )
        )

        sinIdentificarTodas.forEach {
            dice(item(it.id), sinIdentificar, explicacion)
            boton(it.id, confirmar).assertIsNotEnabled()
        }
        compose.onAllNodes(hasText("Nombre Que No Se Ve", substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `HU-06_h7 · con userId 1 se ve el nombre y Confirmar pago está disponible`() {
        val identificado = solicitud(
            "sol-uno",
            mesa = 3,
            sesion = 103,
            userId = "1",
            nombre = "Diego",
            monto = "500",
            montoSinPropina = "500"
        )
        mostrar(conMesas(MesaDePagos(3, 103, listOf(identificado))))

        dice(item(identificado.id), "Diego")
        noDice(item(identificado.id), sinIdentificar, explicacion)
        boton(identificado.id, confirmar).assertIsEnabled()
    }

    @Test
    fun `Pagos · identificado sin userName, o en blanco, dice Comensal sin nombre`() {
        val sinUserName = solicitud("sol-sin", 1, 101, userId = "7", nombre = null)
        val enBlanco = solicitud("sol-blanco", 1, 101, userId = "8", nombre = "   ")
        mostrar(conMesas(MesaDePagos(1, 101, listOf(sinUserName, enBlanco))))

        listOf(sinUserName, enBlanco).forEach {
            dice(item(it.id), sinNombre)
            noDice(item(it.id), sinIdentificar, explicacion)
            boton(it.id, confirmar).assertIsEnabled()
        }
    }

    // ---------- PagosConectada: los botones no mandan ninguna petición (D6) ----------

    @Test
    fun `HU-06_c2 · con PagosConectada, tocar los dos botones no manda ninguna petición`() {
        val servidor = MockWebServer()
        val replica = ReplicaDePrueba()
        servidor.dispatcher = replica
        servidor.start()
        try {
            replica.solicitudes = "[" + SolicitudesDePrueba.json(
                "sol-gonzalo",
                1,
                101,
                userName = "Gonzalo",
                amount = "1650",
                noTipAmount = "1500",
                method = "POS"
            ) + "]"
            val sesion = SesionEnMemoria()
            sesion.guardar(DatosDePrueba.sesion())
            val api = ClienteHttp.crearRetrofit(servidor.url("/").toString(), sesion)
                .create(ApiTabbie::class.java)
            val cobros = RepositorioDeCobros(api, sesion, RegistroEnLista().registro)
            runBlocking { cobros.actualizarSolicitudes() }
            val salon = mockk<RepositorioDeSalon>()
            every { salon.estado } returns
                MutableStateFlow<EstadoSalon>(EstadoSalon.ConMesas(listOf(MesaActiva(1, 101))))
            val viewModel = PagosViewModel(salon, cobros)
            compose.setContent { TabbieTheme { PagosConectada(viewModel = viewModel) } }
            compose.waitUntil("se ve la solicitud de Gonzalo", 5_000) {
                compose.onAllNodes(hasTestTag(item("sol-gonzalo")), useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            // Control positivo: la app sí habló con el servidor, para traer la solicitud.
            val antes = servidor.requestCount
            assertEquals(1, antes)

            boton("sol-gonzalo", confirmar).performClick()
            compose.waitForIdle()
            boton("sol-gonzalo", eliminar).performClick()
            compose.waitForIdle()

            assertEquals(antes, servidor.requestCount)
            assertEquals(listOf(ReplicaDePrueba.RUTA_SOLICITUDES), replica.rutas.toList())
            verify(exactly = 0) { salon.volverACargar() }
            dice(item("sol-gonzalo"), "Gonzalo", "$${nbsp}1.500,00", "POS")
        } finally {
            servidor.close()
        }
    }
}
