// E2E del flujo principal: el mozo inicia sesión, ve las mesas 4 y 5 en Órdenes, manda a cocina la
// mesa 4 y la ve en Ingresadas (HU-04.c1).
// Es la especificación ejecutable del flujo, escrita antes que las pantallas (DP-107). Cada ticket
// la lleva más lejos: hoy llega hasta el paso 1; con TK-09 y TK-11, hasta el 2; con TK-12, pasa
// completa.
// Se corre con `bash android/scripts/e2e.sh`, que carga los datos de los que parte.
// CONGELADO: este archivo no se cambia sin el OK del humano.
package com.tabbie.waiter.e2e

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tabbie.waiter.Dispositivo
import com.tabbie.waiter.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlujoPrincipalE2ETest {
    @get:Rule(order = 0)
    val compose = createAndroidComposeRule<MainActivity>()

    /**
     * La captura de cómo quedó la pantalla, pase o falle el test. Va adentro de la regla de Compose
     * (order = 1), así se saca antes de que se cierre la actividad. El script la baja de
     * [RUTA_DE_LA_CAPTURA].
     */
    @get:Rule(order = 1)
    val captura: TestWatcher = object : TestWatcher() {
        override fun finished(description: Description) {
            // Si la captura falla, no tapa el resultado del test.
            runCatching {
                val salida = InstrumentationRegistry.getInstrumentation().uiAutomation
                    .executeShellCommand("screencap -p $RUTA_DE_LA_CAPTURA")
                // Leer la salida hasta el final espera a que el comando termine.
                ParcelFileDescriptor.AutoCloseInputStream(salida).use { it.readBytes() }
            }
        }
    }

    /** Lo que el paso en curso está esperando, dicho como lo que falta: va al mensaje si falla. */
    private var falta = ""

    @Test
    fun HU_04_c1_elFlujoPrincipalDesdeElInicioDeSesionHastaIngresadas() {
        paso(1, "Inicia sesión") {
            val (email, contrasena) = intentar("no llega la cuenta de prueba por argumentos") {
                Dispositivo.emailMozo() to Dispositivo.contrasenaMozo()
            }
            esperar("no aparece el campo \"$CAMPO_EMAIL\"") { existe(hasTestTag(CAMPO_EMAIL)) }
            intentar("no se puede escribir en el campo \"$CAMPO_EMAIL\"") {
                compose.onNodeWithTag(CAMPO_EMAIL).performTextInput(email)
            }
            intentar("no se puede escribir en el campo \"$CAMPO_CONTRASENA\"") {
                compose.onNodeWithTag(CAMPO_CONTRASENA).performTextInput(contrasena)
            }
            intentar("no se puede tocar \"Entrar\"") {
                // El teclado abierto puede taparlo; si la pantalla no se desplaza, se toca igual.
                runCatching { compose.onNodeWithText("Entrar").performScrollTo() }
                compose.onNodeWithText("Entrar").performClick()
            }
            esperar("sigue en la pantalla de inicio de sesión") {
                !existe(hasTestTag(CAMPO_EMAIL))
            }
        }

        paso(2, "Ve Órdenes con las mesas 4 y 5 en Pendientes") {
            esperar("no se ve \"Órdenes\"") { seVe(hasText("Órdenes")) }
            // Sin tocarla: es la que se abre sola.
            esperar("la pestaña \"Pendientes\" no está activa") { estaActiva("Pendientes") }
            esperar("no se ve \"$MESA_4\"") { seVe(hasTestTag(MESA_4)) }
            esperar("no se ve \"$MESA_5\"") { seVe(hasTestTag(MESA_5)) }
            for (producto in PRODUCTOS_DE_LA_MESA_4) {
                esperar("no está \"$producto\" en \"$MESA_4\"") { estaEn(MESA_4, producto) }
            }
            esperar("no está \"$PRODUCTO_DE_LA_MESA_5\" en \"$MESA_5\"") {
                estaEn(MESA_5, PRODUCTO_DE_LA_MESA_5)
            }
        }

        paso(3, "Manda a cocina la mesa 4") {
            val mandarACocina = sePuedeTocar("Mandar a cocina") and isEnabled() and
                hasAnyAncestor(hasTestTag(MESA_4))
            esperar("no hay un \"Mandar a cocina\" que se pueda tocar en \"$MESA_4\"") {
                existe(mandarACocina)
            }
            intentar("no se puede llegar a \"Mandar a cocina\" en \"$MESA_4\"") {
                compose.onNode(mandarACocina, useUnmergedTree = true).performScrollTo()
            }
            intentar("no se puede tocar \"Mandar a cocina\" en \"$MESA_4\"") {
                compose.onNode(mandarACocina, useUnmergedTree = true).performClick()
            }
            // Juntas: que la mesa 4 no esté también lo cumple una pantalla vacía o de error.
            esperarALaVez(
                "\"$MESA_4\" sigue en Pendientes" to { !existe(hasTestTag(MESA_4)) },
                "la pestaña \"Pendientes\" no está activa" to { estaActiva("Pendientes") },
                "no se ve \"$MESA_5\"" to { seVe(hasTestTag(MESA_5)) },
                "no está \"$PRODUCTO_DE_LA_MESA_5\" en \"$MESA_5\"" to {
                    estaEn(MESA_5, PRODUCTO_DE_LA_MESA_5)
                }
            )
        }

        paso(4, "Ve los pedidos en Ingresadas") {
            val pestana = sePuedeTocar("Ingresadas")
            esperar("no hay una pestaña \"Ingresadas\" que se pueda tocar") { existe(pestana) }
            intentar("no se puede tocar la pestaña \"Ingresadas\"") {
                compose.onNode(pestana, useUnmergedTree = true).performClick()
            }
            esperar("la pestaña \"Ingresadas\" no está activa") { estaActiva("Ingresadas") }
            esperar("no se ve \"$MESA_4\" en Ingresadas") { seVe(hasTestTag(MESA_4)) }
            for (producto in PRODUCTOS_DE_LA_MESA_4) {
                esperar("no está \"$producto\" en \"$MESA_4\" en Ingresadas") {
                    estaEn(MESA_4, producto)
                }
            }
            esperar("\"$MESA_5\" está en Ingresadas") { !existe(hasTestTag(MESA_5)) }
            esperar("\"$PRODUCTO_DE_LA_MESA_5\" está en Ingresadas") {
                !existe(hasText(PRODUCTO_DE_LA_MESA_5, substring = true))
            }
        }
    }

    /**
     * Un paso del flujo. Si algo lanza lo que sea, falla diciendo qué paso fue, cuáles se
     * cumplieron y qué condición faltaba. El mensaje nunca lleva la cuenta de prueba.
     */
    private fun paso(numero: Int, titulo: String, acciones: () -> Unit) {
        falta = "no se cumple \"$titulo\""
        try {
            acciones()
        } catch (error: Throwable) {
            val cumplidos = when (numero) {
                1 -> "ninguno"
                2 -> "1"
                3 -> "1 y 2"
                else -> "1, 2 y 3"
            }
            throw AssertionError(
                "E2E · falló el paso $numero de $PASOS (cumplidos: $cumplidos) · $falta",
                error
            )
        }
    }

    /** Hace [accion] ya mismo; [siFalla] es lo que dice el mensaje del paso si lanza algo. */
    private fun <T> intentar(siFalla: String, accion: () -> T): T {
        falta = siFalla
        return accion()
    }

    /** Espera a que se cumpla [condicion]; [siFalla] es lo que dice el mensaje si no se cumple. */
    private fun esperar(siFalla: String, condicion: () -> Boolean) {
        falta = siFalla
        compose.waitUntil(siFalla, Dispositivo.ESPERA_MS, condicion)
    }

    /**
     * Espera a que se cumplan todas las [condiciones] a la vez; si no, el mensaje dice cuáles
     * faltaban. Se leen una por una, así que se piden dos lecturas seguidas: con una sola, una
     * pantalla de carga que pasa en el medio podría dar por buenas condiciones de momentos distintos.
     */
    private fun esperarALaVez(vararg condiciones: Pair<String, () -> Boolean>) {
        fun incumplidas() = condiciones.filterNot { (_, condicion) -> condicion() }
            .joinToString("; ") { (siFalla, _) -> siFalla }

        compose.waitUntil("se cumplen todas a la vez", Dispositivo.ESPERA_MS) {
            falta = incumplidas().ifEmpty { incumplidas() }
            falta.isEmpty()
        }
    }

    // Se busca en el árbol sin fusionar: ahí siguen estando los textos y los testTag de adentro de
    // una tarjeta aunque la tarjeta junte la semántica de sus hijos (mergeDescendants).

    private fun nodos(buscado: SemanticsMatcher): SemanticsNodeInteractionCollection =
        compose.onAllNodes(buscado, useUnmergedTree = true)

    private fun existe(buscado: SemanticsMatcher): Boolean =
        nodos(buscado).fetchSemanticsNodes().isNotEmpty()

    /** Está desplegado en la pantalla; que exista no alcanza. */
    private fun seVe(buscado: SemanticsMatcher): Boolean =
        nodos(buscado).fetchSemanticsNodes().indices.any { indice ->
            try {
                nodos(buscado)[indice].isDisplayed()
            } catch (yaNoEsta: AssertionError) {
                // El nodo se fue entre que se contó y que se miró: no se ve.
                false
            }
        }

    /** [texto] está adentro de la tarjeta con el testTag [tarjeta]. */
    private fun estaEn(tarjeta: String, texto: String): Boolean =
        existe(hasText(texto, substring = true) and hasAnyAncestor(hasTestTag(tarjeta)))

    /** La pestaña [texto] está elegida: lo está el nodo del texto o el que lo contiene. */
    private fun estaActiva(texto: String): Boolean =
        existe(hasText(texto) and (isSelected() or hasAnyAncestor(isSelected())))

    /** El nodo que se toca (el botón o la pestaña, no su texto) y que dice [texto]. */
    private fun sePuedeTocar(texto: String): SemanticsMatcher = hasClickAction() and
        (hasText(texto) or hasAnyDescendant(hasText(texto))) and
        !hasAnyDescendant(hasClickAction())

    private companion object {
        const val PASOS = 4

        /** De acá la baja el script `android/scripts/e2e.sh`. */
        const val RUTA_DE_LA_CAPTURA = "/data/local/tmp/e2e-flujo-principal.png"

        const val CAMPO_EMAIL = "campo-email"
        const val CAMPO_CONTRASENA = "campo-contrasena"

        // Los datos de los que parte: los mismos que carga `android/scripts/e2e.sh` en el
        // restaurante 1, con la base recién cargada. La mesa 4 tiene tres pedidos confirmados, uno
        // por producto, y la mesa 5 uno. Un pedido se reconoce por su producto, que no se repite.
        const val MESA_4 = "mesa-4"
        const val MESA_5 = "mesa-5"
        val PRODUCTOS_DE_LA_MESA_4 = listOf("Milanesa napolitana", "Pasta con salsa", "Provoleta")
        const val PRODUCTO_DE_LA_MESA_5 = "Agua mineral"
    }
}
