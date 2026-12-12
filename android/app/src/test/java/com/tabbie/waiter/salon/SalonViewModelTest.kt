// Change tk-04-app-base (TK-04) · ViewModel del Salón, con el repositorio en MockK, Turbine y el
// Dispatcher principal reemplazado por uno de prueba.
// Change tk-05-eventos-y-consulta-periodica (TK-05): el estado vive en el repositorio (DP-109), así
// que las transiciones se prueban en EstadoDelSalonTest. Acá queda que el ViewModel muestra el
// estado del repositorio sin consultar por su cuenta, y que "Volver a cargar" le delega una vez.
// Change tk-06-aviso-y-reconexion (TK-06): se va EstadoSalon.SinConexion (DP-121), así que el
// recorrido de los estados ya no lo pasa.
// Change tk-09-ordenes (TK-09): la conexión sale de este ViewModel y pasa a NavegacionViewModel
// (design D5), así que su test se va de acá a NavegacionViewModelTest. Se suma la pestaña elegida,
// que arranca en "Pendientes" y cambia con elegirPestana (HU-02.c3, design D3).
package com.tabbie.waiter.salon

import app.cash.turbine.test
import io.mockk.Runs
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SalonViewModelTest {
    private val despachador = StandardTestDispatcher()
    private val estadoDelRepositorio = MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)
    private val repositorio = mockk<RepositorioDeSalon>()
    private val dosMesas = listOf(MesaActiva(numero = 1, sesionDeMesaId = 11), MesaActiva(2, 12))

    @Before
    fun preparar() {
        Dispatchers.setMain(despachador)
        every { repositorio.estado } returns estadoDelRepositorio
        every { repositorio.volverACargar() } just Runs
    }

    @After
    fun restaurarMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun `Salón · el ViewModel muestra cada estado del repositorio y no consulta`() = runTest {
        val viewModel = SalonViewModel(repositorio)

        viewModel.estado.test {
            assertEquals(EstadoSalon.Cargando, awaitItem())
            estadoDelRepositorio.value = EstadoSalon.ConMesas(dosMesas)
            assertEquals(EstadoSalon.ConMesas(dosMesas), awaitItem())
            estadoDelRepositorio.value = EstadoSalon.SinMesas
            assertEquals(EstadoSalon.SinMesas, awaitItem())
            estadoDelRepositorio.value = EstadoSalon.Error
            assertEquals(EstadoSalon.Error, awaitItem())
        }
        coVerify(exactly = 0) { repositorio.consultarMesas(any()) }
    }

    @Test
    fun `Salón · volver a cargar le delega una vez al repositorio`() = runTest {
        val viewModel = SalonViewModel(repositorio)

        viewModel.volverACargar()

        verify(exactly = 1) { repositorio.volverACargar() }
        coVerify(exactly = 0) { repositorio.consultarMesas(any()) }
    }

    @Test
    fun `HU-02_c3 · la pestaña arranca en Pendientes y cambia con elegirPestana`() = runTest {
        val viewModel = SalonViewModel(repositorio)

        viewModel.pestana.test {
            assertEquals(Pestana.PENDIENTES, awaitItem())
            viewModel.elegirPestana(Pestana.INGRESADAS)
            assertEquals(Pestana.INGRESADAS, awaitItem())
            viewModel.elegirPestana(Pestana.PENDIENTES)
            assertEquals(Pestana.PENDIENTES, awaitItem())
        }
        // Elegir una pestaña no consulta ni vuelve a cargar.
        coVerify(exactly = 0) { repositorio.consultarMesas(any()) }
        verify(exactly = 0) { repositorio.volverACargar() }
    }
}
