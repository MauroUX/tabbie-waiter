// Change tk-04-app-base (TK-04) · Pantalla de inicio de sesión sin diseño, con Compose UI test
// sobre Robolectric y cada estado puesto directo.
// Change tk-11-inicio-de-sesion (TK-11) · Reescrito sobre la pantalla de design D7 (I-01 a
// I-06): el EstadoInicioDeSesion sellado de TK-04 desaparece y la pantalla recibe el
// FormularioDeInicio y una acción por campo y por "Entrar"; los textos pasan a los de la guía
// (sección 6.3, en tú). Se conserva lo que probaba TK-04: escribir y tocar "Entrar" llama una
// vez, y mientras envía el botón no se puede tocar (RNF-6).
// Un test por estado: inicial (I-01), completo (I-02), en curso (I-03), datos incorrectos (I-04),
// sin conexión (I-05, sin aviso-sin-conexion), no es mozo (I-06) y el error genérico. Y escribir en
// campo-email y campo-contrasena, y la acción del teclado en la contraseña, con puedeEntrar y sin.
// I-07 (el teclado) es solo del dispositivo. Vacío no aplica: es un formulario. Cómo se ve cada
// estado lo comprueba CapturasTest con los @Preview de InicioDeSesionPreviews.
package com.tabbie.waiter.sesion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class PantallaInicioDeSesionTest {
    @get:Rule
    val compose = createComposeRule()

    private val email = "lucia@example.com"
    private val contrasena = "x".repeat(10)

    private val porque = "Escribe tu email y tu contraseña para entrar."
    private val datosIncorrectos = "El email o la contraseña no son correctos."
    private val sinConexion = "No hay conexión. Revisa la red y vuelve a intentar."
    private val noEsMozo = "Esta cuenta no tiene acceso. La app es solo para mozos."
    private val error = "No se pudo iniciar sesión. Vuelve a intentar."
    private val avisos = listOf(datosIncorrectos, sinConexion, noEsMozo, error)

    private var formulario by mutableStateOf(FormularioDeInicio())
    private val emails = mutableListOf<String>()
    private val contrasenas = mutableListOf<String>()
    private var entradas = 0

    private fun mostrar(inicial: FormularioDeInicio) {
        formulario = inicial
        compose.setContent {
            TabbieTheme {
                PantallaInicioDeSesion(
                    formulario = formulario,
                    alCambiarEmail = {
                        emails.add(it)
                        formulario = formulario.copy(email = it)
                    },
                    alCambiarContrasena = {
                        contrasenas.add(it)
                        formulario = formulario.copy(contrasena = it)
                    },
                    alEntrar = { entradas++ }
                )
            }
        }
    }

    private fun completo(aviso: AvisoDeInicio? = null, enviando: Boolean = false) =
        FormularioDeInicio(
            email = email,
            contrasena = contrasena,
            enviando = enviando,
            aviso = aviso
        )

    private fun tieneElTexto(texto: String): SemanticsMatcher =
        hasText(texto, substring = true) or hasAnyDescendant(hasText(texto, substring = true))

    /** Lo que se ve siempre: el lado izquierdo, la tarjeta, los campos y el botón. */
    private fun muestraLaTarjeta() {
        compose.onNodeWithTag("inicio-de-sesion").assertExists()
        compose.onNodeWithText("Tabbie Mozo").assertIsDisplayed()
        compose.onNodeWithText("Inicia sesión").assertIsDisplayed()
        compose.onNodeWithText("Usa tu cuenta de mozo.").assertIsDisplayed()
        compose.onNodeWithText("Email").assertIsDisplayed()
        compose.onNodeWithText("Contraseña").assertIsDisplayed()
        compose.onNodeWithTag("campo-email").assertIsDisplayed()
        compose.onNodeWithTag("campo-contrasena").assertIsDisplayed()
        compose.onNodeWithTag("boton-entrar").assertIsDisplayed()
    }

    /** Muestra [aviso] en aviso-inicio y ninguno de los otros; con null, no hay aviso. */
    private fun muestraSoloElAviso(aviso: String?) {
        if (aviso == null) {
            compose.onNodeWithTag("aviso-inicio").assertDoesNotExist()
        } else {
            val conElTexto = hasTestTag("aviso-inicio") and tieneElTexto(aviso)
            compose.onNode(conElTexto, useUnmergedTree = true).assertIsDisplayed()
        }
        avisos.filter { it != aviso }.forEach {
            compose.onNodeWithText(it, substring = true).assertDoesNotExist()
        }
    }

    private fun losCamposTienen(email: String, contrasena: String) {
        compose.onNodeWithTag("campo-email").assert(hasText(email))
        assertEquals(email, formulario.email)
        assertEquals(contrasena, formulario.contrasena)
    }

    /** "Entrar" deshabilitado, con el porqué debajo, y tocarlo no llama. */
    private fun entrarDeshabilitadoConSuPorque() {
        compose.onNodeWithTag("boton-entrar").assertIsNotEnabled().performClick()
        compose.onNodeWithTag("porque-entrar").assertIsDisplayed()
        val conElPorque = hasTestTag("porque-entrar") and tieneElTexto(porque)
        compose.onNode(conElPorque, useUnmergedTree = true).assertExists()
        assertEquals(0, entradas)
    }

    /** "Entrar" disponible, sin el porqué, y tocarlo llama una vez. */
    private fun entrarDisponible() {
        compose.onNodeWithTag("porque-entrar").assertDoesNotExist()
        compose.onNodeWithText(porque).assertDoesNotExist()
        compose.onNodeWithTag("boton-entrar").assertIsEnabled().performClick()
        assertEquals(1, entradas)
    }

    // ---------- I-01 · Inicial ----------

    @Test
    fun `Inicio de sesión · inicial · campos vacíos y Entrar deshabilitado con su porqué`() {
        mostrar(FormularioDeInicio())

        muestraLaTarjeta()
        compose.onNodeWithText("Entrar").assertIsDisplayed()
        muestraSoloElAviso(null)
        entrarDeshabilitadoConSuPorque()
        compose.onNodeWithTag("campo-email").assertIsEnabled()
        compose.onNodeWithTag("campo-contrasena").assertIsEnabled()
    }

    // ---------- I-02 · Completo ----------

    @Test
    fun `HU-01_c1 · completo · Entrar disponible y tocarlo llama una vez`() {
        mostrar(completo())

        muestraLaTarjeta()
        muestraSoloElAviso(null)
        losCamposTienen(email, contrasena)
        entrarDisponible()
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_c1 · escribir en campo-email y campo-contrasena avisa lo escrito y habilita Entrar`() {
        mostrar(FormularioDeInicio())

        compose.onNodeWithTag("campo-email").performTextInput(email)
        compose.onNodeWithTag("campo-contrasena").performTextInput(contrasena)
        compose.waitForIdle()

        assertEquals(email, emails.last())
        assertEquals(contrasena, contrasenas.last())
        compose.onNodeWithTag("campo-email").assert(hasText(email))
        entrarDisponible()
    }

    // ---------- I-03 · En curso ----------

    @Test
    fun `HU-01_c1 · en curso · Entrando y ni el botón ni los campos se pueden tocar`() {
        mostrar(completo(enviando = true))

        muestraLaTarjeta()
        compose.onNodeWithText("Entrando…", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("boton-entrar").assertIsNotEnabled().performClick()
        assertEquals(0, entradas)
        compose.onNodeWithTag("campo-email").assertIsNotEnabled()
        compose.onNodeWithTag("campo-contrasena").assertIsNotEnabled()
        compose.onNodeWithTag("porque-entrar").assertDoesNotExist()
        muestraSoloElAviso(null)
    }

    // ---------- I-04 a I-06 y el error ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_h1 · datos incorrectos · el aviso con los campos como estaban y Entrar disponible`() {
        mostrar(completo(AvisoDeInicio.DATOS_INCORRECTOS))

        muestraLaTarjeta()
        muestraSoloElAviso(datosIncorrectos)
        losCamposTienen(email, contrasena)
        entrarDisponible()
    }

    @Test
    fun `HU-01_h2 · sin conexión · el aviso en el formulario, sin el aviso de la operación`() {
        mostrar(completo(AvisoDeInicio.SIN_CONEXION))

        muestraLaTarjeta()
        muestraSoloElAviso(sinConexion)
        compose.onNodeWithTag("aviso-sin-conexion").assertDoesNotExist()
        losCamposTienen(email, contrasena)
        entrarDisponible()
    }

    @Test
    fun `HU-01_c2 · no es mozo · el aviso de RF-2 con los campos vacíos y Entrar con su porqué`() {
        mostrar(FormularioDeInicio(aviso = AvisoDeInicio.NO_ES_MOZO))

        muestraLaTarjeta()
        muestraSoloElAviso(noEsMozo)
        losCamposTienen("", "")
        entrarDeshabilitadoConSuPorque()
    }

    @Test
    fun `Inicio de sesión · error · el aviso genérico con los campos como estaban`() {
        mostrar(completo(AvisoDeInicio.ERROR))

        muestraLaTarjeta()
        muestraSoloElAviso(error)
        losCamposTienen(email, contrasena)
        entrarDisponible()
    }

    // ---------- La acción del teclado en la contraseña ----------

    @Test
    fun `Teclado · la acción de la contraseña con puedeEntrar llama a Entrar una vez`() {
        mostrar(completo())

        compose.onNodeWithTag("campo-contrasena").performImeAction()
        compose.waitForIdle()

        assertEquals(1, entradas)
    }

    @Test
    fun `Teclado · la acción de la contraseña sin puedeEntrar no llama a Entrar`() {
        mostrar(FormularioDeInicio(email = email))

        // Si el campo no ofrece la acción, performImeAction falla: lo que importa es que no llame.
        runCatching { compose.onNodeWithTag("campo-contrasena").performImeAction() }
        compose.waitForIdle()

        assertEquals(0, entradas)
        // Control positivo: con la contraseña escrita, la misma acción sí llama.
        compose.onNodeWithTag("campo-contrasena").performTextInput(contrasena)
        compose.waitForIdle()
        compose.onNodeWithTag("campo-contrasena").performImeAction()
        compose.waitForIdle()
        assertEquals(1, entradas)
    }
}
