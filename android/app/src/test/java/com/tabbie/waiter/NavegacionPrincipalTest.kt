// Change tk-09-ordenes (TK-09) · La navegación principal (design D5 y D6), con Compose UI test sobre
// Robolectric, a 960 × 600 dp: NavegacionPrincipal con "Órdenes" (PantallaOrdenes) o "Pagos"
// (PagosProvisoria) adentro, y la sección y la pestaña en el estado del test.
// Cubre HU-02.c1 (la barra lateral a la izquierda y de alto completo, con "Órdenes" activa y "Pagos"
// no; tocar "Pagos" la elige, muestra su estado provisorio y deja la barra; al volver, "Órdenes"
// sigue en su pestaña) y HU-02.h6 en la suite: con el corte, el aviso va arriba del contenido y a la
// derecha de la barra, sobre la carga, con mesas y sobre "Pagos"; sin corte, no está. Lo que
// PantallaSalonTest (TK-06) probaba del aviso pasa acá, porque el aviso sale de la pantalla.
// Correcciones de la revisión adversarial (PR #29, design D5): HU-02.c1 también con
// NavegacionConectada y OrdenesConectada sobre un SalonViewModel real, creado fuera de la
// composición, para que la pestaña no viva en el test: tiene que sobrevivir a ir y volver de "Pagos".
// El repositorio y el Monitor van en MockK.
// Change tk-14-pagos-solicitudes (TK-14): "Pagos" deja de ser provisoria (DP-147 se va; HU-02.c1
// modificado). Donde estaba PagosProvisoria va PantallaPagos sin mesas ocupadas, con su testTag
// pantalla-pagos y sus textos; lo que afirma cada test no cambia. NavegacionConectada recibe además
// el IndicadorDePagosViewModel (con el Salón y Cobros en MockK) y una pantalla "Pagos" puesta directo,
// porque sus valores por defecto los da Hilt.
package com.tabbie.waiter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.cobros.EstadoDeCobros
import com.tabbie.waiter.cobros.EstadoPagos
import com.tabbie.waiter.cobros.IndicadorDePagosViewModel
import com.tabbie.waiter.cobros.PantallaPagos
import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.red.Conexion
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.MandarACocina
import com.tabbie.waiter.salon.MandarACocinaViewModel
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.enCocina
import com.tabbie.waiter.salon.MesasDePrueba.item
import com.tabbie.waiter.salon.MesasDePrueba.mesa
import com.tabbie.waiter.salon.OrdenesConectada
import com.tabbie.waiter.salon.PantallaOrdenes
import com.tabbie.waiter.salon.Pestana
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.salon.SalonViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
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
class NavegacionPrincipalTest {
    @get:Rule
    val compose = createComposeRule()

    private val tagBarra = "barra-lateral"
    private val tagOrdenes = "item-ordenes"
    private val tagPagos = "item-pagos"
    private val tagAviso = "aviso-sin-conexion"
    private val tagPantallaPagos = "pantalla-pagos"
    private val textoDelAviso = "Sin conexión. Lo que ves puede no estar al día."
    private val pagosTitulo = "No hay mesas ocupadas"
    private val pagosLinea = "Cuando un comensal ocupe una mesa, aparece acá."

    private var seccion by mutableStateOf(Seccion.ORDENES)
    private var sinConexion by mutableStateOf(false)
    private var estado by mutableStateOf<EstadoSalon>(EstadoSalon.Cargando)
    private var pestana by mutableStateOf(Pestana.PENDIENTES)
    private val secciones = mutableListOf<Seccion>()

    private val conMesas = EstadoSalon.ConMesas(
        listOf(
            mesa(
                1,
                confirmado(601, item(7001, 2, "Limonada", "Bebidas")),
                enCocina(602, item(7002, 1, "Milanesa napolitana", "Principales"))
            )
        )
    )

    /** La navegación con "Órdenes" o "Pagos" adentro, según [seccion]; elegir una la cambia. */
    private fun mostrar() {
        compose.setContent {
            TabbieTheme {
                NavegacionPrincipal(
                    seccion = seccion,
                    sinConexion = sinConexion,
                    alElegirSeccion = {
                        secciones += it
                        seccion = it
                    }
                ) { Contenido() }
            }
        }
    }

    @Composable
    private fun Contenido() {
        when (seccion) {
            Seccion.ORDENES -> PantallaOrdenes(
                estado = estado,
                pestana = pestana,
                alElegirPestana = { pestana = it },
                alVolverACargar = {}
            )

            Seccion.PAGOS -> PantallaPagos(
                estado = EstadoPagos.SinMesas,
                alVolverACargar = {},
                alConfirmar = {},
                alEliminar = {}
            )
        }
    }

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun limites(nodo: SemanticsNodeInteraction): DpRect = nodo.getUnclippedBoundsInRoot()

    private fun limites(tag: String): DpRect =
        limites(compose.onNodeWithTag(tag, useUnmergedTree = true))

    private fun estaElegido(tag: String) {
        compose.onNode(
            hasTestTag(tag) and (isSelected() or hasAnyDescendant(isSelected())),
            useUnmergedTree = true
        ).assertExists()
    }

    private fun noEstaElegido(tag: String) {
        compose.onNode(
            hasTestTag(tag) and (isNotSelected() or hasAnyDescendant(isNotSelected())),
            useUnmergedTree = true
        ).assertExists()
    }

    /** La barra a la vista, a la izquierda y de alto completo, con sus dos ítems y sus rótulos. */
    private fun laBarraSeVe() {
        val raiz = compose.onRoot().getUnclippedBoundsInRoot()
        val barra = limites(compose.onNodeWithTag(tagBarra).assertIsDisplayed())
        assertEquals("La barra no está a la izquierda", 0f, barra.left.value, 0.5f)
        assertEquals("La barra no empieza arriba", raiz.top.value, barra.top.value, 0.5f)
        assertEquals("La barra no llega abajo", raiz.bottom.value, barra.bottom.value, 0.5f)
        listOf(tagOrdenes to "Órdenes", tagPagos to "Pagos").forEach { (tag, rotulo) ->
            compose.onNode(hasTestTag(tag) and dentroDe(tagBarra), useUnmergedTree = true)
                .assertIsDisplayed()
            compose.onNode(
                hasText(rotulo) and (hasTestTag(tag) or dentroDe(tag)),
                useUnmergedTree = true
            ).assertIsDisplayed()
        }
    }

    // ---------- HU-02.c1 ----------

    @Test
    fun `HU-02_c1 · la barra muestra Órdenes, activa, y Pagos, y tocar Pagos lo pide una vez`() {
        mostrar()

        laBarraSeVe()
        estaElegido(tagOrdenes)
        noEstaElegido(tagPagos)
        // El contenido va a la derecha de la barra.
        val contenido = limites(compose.onNodeWithText("Cargando mesas…").assertIsDisplayed())
        assertTrue("El contenido no está a la derecha", contenido.left >= limites(tagBarra).right)

        compose.onNodeWithTag(tagPagos).performClick()
        compose.waitForIdle()

        assertEquals(listOf(Seccion.PAGOS), secciones)
    }

    @Test
    fun `HU-02_c1 · en Pagos se ve su pantalla y la barra, y Órdenes vuelve igual`() {
        estado = conMesas
        mostrar()
        compose.onNodeWithText("Ingresadas").performClick()
        compose.waitForIdle()
        assertEquals(Pestana.INGRESADAS, pestana)

        compose.onNodeWithTag(tagPagos).performClick()
        compose.waitForIdle()

        laBarraSeVe()
        estaElegido(tagPagos)
        noEstaElegido(tagOrdenes)
        compose.onNodeWithTag(tagPantallaPagos).assertIsDisplayed()
        compose.onNodeWithText(pagosTitulo).assertIsDisplayed()
        compose.onNodeWithText(pagosLinea).assertIsDisplayed()
        compose.onNodeWithTag("pestana-pendientes").assertDoesNotExist()
        compose.onNodeWithTag("mesa-1").assertDoesNotExist()

        compose.onNodeWithTag(tagOrdenes).performClick()
        compose.waitForIdle()

        assertEquals(listOf(Seccion.PAGOS, Seccion.ORDENES), secciones)
        estaElegido(tagOrdenes)
        noEstaElegido(tagPagos)
        compose.onNodeWithTag(tagPantallaPagos).assertDoesNotExist()
        compose.onNode(
            hasTestTag("pestana-ingresadas") and (isSelected() or hasAnyDescendant(isSelected())),
            useUnmergedTree = true
        ).assertExists()
        compose.onNode(
            hasText("1 × Milanesa napolitana") and dentroDe("mesa-1"),
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    /** Lo más que se espera a que la pantalla reciba el estado del SalonViewModel. */
    private val esperaMs = 5_000L

    private fun enLaMesa1(texto: String) =
        compose.onNode(hasText(texto) and dentroDe("mesa-1"), useUnmergedTree = true)

    private fun hayEnLaMesa1(texto: String): Boolean = compose
        .onAllNodes(hasText(texto) and dentroDe("mesa-1"), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .isNotEmpty()

    @Test
    fun `HU-02_c1 · con el ViewModel real, Órdenes vuelve de Pagos en la pestaña en que estaba`() {
        // Los ViewModels se crean fuera de la composición, como los da la actividad: la pestaña
        // vive en el SalonViewModel, no en el test. Si "Órdenes" la guardara en su composición, la
        // perdería al salir a "Pagos" y volvería en "Pendientes".
        val repositorio = mockk<RepositorioDeSalon>()
        every { repositorio.estado } returns MutableStateFlow<EstadoSalon>(conMesas)
        val monitor = mockk<MonitorDeConexion>()
        every { monitor.estado } returns MutableStateFlow(Conexion.CON_CONEXION)
        val salon = SalonViewModel(repositorio)
        val navegacion = NavegacionViewModel(monitor)
        // Change tk-12-mandar-a-cocina (TK-12): "Órdenes" recibe también el ViewModel de "Mandar a
        // cocina". La actividad del test no tiene Hilt, así que va real, sin envíos ni avisos.
        val reglas = mockk<ReglasDeAcciones>()
        every { reglas.estados } returns MutableStateFlow(emptyMap())
        every { reglas.avisosEnTarjeta } returns MutableStateFlow(emptyMap())
        every { reglas.avisoAlPie } returns MutableStateFlow(null)
        val cocina = MandarACocinaViewModel(reglas, mockk<MandarACocina>())
        val cobros = mockk<RepositorioDeCobros>()
        every { cobros.estado } returns MutableStateFlow(EstadoDeCobros())
        val indicador = IndicadorDePagosViewModel(repositorio, cobros)
        compose.setContent {
            TabbieTheme {
                NavegacionConectada(
                    viewModel = navegacion,
                    indicador = indicador,
                    ordenes = { OrdenesConectada(viewModel = salon, cocina = cocina) },
                    pagos = {
                        PantallaPagos(
                            estado = EstadoPagos.SinMesas,
                            alVolverACargar = {},
                            alConfirmar = {},
                            alEliminar = {}
                        )
                    }
                )
            }
        }

        // Abre en "Órdenes", en "Pendientes", con la Limonada de la mesa 1.
        compose.waitUntil("se ve la Limonada en mesa-1", esperaMs) {
            hayEnLaMesa1("2 × Limonada")
        }
        estaElegido(tagOrdenes)
        estaElegido("pestana-pendientes")
        enLaMesa1("2 × Limonada").assertIsDisplayed()

        compose.onNodeWithTag("pestana-ingresadas").performClick()
        compose.waitForIdle()
        estaElegido("pestana-ingresadas")
        enLaMesa1("1 × Milanesa napolitana").assertIsDisplayed()

        compose.onNodeWithTag(tagPagos).performClick()
        compose.waitForIdle()
        estaElegido(tagPagos)
        compose.onNodeWithTag(tagPantallaPagos).assertIsDisplayed()
        compose.onNodeWithTag("pestana-ingresadas").assertDoesNotExist()

        compose.onNodeWithTag(tagOrdenes).performClick()
        compose.waitForIdle()

        estaElegido(tagOrdenes)
        compose.onNodeWithTag(tagPantallaPagos).assertDoesNotExist()
        estaElegido("pestana-ingresadas")
        noEstaElegido("pestana-pendientes")
        enLaMesa1("1 × Milanesa napolitana").assertIsDisplayed()
        compose.onAllNodes(hasText("Limonada", substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    // ---------- HU-02.h6 ----------

    /** Cada contenido, con lo que marca su borde de arriba y lo que tiene que verse. */
    private class Caso(
        val nombre: String,
        val seccion: Seccion,
        val estado: EstadoSalon,
        val arriba: String,
        val aLaVista: String
    )

    private val casos = listOf(
        Caso(
            "carga",
            Seccion.ORDENES,
            EstadoSalon.Cargando,
            "pestana-pendientes",
            "pestana-pendientes"
        ),
        Caso("con mesas", Seccion.ORDENES, conMesas, "pestana-pendientes", "mesa-1"),
        Caso("Pagos", Seccion.PAGOS, EstadoSalon.Cargando, tagPantallaPagos, tagPantallaPagos)
    )

    private fun ponerCaso(caso: Caso) {
        seccion = caso.seccion
        estado = caso.estado
        compose.waitForIdle()
    }

    @Test
    fun `HU-02_h6 · sin conexión, el aviso va arriba y a la derecha de la barra, en cada caso`() {
        sinConexion = true
        mostrar()
        val raiz = compose.onRoot().getUnclippedBoundsInRoot()

        casos.forEach { caso ->
            ponerCaso(caso)

            laBarraSeVe()
            val aviso = limites(compose.onNodeWithTag(tagAviso).assertIsDisplayed())
            compose.onNode(
                hasText(textoDelAviso) and (hasTestTag(tagAviso) or dentroDe(tagAviso)),
                useUnmergedTree = true
            ).assertIsDisplayed()
            compose.onNodeWithTag(caso.aLaVista, useUnmergedTree = true).assertIsDisplayed()
            val contenido = limites(caso.arriba)
            val barra = limites(tagBarra)
            val donde = "con ${caso.nombre}"
            assertTrue("El aviso tapa la barra $donde", aviso.left >= barra.right - 0.5.dp)
            assertEquals("El aviso no está arriba $donde", raiz.top.value, aviso.top.value, 0.5f)
            assertTrue(
                "El aviso no está sobre el contenido $donde",
                aviso.bottom <= contenido.top + 0.5.dp
            )
            assertEquals(
                "El aviso no llega a la derecha $donde",
                raiz.right.value,
                aviso.right.value,
                0.5f
            )
        }
    }

    @Test
    fun `HU-02_h6 · con conexión, el aviso no está en ningún caso`() {
        mostrar()

        casos.forEach { caso ->
            ponerCaso(caso)

            // Control positivo: el contenido está dibujado.
            compose.onNodeWithTag(caso.aLaVista, useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithTag(tagAviso).assertDoesNotExist()
            compose.onNodeWithText(textoDelAviso).assertDoesNotExist()
        }

        // Control positivo: la misma navegación, sin conexión, sí muestra el aviso.
        sinConexion = true
        compose.waitForIdle()
        compose.onNodeWithTag(tagAviso).assertIsDisplayed()
        compose.onNodeWithText(textoDelAviso).assertIsDisplayed()
    }
}
