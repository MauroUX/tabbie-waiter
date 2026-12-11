// Change tk-04-app-base (TK-04) · Pantalla del Salón sin diseño, con Compose UI test sobre
// Robolectric y cada estado puesto directo.
// Cubre un test por estado: Cargando, ConMesas (Mesa 1 y Mesa 2 en la lista), SinMesas (vacío) y
// Error, con "Volver a cargar", que el mozo toca una vez.
// Change tk-06-aviso-y-reconexion (TK-06): se va el estado SinConexion y su texto (DP-121). Sin
// conexión, la pantalla muestra arriba el aviso del Monitor (AvisoSinConexion, con el tag
// aviso-sin-conexion) sobre cualquier estado (WS-c5); con conexión, no lo muestra.
package com.tabbie.waiter.salon

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PantallaSalonTest {
    @get:Rule
    val compose = createComposeRule()

    private val cargando = "Cargando mesas…"
    private val sinMesas = "No hay mesas ocupadas."
    private val error = "No se pudieron cargar las mesas."

    // El texto del estado que se fue: ya no aparece en ningún estado.
    private val sinConexionViejo = "No hay conexión. No se pudieron cargar las mesas."
    private val mensajes = listOf(cargando, sinMesas, error, sinConexionViejo)

    private val tagDelAviso = "aviso-sin-conexion"
    private val textoDelAviso = "Sin conexión. Lo que ves puede no estar al día."
    private val dosMesas = EstadoSalon.ConMesas(
        listOf(MesaActiva(numero = 1, sesionDeMesaId = 11), MesaActiva(2, 12))
    )

    private var vecesVolverACargar = 0

    private fun mostrar(estado: EstadoSalon) {
        compose.setContent {
            PantallaSalon(estado = estado, alVolverACargar = { vecesVolverACargar++ })
        }
    }

    /** Muestra [mensaje] y ninguno de los otros; con null, ninguno. */
    private fun muestraSolo(mensaje: String?) {
        mensajes.forEach {
            if (it == mensaje) {
                compose.onNodeWithText(it).assertIsDisplayed()
            } else {
                compose.onNodeWithText(it).assertDoesNotExist()
            }
        }
    }

    /** La fila de la mesa [numero]: con su tag, con el texto "Mesa N" y dentro de la lista. */
    private fun muestraLaMesa(numero: Int) {
        val fila = hasTestTag("mesa-$numero")
        compose.onNode(fila and hasAnyAncestor(hasTestTag("lista-mesas")), useUnmergedTree = true)
            .assertExists()
        compose.onNode(
            hasText("Mesa $numero") and (fila or hasAnyAncestor(fila)),
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    @Test
    fun `Salón · cargando · dice que las mesas están llegando`() {
        mostrar(EstadoSalon.Cargando)

        muestraSolo(cargando)
        compose.onNodeWithTag("lista-mesas").assertDoesNotExist()
    }

    @Test
    fun `Salón · con mesas · muestra una fila por mesa en la lista`() {
        mostrar(dosMesas)

        compose.onNodeWithTag("lista-mesas").assertIsDisplayed()
        muestraLaMesa(1)
        muestraLaMesa(2)
        compose.onNodeWithTag("mesa-3").assertDoesNotExist()
        muestraSolo(null)
    }

    @Test
    fun `Salón · vacío · dice que no hay mesas ocupadas`() {
        mostrar(EstadoSalon.SinMesas)

        muestraSolo(sinMesas)
        compose.onNodeWithTag("mesa-1").assertDoesNotExist()
    }

    @Test
    fun `Salón · error · lo dice y ofrece volver a cargar`() {
        mostrar(EstadoSalon.Error)

        muestraSolo(error)
        compose.onNodeWithText("Volver a cargar").assertIsDisplayed().performClick()

        assertEquals(1, vecesVolverACargar)
    }

    /** Cada estado, con lo que lo distingue en la pantalla: su texto o el tag de la lista. */
    private val estados = listOf(
        EstadoSalon.Cargando to cargando,
        dosMesas to "lista-mesas",
        EstadoSalon.SinMesas to sinMesas,
        EstadoSalon.Error to error
    )

    private fun nodoDelEstado(marca: String) = if (marca == "lista-mesas") {
        compose.onNodeWithTag(marca)
    } else {
        compose.onNodeWithText(marca)
    }

    @Test
    fun `WS-c5 · sin conexión, el aviso se ve sobre cargando, con mesas, vacío y error`() {
        var estado by mutableStateOf<EstadoSalon>(EstadoSalon.Cargando)
        compose.setContent {
            PantallaSalon(estado = estado, alVolverACargar = {}, sinConexion = true)
        }

        estados.forEach { (cada, marca) ->
            estado = cada
            compose.waitForIdle()

            val aviso = compose.onNodeWithTag(tagDelAviso).assertIsDisplayed()
            compose.onNode(
                hasText(textoDelAviso) and
                    (hasTestTag(tagDelAviso) or hasAnyAncestor(hasTestTag(tagDelAviso))),
                useUnmergedTree = true
            ).assertIsDisplayed()
            // El estado sigue a la vista, debajo del aviso.
            val contenido = nodoDelEstado(marca).assertIsDisplayed()
            assertTrue(
                "El aviso no está arriba del estado $cada",
                aviso.getUnclippedBoundsInRoot().top <= contenido.getUnclippedBoundsInRoot().top
            )
            compose.onNodeWithText(sinConexionViejo).assertDoesNotExist()
        }
    }

    @Test
    fun `Salón · con conexión no se ve el aviso`() {
        var estado by mutableStateOf<EstadoSalon>(EstadoSalon.Cargando)
        var conAviso by mutableStateOf(false)
        compose.setContent {
            if (conAviso) {
                PantallaSalon(estado = estado, alVolverACargar = {}, sinConexion = true)
            } else {
                PantallaSalon(estado = estado, alVolverACargar = {})
            }
        }

        estados.forEach { (cada, marca) ->
            estado = cada
            compose.waitForIdle()

            // Control positivo: el estado está dibujado.
            nodoDelEstado(marca).assertIsDisplayed()
            compose.onNodeWithTag(tagDelAviso).assertDoesNotExist()
            compose.onNodeWithText(textoDelAviso).assertDoesNotExist()
        }

        // Control positivo: la misma pantalla, sin conexión, sí muestra el aviso.
        conAviso = true
        compose.waitForIdle()
        compose.onNodeWithTag(tagDelAviso).assertIsDisplayed()
        compose.onNodeWithText(textoDelAviso).assertIsDisplayed()
    }
}
