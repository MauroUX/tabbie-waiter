// Change tk-11-inicio-de-sesion (TK-11) · La raíz de la app según la sesión (design D3, DP-178),
// con Compose UI test sobre Robolectric y cada estado puesto directo; el inicio de sesión y la
// operación son contenidos marcados con un testTag propio de la prueba.
// Cubre un test por estado: Leyendo (solo el fondo leyendo-sesion, sin el inicio de sesión ni la
// operación; HU-01.h3), SinSesion (solo el inicio de sesión; HU-01.h5) y ConSesion (solo la
// operación; HU-01.h3). Y RaizViewModel, que sigue el estado de SesionEnMemoria (con Turbine).
package com.tabbie.waiter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.sesion.EstadoDeSesion
import com.tabbie.waiter.sesion.SesionEnMemoria
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class RaizDeLaAppTest {
    @get:Rule
    val compose = createComposeRule()

    private var estado by mutableStateOf<EstadoDeSesion>(EstadoDeSesion.Leyendo)
    private var dibujosDelInicio = 0
    private var dibujosDeLaOperacion = 0

    private fun mostrar(inicial: EstadoDeSesion) {
        estado = inicial
        compose.setContent {
            TabbieTheme {
                RaizDeLaApp(
                    estado = estado,
                    inicio = {
                        dibujosDelInicio++
                        Box(Modifier.size(10.dp).testTag(INICIO))
                    },
                    operacion = {
                        dibujosDeLaOperacion++
                        Box(Modifier.size(10.dp).testTag(OPERACION))
                    }
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `HU-01_h3 · leyendo · solo el fondo, sin el inicio de sesión ni la operación`() {
        mostrar(EstadoDeSesion.Leyendo)

        compose.onNodeWithTag(LEYENDO).assertExists()
        compose.onNodeWithTag(INICIO).assertDoesNotExist()
        compose.onNodeWithTag(OPERACION).assertDoesNotExist()
        assertEquals(0, dibujosDelInicio)
        assertEquals(0, dibujosDeLaOperacion)
    }

    @Test
    fun `HU-01_h5 · sin sesión · solo el inicio de sesión`() {
        mostrar(EstadoDeSesion.SinSesion)

        compose.onNodeWithTag(INICIO).assertIsDisplayed()
        compose.onNodeWithTag(OPERACION).assertDoesNotExist()
        compose.onNodeWithTag(LEYENDO).assertDoesNotExist()
        assertEquals(0, dibujosDeLaOperacion)
    }

    @Test
    fun `HU-01_h3 · con sesión · solo la operación`() {
        mostrar(EstadoDeSesion.ConSesion(DatosDePrueba.sesion()))

        compose.onNodeWithTag(OPERACION).assertIsDisplayed()
        compose.onNodeWithTag(INICIO).assertDoesNotExist()
        compose.onNodeWithTag(LEYENDO).assertDoesNotExist()
        assertEquals(0, dibujosDelInicio)
    }

    @Test
    fun `HU-01_h3 · de leyendo a con sesión · pasa directo a la operación`() {
        mostrar(EstadoDeSesion.Leyendo)
        compose.onNodeWithTag(LEYENDO).assertExists()

        compose.runOnIdle { estado = EstadoDeSesion.ConSesion(DatosDePrueba.sesion()) }
        compose.waitForIdle()

        compose.onNodeWithTag(OPERACION).assertIsDisplayed()
        compose.onNodeWithTag(LEYENDO).assertDoesNotExist()
        assertEquals(0, dibujosDelInicio)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `RaizViewModel · sigue el estado de la sesión en memoria`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val sesionEnMemoria = SesionEnMemoria()
            val sesion = DatosDePrueba.sesion()
            val viewModel = RaizViewModel(sesionEnMemoria)

            viewModel.estado.test {
                assertEquals(EstadoDeSesion.Leyendo, awaitItem())
                sesionEnMemoria.guardar(sesion)
                assertEquals(EstadoDeSesion.ConSesion(sesion), awaitItem())
                sesionEnMemoria.quitar()
                assertEquals(EstadoDeSesion.SinSesion, awaitItem())
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    private companion object {
        const val LEYENDO = "leyendo-sesion"
        const val INICIO = "contenido-inicio-de-prueba"
        const val OPERACION = "contenido-operacion-de-prueba"
    }
}
