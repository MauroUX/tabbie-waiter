// S-008 · Comportamiento de los componentes genéricos, con Compose UI test sobre Robolectric.
// Cubre Boton, BotonDeIcono, CampoDeTexto, CampoDeContrasena, DialogoDeConfirmacion (y
// ParDeDialogo), AvisoSinConexion, EstadoDeCarga, EstadoDeError y EstadoVacio. Cómo se ven lo
// comprueba CapturasTest.
// Change tk-14-pagos-solicitudes (TK-14): suma que el destructivo de texto acepta fondoBase y
// que sin pasarlo se dibuja igual, con su valor por defecto.
package com.tabbie.waiter.comun.ui.componentes

import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class ComponentesTest {
    @get:Rule
    val compose = createComposeRule()

    // Los estados que cambian en medio de un test.
    private var habilitado by mutableStateOf(true)
    private var enCurso by mutableStateOf<String?>(null)
    private var valor by mutableStateOf("")

    private var toques = 0
    private var vueltas = 0
    private var confirmaciones = 0

    private fun mostrar(contenido: @Composable () -> Unit) {
        compose.setContent { TabbieTheme { contenido() } }
    }

    /** El texto como queda dibujado: en una contraseña oculta, los puntos. */
    private fun SemanticsNodeInteraction.textoDibujado(): TextLayoutResult {
        val dibujados = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(dibujados) }
        return dibujados.first()
    }

    // ---------- Boton ----------

    private fun mostrarBoton() = mostrar {
        Boton(
            texto = "Mandar a cocina",
            alTocar = { toques++ },
            habilitado = habilitado,
            enCurso = enCurso
        )
    }

    private fun anchoDelBoton(rotulo: String): Dp =
        compose.onNodeWithText(rotulo).getUnclippedBoundsInRoot().width

    @Test
    fun `Botón · normal · al tocarlo llama a la acción una vez`() {
        mostrarBoton()

        compose.onNodeWithText("Mandar a cocina").assertIsDisplayed().assertIsEnabled()
            .performClick()

        assertEquals(1, toques)
    }

    @Test
    fun `Botón · deshabilitado · al tocarlo no llama a la acción`() {
        habilitado = false
        mostrarBoton()

        compose.onNodeWithText("Mandar a cocina").assertIsDisplayed().assertIsNotEnabled()
            .performClick()
        assertEquals(0, toques)

        // Control positivo: el mismo botón, habilitado, sí llama.
        compose.runOnIdle { habilitado = true }
        compose.onNodeWithText("Mandar a cocina").assertIsEnabled().performClick()
        assertEquals(1, toques)
    }

    @Test
    fun `Botón · en curso · muestra el rótulo en curso y no se puede tocar`() {
        enCurso = "Mandando…"
        mostrarBoton()

        // El rótulo normal no está en el árbol de semántica, ni siquiera sin dibujarse.
        compose.onAllNodesWithText("Mandar a cocina", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Mandando…").assertIsDisplayed().assertIsNotEnabled()
            .performClick()
        assertEquals(0, toques)

        // Control positivo: cuando deja de estar en curso, se puede tocar y llama.
        compose.runOnIdle { enCurso = null }
        compose.onNodeWithText("Mandar a cocina").assertIsEnabled().performClick()
        assertEquals(1, toques)
    }

    @Test
    fun `Botón · en curso con un rótulo más corto · no se angosta`() {
        mostrar {
            Column {
                Boton(texto = "Mandar a cocina", alTocar = {})
                Boton(texto = "Mandar a cocina", alTocar = {}, enCurso = "Mandando…")
            }
        }

        val normal = anchoDelBoton("Mandar a cocina")
        val mandando = anchoDelBoton("Mandando…")

        assertTrue("Normal $normal, en curso $mandando", mandando >= normal - 0.5.dp)
    }

    @Test
    fun `Botón · en curso con un rótulo más largo · no se angosta y el rótulo entra entero`() {
        mostrar {
            Column {
                Boton(
                    texto = "Eliminar",
                    alTocar = {},
                    variante = VarianteDeBoton.DestructivoDeTexto,
                    icono = R.drawable.ic_delete
                )
                Boton(
                    texto = "Eliminar",
                    alTocar = {},
                    variante = VarianteDeBoton.DestructivoDeTexto,
                    enCurso = "Eliminando…",
                    icono = R.drawable.ic_delete
                )
            }
        }

        val normal = anchoDelBoton("Eliminar")
        val eliminando = anchoDelBoton("Eliminando…")
        val rotulo = compose.onNodeWithText("Eliminando…", useUnmergedTree = true).textoDibujado()

        assertTrue("Normal $normal, en curso $eliminando", eliminando >= normal - 0.5.dp)
        assertEquals("Renglones del rótulo", 1, rotulo.lineCount)
        assertFalse("El rótulo se corta", rotulo.hasVisualOverflow)
    }

    @Test
    fun `Botón · mide 48 dp de alto en todas las variantes, también en curso`() {
        mostrar {
            Column {
                VarianteDeBoton.entries.forEach {
                    Boton(texto = it.name, alTocar = {}, variante = it)
                    Boton(
                        texto = it.name,
                        alTocar = {},
                        variante = it,
                        enCurso = "${it.name} en curso"
                    )
                }
            }
        }

        VarianteDeBoton.entries.forEach {
            compose.onNodeWithText(it.name).assertHeightIsEqualTo(48.dp)
            compose.onNodeWithText("${it.name} en curso").assertHeightIsEqualTo(48.dp)
        }
    }

    // TK-14: fondoBase tiene su valor por defecto, así que el destructivo de texto se dibuja y
    // responde igual sin pasarlo que pasándolo.
    @Test
    fun `Botón · el destructivo de texto se dibuja sin pasar fondoBase y también pasándolo`() {
        var toquesSinFondo = 0
        var toquesConFondo = 0
        mostrar {
            Column {
                Boton(
                    texto = "Eliminar",
                    alTocar = { toquesSinFondo++ },
                    variante = VarianteDeBoton.DestructivoDeTexto
                )
                Boton(
                    texto = "Eliminar sobre agrupada",
                    alTocar = { toquesConFondo++ },
                    variante = VarianteDeBoton.DestructivoDeTexto,
                    fondoBase = Colores.superficieAgrupada
                )
            }
        }

        compose.onNodeWithText("Eliminar").assertIsDisplayed().assertIsEnabled().performClick()
        compose
            .onNodeWithText("Eliminar sobre agrupada")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()

        assertEquals(1, toquesSinFondo)
        assertEquals(1, toquesConFondo)
    }

    // ---------- BotonDeIcono ----------

    private fun mostrarBotonDeIcono() = mostrar {
        BotonDeIcono(
            icono = R.drawable.ic_visibility,
            descripcion = "Mostrar contraseña",
            alTocar = { toques++ },
            habilitado = habilitado
        )
    }

    @Test
    fun `Botón de icono · mide 48 × 48 dp, dice su acción y al tocarlo llama una vez`() {
        mostrarBotonDeIcono()

        compose.onNodeWithContentDescription("Mostrar contraseña")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertWidthIsEqualTo(48.dp)
            .assertHeightIsEqualTo(48.dp)
            .performClick()

        assertEquals(1, toques)
    }

    @Test
    fun `Botón de icono · deshabilitado · al tocarlo no llama`() {
        habilitado = false
        mostrarBotonDeIcono()

        val boton = compose.onNodeWithContentDescription("Mostrar contraseña")
        boton.assertIsDisplayed().assertIsNotEnabled().performClick()
        assertEquals(0, toques)

        // Control positivo: el mismo botón, habilitado, sí llama.
        compose.runOnIdle { habilitado = true }
        boton.assertIsEnabled().performClick()
        assertEquals(1, toques)
    }

    // ---------- CampoDeTexto ----------

    private val ayuda = "Saldo pendiente: $ 1.300,00"
    private val error = "El máximo es $ 100,00."

    /** El único campo donde se puede escribir. */
    private fun campo() = compose.onNode(hasSetTextAction())

    private fun mostrarCampo(ayuda: String? = null, error: String? = null) = mostrar {
        CampoDeTexto(
            valor = valor,
            alCambiar = { valor = it },
            rotulo = "Email",
            ayuda = ayuda,
            error = error,
            habilitado = habilitado
        )
    }

    @Test
    fun `Campo de texto · muestra su rótulo, y escribir avisa el texto nuevo`() {
        mostrarCampo()

        compose.onNodeWithText("Email").assertIsDisplayed()
        campo().performTextInput("lucia@example.com")
        compose.waitForIdle()

        assertEquals("lucia@example.com", valor)
        compose.onNodeWithText("lucia@example.com").assertIsDisplayed()
    }

    @Test
    fun `Campo de texto · sin error · muestra la ayuda`() {
        mostrarCampo(ayuda = ayuda)

        compose.onNodeWithText(ayuda).assertIsDisplayed()
        compose.onNodeWithText(error).assertDoesNotExist()
    }

    @Test
    fun `Campo de texto · con error · muestra el error en lugar de la ayuda`() {
        mostrarCampo(ayuda = ayuda, error = error)

        compose.onNodeWithText(error).assertIsDisplayed()
        compose.onNodeWithText(ayuda).assertDoesNotExist()
    }

    @Test
    fun `Campo de texto · deshabilitado · no acepta texto`() {
        habilitado = false
        valor = "lucia@example.com"
        mostrarCampo()

        val deshabilitado = compose.onNodeWithText("lucia@example.com")
        deshabilitado.assertIsDisplayed().assertIsNotEnabled()
        // Escribir en un campo deshabilitado puede dar un error: lo que importa es que no cambie.
        runCatching { deshabilitado.performTextInput("x") }
        compose.waitForIdle()
        assertEquals("lucia@example.com", valor)

        // Control positivo: el mismo campo, habilitado, sí acepta texto.
        compose.runOnIdle { habilitado = true }
        campo().performTextInput("x")
        compose.waitForIdle()
        assertEquals("Quedó $valor", "lucia@example.com".length + 1, valor.length)
    }

    // ---------- CampoDeContrasena ----------

    @Test
    fun `Campo de contraseña · oculta al inicio, y el botón la muestra y la vuelve a ocultar`() {
        valor = "salon-turno-24"
        mostrar {
            CampoDeContrasena(valor = valor, alCambiar = { valor = it }, rotulo = "Contraseña")
        }
        val puntos = "•".repeat(valor.length)

        compose.onNodeWithText("Contraseña").assertIsDisplayed()
        assertEquals(puntos, campo().textoDibujado().layoutInput.text.text)
        compose.onNodeWithContentDescription("Ocultar contraseña").assertDoesNotExist()

        compose.onNodeWithContentDescription("Mostrar contraseña").performClick()
        compose.waitForIdle()
        assertEquals("salon-turno-24", campo().textoDibujado().layoutInput.text.text)
        compose.onNodeWithContentDescription("Mostrar contraseña").assertDoesNotExist()

        compose.onNodeWithContentDescription("Ocultar contraseña").performClick()
        compose.waitForIdle()
        assertEquals(puntos, campo().textoDibujado().layoutInput.text.text)
        compose.onNodeWithContentDescription("Mostrar contraseña").assertIsDisplayed()
    }

    // ---------- DialogoDeConfirmacion ----------

    private val titulo = "¿Confirmar el pago de la mesa 1?"

    private fun mostrarDialogo() = mostrar {
        DialogoDeConfirmacion(
            titulo = titulo,
            accion = "Confirmar pago",
            alConfirmar = { confirmaciones++ },
            alVolver = { vueltas++ },
            enCurso = enCurso
        ) {
            ParDeDialogo("Comensal", "Gonzalo")
        }
    }

    /** El velo o la tarjeta. Sin fusionar: pueden estar dentro de algo que se toca. */
    private fun conTag(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)

    /** En la esquina: en el centro del velo está la tarjeta. */
    private fun tocarElVelo() {
        conTag("velo").performTouchInput { click(topLeft) }
        compose.waitForIdle()
    }

    private fun tocarAtras() {
        compose.waitForIdle()
        val dialogo = ShadowDialog.getLatestDialog() as? ComponentDialog
        checkNotNull(dialogo) { "No hay ningún diálogo abierto." }
        compose.runOnUiThread { dialogo.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun volvioYConfirmo(volvio: Int, confirmo: Int) {
        assertEquals("Llamadas a alVolver", volvio, vueltas)
        assertEquals("Llamadas a alConfirmar", confirmo, confirmaciones)
    }

    @Test
    fun `Diálogo · muestra el título, el contenido y los dos botones`() {
        mostrarDialogo()

        compose.onNodeWithText(titulo).assertIsDisplayed()
        compose.onNodeWithText("Comensal").assertIsDisplayed()
        compose.onNodeWithText("Gonzalo").assertIsDisplayed()
        compose.onNodeWithText("Volver").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Confirmar pago").assertIsDisplayed().assertIsEnabled()
        volvioYConfirmo(volvio = 0, confirmo = 0)
    }

    @Test
    fun `Diálogo · la acción confirma una vez, sin volver`() {
        mostrarDialogo()

        compose.onNodeWithText("Confirmar pago").performClick()

        volvioYConfirmo(volvio = 0, confirmo = 1)
    }

    @Test
    fun `Diálogo · Volver vuelve una vez, sin confirmar`() {
        mostrarDialogo()

        compose.onNodeWithText("Volver").performClick()

        volvioYConfirmo(volvio = 1, confirmo = 0)
    }

    @Test
    fun `Diálogo · Atrás equivale a Volver`() {
        mostrarDialogo()

        tocarAtras()

        volvioYConfirmo(volvio = 1, confirmo = 0)
    }

    @Test
    fun `Diálogo · tocar el velo equivale a Volver`() {
        mostrarDialogo()

        tocarElVelo()

        volvioYConfirmo(volvio = 1, confirmo = 0)
    }

    @Test
    fun `Diálogo · tocar la tarjeta no lo cierra`() {
        mostrarDialogo()

        // En el relleno de arriba, donde no hay nada que tocar.
        conTag("dialogo").performTouchInput { click(percentOffset(0.5f, 0.04f)) }
        compose.waitForIdle()
        volvioYConfirmo(volvio = 0, confirmo = 0)
        compose.onNodeWithText(titulo).assertIsDisplayed()

        // Control positivo: el velo sí lo cierra.
        tocarElVelo()
        volvioYConfirmo(volvio = 1, confirmo = 0)
    }

    @Test
    fun `Diálogo · en curso · ni los botones, ni el velo, ni Atrás hacen nada`() {
        enCurso = "Confirmando…"
        mostrarDialogo()

        compose.onNodeWithText("Confirmar pago").assertDoesNotExist()
        compose.onNodeWithText("Confirmando…").assertIsDisplayed().assertIsNotEnabled()
            .performClick()
        compose.onNodeWithText("Volver").assertIsDisplayed().assertIsNotEnabled().performClick()
        tocarElVelo()
        tocarAtras()

        volvioYConfirmo(volvio = 0, confirmo = 0)
        compose.onNodeWithText(titulo).assertIsDisplayed()

        // Control positivo: cuando termina, las cuatro vuelven a andar.
        compose.runOnIdle { enCurso = null }
        compose.onNodeWithText("Confirmar pago").performClick()
        volvioYConfirmo(volvio = 0, confirmo = 1)
        compose.onNodeWithText("Volver").performClick()
        tocarElVelo()
        tocarAtras()
        volvioYConfirmo(volvio = 3, confirmo = 1)
    }

    // ---------- AvisoSinConexion ----------

    @Test
    fun `Aviso sin conexión · muestra su texto y se anuncia solo`() {
        val texto = "Sin conexión. Lo que ves puede no estar al día."
        mostrar { AvisoSinConexion() }

        compose.onNodeWithText(texto).assertIsDisplayed()
        // La región viva es la del texto o la de la franja que lo contiene.
        val regionViva =
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        val conElTexto = hasText(texto) or hasAnyDescendant(hasText(texto))
        compose.onNode(regionViva and conElTexto, useUnmergedTree = true).assertExists()
    }

    // ---------- Estados de pantalla ----------

    @Test
    fun `Estado de carga · muestra su texto`() {
        mostrar { EstadoDeCarga("Cargando mesas…") }

        compose.onNodeWithText("Cargando mesas…").assertIsDisplayed()
    }

    @Test
    fun `Estado de error · dice qué falló y ofrece volver a cargar`() {
        mostrar {
            EstadoDeError(
                titulo = "No se pudieron cargar las mesas",
                linea = "La app vuelve a consultar sola en unos segundos.",
                alVolverACargar = { toques++ }
            )
        }

        compose.onNodeWithText("No se pudieron cargar las mesas").assertIsDisplayed()
        compose.onNodeWithText("La app vuelve a consultar sola en unos segundos.")
            .assertIsDisplayed()
        compose.onNodeWithText("Volver a cargar").assertIsDisplayed().performClick()

        assertEquals(1, toques)
    }

    @Test
    fun `Estado vacío · muestra sus textos y no tiene ningún botón`() {
        mostrar {
            EstadoVacio(
                icono = R.drawable.ic_receipt_long,
                titulo = "No hay mesas ocupadas",
                linea = "Cuando un comensal ocupe una mesa, aparece acá."
            )
        }

        compose.onNodeWithText("No hay mesas ocupadas").assertIsDisplayed()
        compose.onNodeWithText("Cuando un comensal ocupe una mesa, aparece acá.")
            .assertIsDisplayed()
        compose.onAllNodes(hasClickAction()).assertCountEquals(0)
    }
}
