// Change tk-10-tarjeta-y-cronometro (TK-10) · El tic de la pantalla (SalonViewModel.ahora, design
// D6): emite la hora del Clock al suscribirse y después en cada cambio de segundo del reloj, y no
// corre sin nadie que lo mire. Con el repositorio en MockK, el Dispatcher principal reemplazado por
// uno de prueba y un Clock que sigue al reloj virtual de runTest (testScheduler.currentTime), así
// cada valor emitido dice en qué momento virtual salió.
// Cubre: el tic que arranca a las x,999 s (emite a las x+1,000 s y después cada 1 s), el que
// arranca a las x,250 s y el que arranca justo en un segundo entero, y que sin suscriptores no lee
// el reloj ni emite. El primer valor se lee con expectMostRecentItem: el valor inicial del
// StateFlow antes de la primera lectura del reloj no es parte del contrato.
package com.tabbie.waiter.salon

import app.cash.turbine.test
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RelojDeOrdenesTest {
    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<RepositorioDeSalon>()

    /** Un reloj que marca [inicio] más el tiempo virtual del despachador, y cuenta sus lecturas. */
    private class RelojVirtual(
        private val inicio: Instant,
        private val reloj: TestCoroutineScheduler
    ) : Clock() {
        val lecturas = AtomicInteger(0)

        override fun instant(): Instant {
            lecturas.incrementAndGet()
            return inicio.plusMillis(reloj.currentTime)
        }

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this
    }

    @Before
    fun preparar() {
        Dispatchers.setMain(despachador)
        every { repositorio.estado } returns MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)
        every { repositorio.volverACargar() } just Runs
    }

    @After
    fun restaurarMain() {
        Dispatchers.resetMain()
    }

    /** Avanza [ms] del reloj virtual y corre lo que quedó para ese momento. */
    private fun TestScope.avanzar(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun `Tic · arrancando a las x,999 s emite a las x+1,000 s y después cada 1 s`() = runTest {
        val reloj = RelojVirtual(Instant.parse("2026-12-08T21:00:00.999Z"), despachador.scheduler)
        val viewModel = SalonViewModel(repositorio, reloj)

        viewModel.ahora.test {
            runCurrent()
            assertEquals(Instant.parse("2026-12-08T21:00:00.999Z"), expectMostRecentItem())
            expectNoEvents()

            avanzar(1)
            assertEquals(Instant.parse("2026-12-08T21:00:01Z"), awaitItem())
            assertEquals(1L, testScheduler.currentTime)

            avanzar(999)
            expectNoEvents()
            avanzar(1)
            assertEquals(Instant.parse("2026-12-08T21:00:02Z"), awaitItem())

            listOf("03", "04", "05").forEach { segundo ->
                avanzar(1000)
                assertEquals(Instant.parse("2026-12-08T21:00:${segundo}Z"), awaitItem())
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Tic · arrancando a las x,250 s emite a las x+1,000 s, 750 ms después`() = runTest {
        val reloj = RelojVirtual(Instant.parse("2026-12-08T21:00:00.250Z"), despachador.scheduler)
        val viewModel = SalonViewModel(repositorio, reloj)

        viewModel.ahora.test {
            runCurrent()
            assertEquals(Instant.parse("2026-12-08T21:00:00.250Z"), expectMostRecentItem())

            avanzar(749)
            expectNoEvents()
            avanzar(1)
            assertEquals(Instant.parse("2026-12-08T21:00:01Z"), awaitItem())
            avanzar(1000)
            assertEquals(Instant.parse("2026-12-08T21:00:02Z"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Tic · arrancando justo en un segundo entero espera el segundo siguiente`() = runTest {
        val reloj = RelojVirtual(Instant.parse("2026-12-08T21:00:00Z"), despachador.scheduler)
        val viewModel = SalonViewModel(repositorio, reloj)

        viewModel.ahora.test {
            runCurrent()
            assertEquals(Instant.parse("2026-12-08T21:00:00Z"), expectMostRecentItem())

            avanzar(999)
            expectNoEvents()
            avanzar(1)
            assertEquals(Instant.parse("2026-12-08T21:00:01Z"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Tic · sin suscriptores no lee el reloj ni emite`() = runTest {
        val reloj = RelojVirtual(Instant.parse("2026-12-08T21:00:00.999Z"), despachador.scheduler)
        val viewModel = SalonViewModel(repositorio, reloj)
        runCurrent()
        val alCrearlo = reloj.lecturas.get()

        avanzar(10_000)

        assertEquals("Leyó el reloj sin suscriptores", alCrearlo, reloj.lecturas.get())

        // Control positivo: con un suscriptor, lee el reloj y emite la hora de ese momento.
        viewModel.ahora.test {
            runCurrent()
            assertEquals(Instant.parse("2026-12-08T21:00:10.999Z"), expectMostRecentItem())
            assertTrue(reloj.lecturas.get() > alCrearlo)
            avanzar(1)
            assertEquals(Instant.parse("2026-12-08T21:00:11Z"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
