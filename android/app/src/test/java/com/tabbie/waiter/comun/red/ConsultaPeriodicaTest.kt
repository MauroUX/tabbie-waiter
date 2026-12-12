// Change tk-05-eventos-y-consulta-periodica (TK-05) · La consulta periódica (DP-25, DP-110), con el
// tiempo virtual de runTest.
// Cubre: la primera en el momento y el borde de la siguiente (4999 y 5000 ms desde que empezó la
// última); una sola a la vez; avisar() en la espera, con una consulta en curso (la cancela) y con un
// evento en curso (espera a que termine y sale una sola más); adelantar(); y la cancelación.
// Change tk-06-aviso-y-reconexion (TK-06) · reconectar() (DP-118, WS-c7): en la espera saca una en
// el momento con origen reconexion; corta la que está en curso, periódica o de un evento; la
// siguiente cuenta desde la de reconexión (4999 y 5000 ms); y un aviso con la de reconexión en curso
// no la corta.
package com.tabbie.waiter.comun.red

import com.tabbie.waiter.comun.diagnostico.Origen
import com.tabbie.waiter.comun.diagnostico.Origen.CONSULTA
import com.tabbie.waiter.comun.diagnostico.Origen.EVENTO
import com.tabbie.waiter.comun.diagnostico.Origen.RECONEXION
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConsultaPeriodicaTest {
    /** El origen de cada consulta y el instante virtual, en ms, en que empezó, terminó o se cortó. */
    private val empezadas = mutableListOf<Pair<Origen, Long>>()
    private val terminadas = mutableListOf<Pair<Origen, Long>>()
    private val cortadas = mutableListOf<Pair<Origen, Long>>()

    /** Cada 5 s; la consulta n tarda [tardan] en la posición n, y las demás responden en el acto. */
    private fun TestScope.consulta(vararg tardan: Long) = ConsultaPeriodica(5.seconds) { origen ->
        val tarda = tardan.getOrElse(empezadas.size) { 0 }
        empezadas += origen to currentTime
        try {
            delay(tarda)
        } catch (e: CancellationException) {
            cortadas += origen to currentTime
            throw e
        }
        terminadas += origen to currentTime
    }

    private fun TestScope.correr(consulta: ConsultaPeriodica) {
        backgroundScope.launch { consulta.correr() }
        runCurrent()
    }

    private fun TestScope.avanzar(milisegundos: Long) {
        advanceTimeBy(milisegundos)
        runCurrent()
    }

    @Test
    fun `Consulta periódica · la primera sale en el momento y la siguiente a los 5000 ms`() =
        runTest {
            correr(consulta())
            assertEquals(listOf(CONSULTA to 0L), empezadas)

            avanzar(4_999)
            assertEquals(listOf(CONSULTA to 0L), empezadas)

            avanzar(1)
            assertEquals(listOf(CONSULTA to 0L, CONSULTA to 5_000L), empezadas)
        }

    @Test
    fun `Consulta periódica · los 5 s cuentan desde que empezó la última, no desde que terminó`() =
        runTest {
            correr(consulta(2_000))

            avanzar(4_999)
            assertEquals(listOf(CONSULTA to 2_000L), terminadas)
            assertEquals(listOf(CONSULTA to 0L), empezadas)

            avanzar(1)
            assertEquals(listOf(CONSULTA to 0L, CONSULTA to 5_000L), empezadas)
        }

    @Test
    fun `Consulta periódica · si una tarda más de 5 s, la siguiente espera a que termine`() =
        runTest {
            correr(consulta(7_000))

            avanzar(6_999)
            assertEquals(listOf(CONSULTA to 0L), empezadas)

            avanzar(1)
            assertEquals(listOf(CONSULTA to 7_000L), terminadas.take(1))
            assertEquals(listOf(CONSULTA to 0L, CONSULTA to 7_000L), empezadas)
            assertEquals(emptyList<Pair<Origen, Long>>(), cortadas)
        }

    @Test
    fun `Consulta periódica · un aviso en la espera saca una en el momento, con origen evento`() =
        runTest {
            val consulta = consulta()
            correr(consulta)
            avanzar(2_000)

            consulta.avisar()
            runCurrent()
            assertEquals(listOf(CONSULTA to 0L, EVENTO to 2_000L), empezadas)

            // La siguiente sale 5 s después de la del aviso, no de la periódica.
            avanzar(4_999)
            assertEquals(2, empezadas.size)
            avanzar(1)
            assertEquals(
                listOf(CONSULTA to 0L, EVENTO to 2_000L, CONSULTA to 7_000L),
                empezadas
            )
        }

    @Test
    fun `Consulta periódica · un aviso con una consulta en curso la corta y saca la del evento`() =
        runTest {
            val consulta = consulta(3_000, 1_000)
            correr(consulta)
            avanzar(1_000)

            consulta.avisar()
            runCurrent()
            assertEquals(listOf(CONSULTA to 1_000L), cortadas)
            assertEquals(listOf(CONSULTA to 0L, EVENTO to 1_000L), empezadas)

            avanzar(4_999)
            assertEquals(listOf(EVENTO to 2_000L), terminadas)
            assertEquals(2, empezadas.size)
            avanzar(1)
            assertEquals(CONSULTA to 6_000L, empezadas.last())
        }

    @Test
    fun `Consulta periódica · varios avisos con un evento en curso lo esperan y sale una más`() =
        runTest {
            val consulta = consulta(0, 2_000)
            correr(consulta)
            avanzar(1_000)
            consulta.avisar()
            runCurrent()
            assertEquals(listOf(CONSULTA to 0L, EVENTO to 1_000L), empezadas)

            repeat(3) {
                avanzar(500)
                consulta.avisar()
                runCurrent()
            }
            assertEquals(listOf(CONSULTA to 0L, EVENTO to 1_000L), empezadas)

            avanzar(500)
            assertEquals(EVENTO to 3_000L, terminadas[1])
            assertEquals(emptyList<Pair<Origen, Long>>(), cortadas)
            assertEquals(
                listOf(CONSULTA to 0L, EVENTO to 1_000L, EVENTO to 3_000L),
                empezadas
            )

            // Una sola más: la siguiente ya es la periódica.
            avanzar(4_999)
            assertEquals(3, empezadas.size)
            avanzar(1)
            assertEquals(CONSULTA to 8_000L, empezadas.last())
        }

    @Test
    fun `Consulta periódica · adelantar en la espera saca una consulta en el momento`() = runTest {
        val consulta = consulta()
        correr(consulta)
        avanzar(2_000)

        consulta.adelantar()
        runCurrent()
        assertEquals(listOf(CONSULTA to 0L, CONSULTA to 2_000L), empezadas)

        avanzar(4_999)
        assertEquals(2, empezadas.size)
        avanzar(1)
        assertEquals(CONSULTA to 7_000L, empezadas.last())
    }

    @Test
    fun `Consulta periódica · adelantar con una consulta en curso no hace nada`() = runTest {
        val consulta = consulta(2_000)
        correr(consulta)
        avanzar(1_000)

        consulta.adelantar()
        avanzar(3_999)

        assertEquals(listOf(CONSULTA to 2_000L), terminadas)
        assertEquals(emptyList<Pair<Origen, Long>>(), cortadas)
        assertEquals(listOf(CONSULTA to 0L), empezadas)
        // Control positivo: sigue viva, y la periódica sale a los 5 s.
        avanzar(1)
        assertEquals(listOf(CONSULTA to 0L, CONSULTA to 5_000L), empezadas)
    }

    @Test
    fun `Consulta periódica · adelantar con un evento en curso no hace nada`() = runTest {
        val consulta = consulta(0, 2_000)
        correr(consulta)
        avanzar(1_000)
        consulta.avisar()
        runCurrent()

        avanzar(500)
        consulta.adelantar()
        avanzar(4_499)

        assertEquals(EVENTO to 3_000L, terminadas.last())
        assertEquals(listOf(CONSULTA to 0L, EVENTO to 1_000L), empezadas)
        avanzar(1)
        assertEquals(CONSULTA to 6_000L, empezadas.last())
    }

    @Test
    fun `Consulta periódica · al cancelarla corta la que está en curso y no sale ninguna más`() =
        runTest {
            val consulta = consulta(0, 2_000)
            val corrida = backgroundScope.launch { consulta.correr() }
            runCurrent()
            avanzar(6_000)
            assertEquals(listOf(CONSULTA to 0L, CONSULTA to 5_000L), empezadas)

            corrida.cancelAndJoin()
            avanzar(20_000)

            assertEquals(listOf(CONSULTA to 6_000L), cortadas)
            assertEquals(2, empezadas.size)
        }

    // ---------- reconectar() (TK-06) ----------

    @Test
    fun `Consulta periódica · reconectar en la espera saca una ya, con origen reconexion`() =
        runTest {
            val consulta = consulta()
            correr(consulta)
            avanzar(2_000)

            consulta.reconectar()
            runCurrent()

            assertEquals(listOf(CONSULTA to 0L, RECONEXION to 2_000L), empezadas)
            assertEquals(emptyList<Pair<Origen, Long>>(), cortadas)
        }

    @Test
    fun `Consulta periódica · reconectar corta la que está en curso, periódica o de un evento`() =
        runTest {
            // La periódica y la del evento tardan 3 s; las de reconexión responden en el acto.
            val consulta = consulta(3_000, 0, 3_000, 0)
            correr(consulta)
            avanzar(1_000)

            consulta.reconectar()
            runCurrent()
            assertEquals(listOf(CONSULTA to 1_000L), cortadas)
            assertEquals(listOf(CONSULTA to 0L, RECONEXION to 1_000L), empezadas)

            avanzar(1_000)
            consulta.avisar()
            runCurrent()
            assertEquals(EVENTO to 2_000L, empezadas.last())

            avanzar(500)
            consulta.reconectar()
            runCurrent()
            assertEquals(listOf(CONSULTA to 1_000L, EVENTO to 2_500L), cortadas)
            assertEquals(
                listOf(
                    CONSULTA to 0L,
                    RECONEXION to 1_000L,
                    EVENTO to 2_000L,
                    RECONEXION to 2_500L
                ),
                empezadas
            )
            assertEquals(listOf(RECONEXION to 1_000L, RECONEXION to 2_500L), terminadas)
        }

    @Test
    fun `Consulta periódica · tras reconectar, la siguiente sale a los 5000 ms y no a los 4999`() =
        runTest {
            val consulta = consulta()
            correr(consulta)
            avanzar(2_000)
            consulta.reconectar()
            runCurrent()

            // Sin la reconexión, la periódica habría salido a los 5000 ms.
            avanzar(4_999)
            assertEquals(listOf(CONSULTA to 0L, RECONEXION to 2_000L), empezadas)

            avanzar(1)
            assertEquals(
                listOf(CONSULTA to 0L, RECONEXION to 2_000L, CONSULTA to 7_000L),
                empezadas
            )
        }

    @Test
    fun `Consulta periódica · un aviso con la de reconexión en curso no la corta y sale después`() =
        runTest {
            val consulta = consulta(0, 2_000)
            correr(consulta)
            avanzar(1_000)
            consulta.reconectar()
            runCurrent()
            assertEquals(RECONEXION to 1_000L, empezadas.last())

            avanzar(500)
            consulta.avisar()
            runCurrent()
            assertEquals(listOf(CONSULTA to 0L, RECONEXION to 1_000L), empezadas)

            avanzar(1_500)
            assertEquals(emptyList<Pair<Origen, Long>>(), cortadas)
            assertEquals(listOf(CONSULTA to 0L, RECONEXION to 3_000L, EVENTO to 3_000L), terminadas)
            assertEquals(
                listOf(CONSULTA to 0L, RECONEXION to 1_000L, EVENTO to 3_000L),
                empezadas
            )
        }
}
