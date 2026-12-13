// Change tk-11-inicio-de-sesion (TK-11) · Los campos con el modificador del campo editable y las
// acciones del teclado (design D5, DP-180), con Compose UI test sobre Robolectric.
// Cubre, para CampoDeTexto y CampoDeContrasena: un testTag en modificadorDelCampo localiza el campo
// editable (performTextInput funciona y llama a alCambiar), el testTag en modifier sigue en la
// columna con el rótulo, y la acción del teclado de accionesDeTeclado llega (con opcionesDeTeclado
// en la contraseña).
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class ModificadorDelCampoTest {
    @get:Rule
    val compose = createComposeRule()

    private var valor by mutableStateOf("")
    private var acciones = 0

    private fun mostrar(contenido: @Composable () -> Unit) {
        compose.setContent { TabbieTheme { contenido() } }
    }

    /** El campo editable tiene el tag de modificadorDelCampo, y escribir ahí avisa el texto. */
    private fun elTagDelCampoVaAlEditable(texto: String) {
        compose.onNodeWithTag(CAMPO).assert(hasSetTextAction()).performTextInput(texto)
        compose.waitForIdle()
        assertEquals(texto, valor)
    }

    /** El tag de modifier está en la columna, con el rótulo adentro, y no es el campo editable. */
    private fun elTagDelModifierVaALaColumna(rotulo: String) {
        compose.onNodeWithTag(COLUMNA, useUnmergedTree = true)
            .assert(hasAnyDescendant(hasText(rotulo)))
            .assert(!hasSetTextAction())
    }

    @Test
    fun `Campo de texto · el testTag de modificadorDelCampo está en el campo editable`() {
        mostrar {
            CampoDeTexto(
                valor = valor,
                alCambiar = { valor = it },
                rotulo = "Email",
                modifier = Modifier.testTag(COLUMNA),
                modificadorDelCampo = Modifier.testTag(CAMPO)
            )
        }

        elTagDelCampoVaAlEditable("lucia@example.com")
        elTagDelModifierVaALaColumna("Email")
    }

    @Test
    fun `Campo de texto · la acción del teclado llega`() {
        mostrar {
            CampoDeTexto(
                valor = valor,
                alCambiar = { valor = it },
                rotulo = "Email",
                opcionesDeTeclado = KeyboardOptions(imeAction = ImeAction.Next),
                modificadorDelCampo = Modifier.testTag(CAMPO),
                accionesDeTeclado = KeyboardActions(onNext = { acciones++ })
            )
        }

        compose.onNodeWithTag(CAMPO).performImeAction()
        compose.waitForIdle()

        assertEquals(1, acciones)
    }

    @Test
    fun `Campo de contraseña · el testTag de modificadorDelCampo está en el campo editable`() {
        mostrar {
            CampoDeContrasena(
                valor = valor,
                alCambiar = { valor = it },
                rotulo = "Contraseña",
                modifier = Modifier.testTag(COLUMNA),
                modificadorDelCampo = Modifier.testTag(CAMPO)
            )
        }

        elTagDelCampoVaAlEditable("x".repeat(10))
        elTagDelModifierVaALaColumna("Contraseña")
    }

    @Test
    fun `Campo de contraseña · las opciones y la acción del teclado llegan`() {
        mostrar {
            CampoDeContrasena(
                valor = valor,
                alCambiar = { valor = it },
                rotulo = "Contraseña",
                modificadorDelCampo = Modifier.testTag(CAMPO),
                opcionesDeTeclado = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Go
                ),
                accionesDeTeclado = KeyboardActions(onGo = { acciones++ })
            )
        }

        compose.onNodeWithTag(CAMPO).performImeAction()
        compose.waitForIdle()

        assertEquals(1, acciones)
    }

    private companion object {
        const val CAMPO = "campo-de-prueba"
        const val COLUMNA = "columna-de-prueba"
    }
}
