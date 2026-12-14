// Change tk-15-confirmar-o-eliminar (TK-15), tarea 3.1 · "N comensales" en la cabecera de cada
// tarjeta de "Pagos" (DP-191; el conteo, DP-196: todos los usuarios de la sesión, que el Salón ya
// lee en MesaActiva.comensales.cantidad). Maquetas P-04 a P-12 de docs/design/pagos/.
// Cubre:
// - estadoDePagos, por PagosViewModel con el Salón y Cobros en MockK: MesaDePagos.comensales lleva
//   la cantidad del Salón, con nombres, sin nombres y con 0 (la regla es la cantidad, no los
//   nombres);
// - la pantalla, con PantallaPagos sin estado: "2 comensales" con 2, "1 comensal" con 1 (borde) y
//   nada con 0 (borde), en comensales-pagos-mesa-<numero>, dentro de pagos-mesa-<numero> y a la
//   derecha de "Mesa N", en su misma fila; sin icono ni nombres (el texto es solo la cantidad);
// - de punta a punta (Salón con nombres → PagosViewModel → PantallaPagos): ningún nombre de los
//   comensales del Salón aparece en "Pagos", y la cantidad sí.
// Dos clases: la del ViewModel, en JUnit con el Dispatcher principal de prueba, y la de pantalla,
// sobre Robolectric.
package com.tabbie.waiter.cobros

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.cobros.SolicitudesDePrueba.solicitud
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.Comensales
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.RepositorioDeSalon
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Una mesa del Salón con [cantidad] usuarios de la sesión y los [nombres] que hay. */
private fun mesaDelSalon(numero: Int, sesion: Int, cantidad: Int, vararg nombres: String) =
    MesaActiva(
        numero = numero,
        sesionDeMesaId = sesion,
        comensales = Comensales(cantidad = cantidad, nombres = nombres.toList())
    )

private const val ANA = "Ana Inventada"
private const val BETO = "Beto Inventado"

/** estadoDePagos, por PagosViewModel: la cantidad del Salón llega a MesaDePagos.comensales. */
@OptIn(ExperimentalCoroutinesApi::class)
class ComensalesEnPagosTest {
    private val despachador = StandardTestDispatcher()
    private val salonEstado = MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)
    private val cobrosEstado = MutableStateFlow(EstadoDeCobros())

    @Before
    fun preparar() {
        Dispatchers.setMain(despachador)
    }

    @After
    fun restaurarMain() {
        Dispatchers.resetMain()
    }

    private fun vista(): PagosViewModel {
        val salon = mockk<RepositorioDeSalon>()
        every { salon.estado } returns salonEstado
        val cobros = mockk<RepositorioDeCobros>()
        every { cobros.estado } returns cobrosEstado
        return PagosViewModel(salon, cobros)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Comensales en Pagos · cada mesa lleva la cantidad del Salón, con nombres, sin nombres y con 0`() =
        runTest {
            val gonzalo = solicitud("sol-gonzalo", 1, 11, userId = "12", nombre = "Gonzalo")
            val vista = vista()
            salonEstado.value = EstadoSalon.ConMesas(
                listOf(
                    mesaDelSalon(1, 11, 2, ANA, BETO),
                    mesaDelSalon(2, 12, 3),
                    mesaDelSalon(3, 13, 0)
                )
            )
            cobrosEstado.value = EstadoDeCobros(solicitudes = listOf(gonzalo))
            runCurrent()

            assertEquals(
                EstadoPagos.ConMesas(
                    listOf(
                        MesaDePagos(1, 11, listOf(gonzalo), comensales = 2),
                        MesaDePagos(2, 12, emptyList(), comensales = 3),
                        MesaDePagos(3, 13, emptyList(), comensales = 0)
                    )
                ),
                vista.estado.value
            )
        }

    @Test
    fun `Comensales en Pagos · la cantidad es la del Salón aunque tenga menos nombres`() = runTest {
        val vista = vista()
        salonEstado.value = EstadoSalon.ConMesas(listOf(mesaDelSalon(1, 11, 4, ANA)))
        cobrosEstado.value = EstadoDeCobros(solicitudes = emptyList())
        runCurrent()

        assertEquals(
            EstadoPagos.ConMesas(listOf(MesaDePagos(1, 11, emptyList(), comensales = 4))),
            vista.estado.value
        )
    }
}

/** La cabecera de cada tarjeta de "Pagos": Compose UI test sobre Robolectric, a 960 × 600 dp. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class ComensalesEnPantallaDePagosTest {
    @get:Rule
    val compose = createComposeRule()

    private val gonzalo = solicitud("sol-gonzalo", 1, 101, userId = "12", nombre = "Gonzalo")

    private fun mostrar(estado: EstadoPagos) {
        compose.setContent {
            TabbieTheme {
                PantallaPagos(
                    estado = estado,
                    alVolverACargar = {},
                    alConfirmar = {},
                    alEliminar = {}
                )
            }
        }
        compose.waitForIdle()
    }

    private fun tarjeta(numero: Int) = "pagos-mesa-$numero"

    private fun comensales(numero: Int) = "comensales-pagos-mesa-$numero"

    private fun esODentroDe(tag: String) = hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))

    /** Los textos de [tag] y de lo que tiene adentro, en orden de lectura, con un espacio. */
    private fun textoDe(tag: String): String = compose
        .onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and esODentroDe(tag),
            useUnmergedTree = true
        )
        .fetchSemanticsNodes()
        .sortedWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
        .joinToString(" ") { nodo ->
            nodo.config[SemanticsProperties.Text].joinToString("") { it.text }
        }
        .replace(Regex(" +"), " ")
        .trim()

    /** La cantidad está dentro de la tarjeta de su mesa, a la derecha de "Mesa N" y en su fila. */
    private fun enLaCabecera(numero: Int) {
        compose.onNode(
            hasTestTag(comensales(numero)) and hasAnyAncestor(hasTestTag(tarjeta(numero))),
            useUnmergedTree = true
        ).assertIsDisplayed()
        val titulo = compose.onNode(
            hasText("Mesa $numero") and hasAnyAncestor(hasTestTag(tarjeta(numero))),
            useUnmergedTree = true
        ).getUnclippedBoundsInRoot()
        val cantidad = compose.onNode(hasTestTag(comensales(numero)), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue(
            "La cantidad de la mesa $numero no está en la fila de su título",
            cantidad.top < titulo.bottom && titulo.top < cantidad.bottom
        )
        assertTrue(
            "La cantidad de la mesa $numero no está a la derecha de su título",
            cantidad.left >= titulo.right
        )
    }

    private fun noHayComensalesEn(numero: Int) {
        compose.onAllNodes(hasTestTag(comensales(numero)), useUnmergedTree = true)
            .assertCountEquals(0)
        compose.onAllNodes(
            hasText("comensal", substring = true) and esODentroDe(tarjeta(numero)),
            useUnmergedTree = true
        ).assertCountEquals(0)
    }

    @Test
    fun `Comensales en Pagos · con 2 dice 2 comensales en la cabecera de su mesa`() {
        mostrar(EstadoPagos.ConMesas(listOf(MesaDePagos(1, 101, listOf(gonzalo), comensales = 2))))

        enLaCabecera(1)
        assertEquals("2 comensales", textoDe(comensales(1)))
    }

    @Test
    fun `Comensales en Pagos · borde · con 1 dice 1 comensal, y con 0 no se dibuja nada`() {
        mostrar(
            EstadoPagos.ConMesas(
                listOf(
                    MesaDePagos(1, 101, listOf(gonzalo), comensales = 2),
                    MesaDePagos(2, 102, emptyList(), comensales = 1),
                    MesaDePagos(3, 103, emptyList(), comensales = 0)
                )
            )
        )

        enLaCabecera(2)
        assertEquals("1 comensal", textoDe(comensales(2)))
        noHayComensalesEn(3)
        // Control positivo: en la misma pantalla, la mesa con 2 sí lo dice.
        assertEquals("2 comensales", textoDe(comensales(1)))
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Comensales en Pagos · con nombres en el Salón, ningún nombre aparece en Pagos y la cantidad sí`() {
        val salon = mockk<RepositorioDeSalon>()
        every { salon.estado } returns MutableStateFlow<EstadoSalon>(
            EstadoSalon.ConMesas(listOf(mesaDelSalon(1, 101, 2, ANA, BETO)))
        )
        val cobros = mockk<RepositorioDeCobros>()
        every { cobros.estado } returns
            MutableStateFlow(EstadoDeCobros(solicitudes = listOf(gonzalo)))
        val vista = PagosViewModel(salon, cobros)

        compose.setContent {
            TabbieTheme {
                val estado by vista.estado.collectAsState()
                PantallaPagos(
                    estado = estado,
                    alVolverACargar = {},
                    alConfirmar = {},
                    alEliminar = {}
                )
            }
        }
        compose.waitUntil("se ve la cantidad de la mesa 1", 5_000) {
            compose.onAllNodes(hasTestTag(comensales(1)), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        assertEquals("2 comensales", textoDe(comensales(1)))
        val textos = compose
            .onAllNodes(SemanticsMatcher("cualquiera") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { nodo ->
                nodo.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    nodo.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            }
        // Control positivo: el árbol tiene los textos de la pantalla.
        assertTrue("No se leyó el árbol: $textos", textos.any { it.contains("Gonzalo") })
        assertEquals(
            emptyList<String>(),
            textos.filter { it.contains("Ana") || it.contains("Beto") }
        )
    }
}
