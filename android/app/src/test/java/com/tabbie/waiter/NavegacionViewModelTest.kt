// Change tk-09-ordenes (TK-09) · ViewModel de la navegación principal (design D5), con el Monitor de
// conexión en MockK, Turbine y el Dispatcher principal reemplazado por uno de prueba.
// Cubre HU-02.h6, en parte: el aviso sin conexión sale del Monitor y lo muestra la navegación, en
// cualquier pantalla. Este test viene de SalonViewModelTest, donde estaba la conexión hasta TK-09.
package com.tabbie.waiter

import app.cash.turbine.test
import com.tabbie.waiter.comun.red.Conexion
import com.tabbie.waiter.comun.red.MonitorDeConexion
import io.mockk.every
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
class NavegacionViewModelTest {
    private val despachador = StandardTestDispatcher()
    private val conexion = MutableStateFlow(Conexion.CON_CONEXION)
    private val monitor = mockk<MonitorDeConexion>()

    @Before
    fun preparar() {
        Dispatchers.setMain(despachador)
        every { monitor.estado } returns conexion
    }

    @After
    fun restaurarMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun `HU-02_h6 · el ViewModel de la navegación muestra la conexión del Monitor`() = runTest {
        val viewModel = NavegacionViewModel(monitor)

        viewModel.conexion.test {
            assertEquals(Conexion.CON_CONEXION, awaitItem())
            conexion.value = Conexion.SIN_CONEXION
            assertEquals(Conexion.SIN_CONEXION, awaitItem())
            conexion.value = Conexion.CON_CONEXION
            assertEquals(Conexion.CON_CONEXION, awaitItem())
        }
        // Solo lee el estado: no le avisa nada al Monitor.
        verify(exactly = 0) { monitor.huboRespuesta() }
        verify(exactly = 0) { monitor.sinRespuesta() }
    }
}
