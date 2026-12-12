// Change tk-09-ordenes (TK-09) · Comportamiento de los componentes nuevos de "Órdenes" (design D8),
// con Compose UI test sobre Robolectric: BarraLateral e ItemDeBarraLateral, FranjaDePestanas y
// Pestana, TarjetaDeMesa, SeccionDePedidos, BloqueDeCategoria y FilaDePedido. Cómo se ven lo
// comprueba CapturasTest con sus @Preview.
// Cubre: la barra de 80 dp con sus ítems; el ítem y la pestaña activos exponen selected, con el rol
// de pestaña, y al tocarlos llaman una vez; la tarjeta con "Mesa N" y su cuerpo; "Sin pedidos" en
// lugar del contenido; y el borde de las opciones de una fila: sin opciones (nulas o vacías) no hay
// línea debajo, con opciones sí.
// Correcciones de la revisión adversarial (PR #29, design D3): el borde de la cantidad de una fila:
// sin cantidad (la de un pedido sin ítems) se ve solo el nombre, sin "N ×"; con cantidad, "N × nombre".
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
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
class ComponentesDeOrdenesTest {
    @get:Rule
    val compose = createComposeRule()

    private val toques = mutableListOf<String>()
    private val esPestana = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun mostrar(contenido: @Composable () -> Unit) {
        compose.setContent { TabbieTheme { contenido() } }
    }

    /** Los nodos con texto que son [tag] o están dentro, en el árbol sin fusionar. */
    private fun textosDentroDe(tag: String) = compose.onAllNodes(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and
            (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))),
        useUnmergedTree = true
    )

    // ---------- BarraLateral e ItemDeBarraLateral ----------

    private fun mostrarBarra() = mostrar {
        BarraLateral(Modifier.testTag("barra").height(400.dp)) {
            ItemDeBarraLateral(
                icono = R.drawable.ic_receipt_long,
                rotulo = "Órdenes",
                activo = true,
                alTocar = { toques += "Órdenes" }
            )
            ItemDeBarraLateral(
                icono = R.drawable.ic_payments,
                rotulo = "Pagos",
                activo = false,
                alTocar = { toques += "Pagos" }
            )
        }
    }

    @Test
    fun `Barra lateral · mide 80 dp de ancho y muestra sus ítems`() {
        mostrarBarra()

        compose.onNodeWithTag("barra").assertIsDisplayed().assertWidthIsEqualTo(80.dp)
        compose.onNodeWithText("Órdenes").assertIsDisplayed()
        compose.onNodeWithText("Pagos").assertIsDisplayed()
    }

    @Test
    fun `Ítem de barra lateral · el activo expone selected y el otro no, con rol de pestaña`() {
        mostrarBarra()

        compose.onNodeWithText("Órdenes").assertIsSelected()
        compose.onNodeWithText("Pagos").assertIsNotSelected()
        compose.onNode(hasText("Órdenes") and esPestana).assertExists()
        compose.onNode(hasText("Pagos") and esPestana).assertExists()
    }

    @Test
    fun `Ítem de barra lateral · al tocarlo llama a su acción una vez`() {
        mostrarBarra()

        compose.onNodeWithText("Pagos").performClick()

        assertEquals(listOf("Pagos"), toques)
    }

    // ---------- FranjaDePestanas y Pestana ----------

    private fun mostrarPestanas() = mostrar {
        FranjaDePestanas {
            Pestana(texto = "Pendientes", activa = true, alTocar = { toques += "Pendientes" })
            Pestana(texto = "Ingresadas", activa = false, alTocar = { toques += "Ingresadas" })
        }
    }

    @Test
    fun `Pestaña · la activa expone selected y la otra no, con rol de pestaña`() {
        mostrarPestanas()

        compose.onNodeWithText("Pendientes").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Ingresadas").assertIsDisplayed().assertIsNotSelected()
        compose.onNode(hasText("Pendientes") and esPestana).assertExists()
        compose.onNode(hasText("Ingresadas") and esPestana).assertExists()
    }

    @Test
    fun `Pestaña · al tocarla llama a su acción una vez`() {
        mostrarPestanas()

        compose.onNodeWithText("Ingresadas").performClick()

        assertEquals(listOf("Ingresadas"), toques)
    }

    // ---------- TarjetaDeMesa, SeccionDePedidos y BloqueDeCategoria ----------

    @Test
    fun `Tarjeta de mesa · muestra Mesa N, la sección de pedidos y sus bloques`() {
        mostrar {
            TarjetaDeMesa(numero = 4, modifier = Modifier.testTag("tarjeta")) {
                SeccionDePedidos(sinPedidos = false) {
                    BloqueDeCategoria("Principales") {
                        FilaDePedido(cantidad = 1, nombre = "Pollo al verdeo", opciones = null)
                    }
                }
            }
        }

        listOf("Mesa 4", "Pedidos", "Principales", "1 × Pollo al verdeo").forEach {
            compose.onNode(
                hasText(it) and hasAnyAncestor(hasTestTag("tarjeta")),
                useUnmergedTree = true
            ).assertIsDisplayed()
        }
        compose.onNodeWithText("Sin pedidos", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `Sección de pedidos · sin pedidos muestra Sin pedidos en lugar del contenido`() {
        mostrar {
            SeccionDePedidos(sinPedidos = true) {
                FilaDePedido(cantidad = 2, nombre = "Limonada", opciones = null)
            }
        }

        compose.onNodeWithText("Pedidos", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Sin pedidos", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("2 × Limonada", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `Sección de pedidos · con pedidos muestra el contenido y no Sin pedidos`() {
        mostrar {
            SeccionDePedidos(sinPedidos = false) {
                FilaDePedido(cantidad = 2, nombre = "Limonada", opciones = null)
            }
        }

        compose.onNodeWithText("Pedidos", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("2 × Limonada", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Sin pedidos", useUnmergedTree = true).assertDoesNotExist()
    }

    // ---------- FilaDePedido ----------

    @Test
    fun `Borde de opciones · con opciones, la fila dice cantidad y nombre y debajo las opciones`() {
        mostrar {
            FilaDePedido(
                cantidad = 1,
                nombre = "Milanesa napolitana",
                opciones = "Con papas fritas · Sin jamón",
                modifier = Modifier.testTag("fila")
            )
        }

        val nombre = compose.onNodeWithText("1 × Milanesa napolitana", useUnmergedTree = true)
            .assertIsDisplayed()
        val opciones = compose.onNodeWithText(
            "Con papas fritas · Sin jamón",
            useUnmergedTree = true
        )
            .assertIsDisplayed()
        assertTrue(
            "Las opciones no van debajo",
            opciones.getUnclippedBoundsInRoot().top >= nombre.getUnclippedBoundsInRoot().bottom
        )
        textosDentroDe("fila").assertCountEquals(2)
    }

    @Test
    fun `Borde de opciones · sin opciones, nulas o vacías, no hay línea debajo`() {
        mostrar {
            Column {
                FilaDePedido(
                    cantidad = 2,
                    nombre = "Limonada",
                    opciones = null,
                    modifier = Modifier.testTag("fila-nula")
                )
                FilaDePedido(
                    cantidad = 1,
                    nombre = "Pollo al verdeo",
                    opciones = "",
                    modifier = Modifier.testTag("fila-vacia")
                )
            }
        }

        compose.onNodeWithText("2 × Limonada", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("1 × Pollo al verdeo", useUnmergedTree = true).assertIsDisplayed()
        textosDentroDe("fila-nula").assertCountEquals(1)
        textosDentroDe("fila-vacia").assertCountEquals(1)
    }

    @Test
    fun `Borde de cantidad · sin cantidad, la fila muestra solo el nombre, sin ×`() {
        mostrar {
            Column {
                FilaDePedido(
                    cantidad = null,
                    nombre = "Pedido sin detalle",
                    opciones = null,
                    modifier = Modifier.testTag("fila-sin-cantidad")
                )
                FilaDePedido(
                    cantidad = 2,
                    nombre = "Limonada",
                    opciones = null,
                    modifier = Modifier.testTag("fila-con-cantidad")
                )
            }
        }

        compose.onNodeWithText("Pedido sin detalle", useUnmergedTree = true).assertIsDisplayed()
        textosDentroDe("fila-sin-cantidad").assertCountEquals(1)
        val enLaFila =
            hasTestTag("fila-sin-cantidad") or hasAnyAncestor(hasTestTag("fila-sin-cantidad"))
        compose.onAllNodes(hasText("×", substring = true) and enLaFila, useUnmergedTree = true)
            .assertCountEquals(0)
        // Control: con cantidad, la fila sí dice "N × nombre".
        compose.onNodeWithText("2 × Limonada", useUnmergedTree = true).assertIsDisplayed()
    }
}
