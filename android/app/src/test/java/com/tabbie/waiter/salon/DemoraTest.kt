// Change tk-10-tarjeta-y-cronometro (TK-10) · Las reglas del cronómetro de demora
// (salon/Demora.kt, design D3, D4 y D6), sin interfaz y con instantes literales.
// Cubre: HU-02.c5 (con los umbrales 60, 120 y 180 s, un caso a cada lado de cada borde: 60 y 61,
// 120 y 121, 180 y 181, con el tiempo que dice la píldora), HU-02.h3 (con todo en cocina, el
// inicio es el confirmedAt más antiguo; un cancelado más antiguo no cuenta) y los bordes: los
// segundos truncados, el tiempo negativo, los umbrales desordenados, en 0, negativos y los valores
// por defecto (300, 420 y 600 s), la mesa sin pedidos que cuenten, el formato mm:ss y h:mm:ss, y
// la fase del parpadeo (D6).
package com.tabbie.waiter.salon

import com.tabbie.waiter.comun.ui.componentes.NivelDeDemora
import com.tabbie.waiter.salon.MesasDePrueba.cancelado
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.enCocina
import com.tabbie.waiter.salon.MesasDePrueba.item
import java.math.BigDecimal
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoraTest {
    /** La hora T de los scenarios: un segundo par. */
    private val t: Instant = Instant.parse("2026-12-08T21:00:00Z")

    private val umbralesDelRestaurante1 = Umbrales(amarillo = 60, rojo = 120, rojoParpadeante = 180)

    private fun mas(segundos: Long): Instant = t.plusSeconds(segundos)

    /**
     * La mesa 1 de HU-02.c5: un pedido en cocina con confirmedAt en T (el más antiguo) y otro
     * confirmado 30 s después, sin saldar.
     */
    private val mesa1 = MesaActiva(
        numero = 1,
        sesionDeMesaId = 101,
        pedidos = listOf(
            enCocina(101, item(1011, 1, "Provoleta", "Entradas")).copy(confirmadoEn = t),
            confirmado(102, item(1021, 2, "Limonada", "Bebidas")).copy(confirmadoEn = mas(30))
        ),
        total = BigDecimal("4500.00"),
        pagado = BigDecimal("0.00"),
        umbrales = umbralesDelRestaurante1
    )

    /**
     * A T + [segundos], la demora de la mesa 1 es [segundos] en [nivel] y la píldora dice
     * [texto].
     */
    private fun aLos(segundos: Long, nivel: NivelDeDemora, texto: String) {
        assertEquals(Demora(segundos, nivel), mesa1.demora(mas(segundos)))
        assertEquals(nivel, nivelDeDemora(segundos, umbralesDelRestaurante1))
        assertEquals(texto, formatearCronometro(segundos))
    }

    // ---------- HU-02.c5 · cada lado de cada borde ----------

    @Test
    fun `HU-02_c5 · a T + 60 s la píldora dice 01_00 en el nivel 0`() {
        aLos(60, NivelDeDemora.EN_TIEMPO, "01:00")
    }

    @Test
    fun `HU-02_c5 · a T + 61 s la píldora dice 01_01 en el nivel 1`() {
        aLos(61, NivelDeDemora.AMARILLO, "01:01")
    }

    @Test
    fun `HU-02_c5 · a T + 120 s la píldora dice 02_00 en el nivel 1`() {
        aLos(120, NivelDeDemora.AMARILLO, "02:00")
    }

    @Test
    fun `HU-02_c5 · a T + 121 s la píldora dice 02_01 en el nivel 2`() {
        aLos(121, NivelDeDemora.ROJO, "02:01")
    }

    @Test
    fun `HU-02_c5 · a T + 180 s la píldora dice 03_00 en el nivel 2`() {
        aLos(180, NivelDeDemora.ROJO, "03:00")
    }

    @Test
    fun `HU-02_c5 · a T + 181 s la píldora dice 03_01 en el nivel 3`() {
        aLos(181, NivelDeDemora.ROJO_PARPADEANTE, "03:01")
    }

    @Test
    fun `HU-02_c5 · el inicio es el confirmedAt más antiguo, el del pedido en cocina`() {
        assertEquals(t, mesa1.inicioDeDemora())
    }

    @Test
    fun `HU-02_c5 · un cancelado con un confirmedAt más antiguo no cambia el tiempo`() {
        val conCancelado = mesa1.copy(
            pedidos = mesa1.pedidos +
                cancelado(103, item(1031, 1, "Flan casero", "Postres")).copy(
                    confirmadoEn = t.minusSeconds(600)
                )
        )

        assertEquals(t, conCancelado.inicioDeDemora())
        assertEquals(Demora(61, NivelDeDemora.AMARILLO), conCancelado.demora(mas(61)))

        // Control positivo: el mismo pedido, en cocina, sí lo cambia.
        val conOtroEnCocina = mesa1.copy(
            pedidos = mesa1.pedidos +
                enCocina(103, item(1031, 1, "Flan casero", "Postres")).copy(
                    confirmadoEn = t.minusSeconds(600)
                )
        )
        assertEquals(t.minusSeconds(600), conOtroEnCocina.inicioDeDemora())
    }

    @Test
    fun `HU-02_c5 · una mesa sin pedidos confirmados ni en cocina no tiene demora`() {
        val soloCancelados = mesa1.copy(
            pedidos = listOf(
                cancelado(103, item(1031, 1, "Flan casero", "Postres")).copy(confirmadoEn = t)
            )
        )
        val sinPedidos = mesa1.copy(pedidos = emptyList())

        listOf(soloCancelados, sinPedidos).forEach { mesa ->
            assertNull(mesa.inicioDeDemora())
            assertNull(mesa.demora(mas(600)))
        }
        // Control positivo: la mesa 1 a la misma hora sí tiene demora.
        assertEquals(Demora(600, NivelDeDemora.ROJO_PARPADEANTE), mesa1.demora(mas(600)))
    }

    @Test
    fun `HU-02_c5 · un pedido sin confirmedAt no cuenta para el inicio`() {
        val sinFecha = mesa1.copy(
            pedidos = listOf(
                enCocina(101, item(1011, 1, "Provoleta", "Entradas")),
                confirmado(102, item(1021, 2, "Limonada", "Bebidas")).copy(confirmadoEn = mas(30))
            )
        )
        val ningunoConFecha = mesa1.copy(
            pedidos = listOf(enCocina(101, item(1011, 1, "Provoleta", "Entradas")))
        )

        assertEquals(mas(30), sinFecha.inicioDeDemora())
        assertNull(ningunoConFecha.inicioDeDemora())
        assertNull(ningunoConFecha.demora(mas(600)))
    }

    // ---------- HU-02.h3 ----------

    /** La mesa 3 de HU-02.h3: dos pedidos en cocina, saldo pendiente. */
    private val mesa3 = MesaActiva(
        numero = 3,
        sesionDeMesaId = 103,
        pedidos = listOf(
            enCocina(301, item(3011, 3, "Empanada de carne", "Entradas")).copy(
                confirmadoEn = mas(300)
            ),
            enCocina(302, item(3021, 2, "Bife de chorizo", "Principales")).copy(confirmadoEn = t)
        ),
        total = BigDecimal("8400.00"),
        pagado = BigDecimal("3000.00"),
        umbrales = Umbrales(amarillo = 600, rojo = 1200, rojoParpadeante = 1800)
    )

    @Test
    fun `HU-02_h3 · con todo en cocina cuenta desde el confirmedAt más antiguo, 18_30 y 18_31`() {
        assertEquals(t, mesa3.inicioDeDemora())
        assertEquals(Demora(1110, NivelDeDemora.AMARILLO), mesa3.demora(mas(1110)))
        assertEquals("18:30", formatearCronometro(1110))
        assertEquals(Demora(1111, NivelDeDemora.AMARILLO), mesa3.demora(mas(1111)))
        assertEquals("18:31", formatearCronometro(1111))
    }

    // ---------- Bordes del tiempo ----------

    @Test
    fun `Borde de los segundos · 60,999 s se truncan a 60 y siguen en el nivel 0`() {
        assertEquals(Demora(60, NivelDeDemora.EN_TIEMPO), mesa1.demora(mas(60).plusMillis(999)))
    }

    @Test
    fun `Borde de los segundos · 61,000 s son 61 y pasan al nivel 1`() {
        assertEquals(Demora(61, NivelDeDemora.AMARILLO), mesa1.demora(mas(61)))
    }

    @Test
    fun `Borde del signo · un tiempo negativo se muestra 00_00 en el nivel 0`() {
        val demora = mesa1.demora(t.minusSeconds(5))

        assertEquals(NivelDeDemora.EN_TIEMPO, demora?.nivel)
        assertEquals("00:00", formatearCronometro(demora?.segundos ?: Long.MIN_VALUE))
        assertEquals("00:00", formatearCronometro(-5))
        assertEquals(NivelDeDemora.EN_TIEMPO, nivelDeDemora(-5, umbralesDelRestaurante1))
    }

    @Test
    fun `Borde del signo · 0 s es 00_00 en el nivel 0`() {
        assertEquals(Demora(0, NivelDeDemora.EN_TIEMPO), mesa1.demora(t))
        assertEquals("00:00", formatearCronometro(0))
    }

    // ---------- Bordes de los umbrales ----------

    @Test
    fun `Borde de umbrales · desordenados, amarillo 180 y rojo 120, a los 121 s es rojo`() {
        val desordenados = Umbrales(amarillo = 180, rojo = 120, rojoParpadeante = 600)

        assertEquals(NivelDeDemora.EN_TIEMPO, nivelDeDemora(120, desordenados))
        assertEquals(NivelDeDemora.ROJO, nivelDeDemora(121, desordenados))
        // Superó también el amarillo, y no vuelve a él: gana el más alto superado.
        assertEquals(NivelDeDemora.ROJO, nivelDeDemora(181, desordenados))
        assertEquals(NivelDeDemora.ROJO, nivelDeDemora(600, desordenados))
        assertEquals(NivelDeDemora.ROJO_PARPADEANTE, nivelDeDemora(601, desordenados))
    }

    @Test
    fun `Borde de umbrales · al revés, con el tercero en 100, a los 101 s es rojo parpadeante`() {
        val alReves = Umbrales(amarillo = 300, rojo = 200, rojoParpadeante = 100)

        assertEquals(NivelDeDemora.EN_TIEMPO, nivelDeDemora(100, alReves))
        assertEquals(NivelDeDemora.ROJO_PARPADEANTE, nivelDeDemora(101, alReves))
        assertEquals(NivelDeDemora.ROJO_PARPADEANTE, nivelDeDemora(301, alReves))
    }

    @Test
    fun `Borde de umbrales · un umbral en 0 no cuenta`() {
        val amarilloEnCero = Umbrales(amarillo = 0, rojo = 120, rojoParpadeante = 180)

        assertEquals(NivelDeDemora.EN_TIEMPO, nivelDeDemora(1, amarilloEnCero))
        assertEquals(NivelDeDemora.EN_TIEMPO, nivelDeDemora(120, amarilloEnCero))
        // Control positivo: los otros dos siguen contando.
        assertEquals(NivelDeDemora.ROJO, nivelDeDemora(121, amarilloEnCero))
        assertEquals(NivelDeDemora.ROJO_PARPADEANTE, nivelDeDemora(181, amarilloEnCero))
        assertEquals(
            NivelDeDemora.EN_TIEMPO,
            nivelDeDemora(100_000, Umbrales(amarillo = 0, rojo = 0, rojoParpadeante = 0))
        )
    }

    @Test
    fun `Borde de umbrales · un umbral negativo no cuenta`() {
        val negativos = Umbrales(amarillo = -5, rojo = 120, rojoParpadeante = -1)

        assertEquals(NivelDeDemora.EN_TIEMPO, nivelDeDemora(1, negativos))
        assertEquals(NivelDeDemora.EN_TIEMPO, nivelDeDemora(120, negativos))
        // Control positivo: el rojo, que es positivo, sí cuenta.
        assertEquals(NivelDeDemora.ROJO, nivelDeDemora(121, negativos))
        assertEquals(NivelDeDemora.ROJO, nivelDeDemora(100_000, negativos))
    }

    @Test
    fun `Borde de umbrales · por defecto son 300, 420 y 600 s, con un caso a cada lado`() {
        val porDefecto = Umbrales()

        assertEquals(Umbrales(amarillo = 300, rojo = 420, rojoParpadeante = 600), porDefecto)
        assertEquals(NivelDeDemora.EN_TIEMPO, nivelDeDemora(300, porDefecto))
        assertEquals(NivelDeDemora.AMARILLO, nivelDeDemora(301, porDefecto))
        assertEquals(NivelDeDemora.AMARILLO, nivelDeDemora(420, porDefecto))
        assertEquals(NivelDeDemora.ROJO, nivelDeDemora(421, porDefecto))
        assertEquals(NivelDeDemora.ROJO, nivelDeDemora(600, porDefecto))
        assertEquals(NivelDeDemora.ROJO_PARPADEANTE, nivelDeDemora(601, porDefecto))
    }

    // ---------- Bordes del formato ----------

    @Test
    fun `Borde del formato · 3599 s es 59_59`() {
        assertEquals("59:59", formatearCronometro(3599))
    }

    @Test
    fun `Borde del formato · 3600 s es 1_00_00`() {
        assertEquals("1:00:00", formatearCronometro(3600))
    }

    @Test
    fun `Formato del cronómetro · minutos y segundos con dos cifras, y horas sin tope`() {
        assertEquals("01:05", formatearCronometro(65))
        assertEquals("09:59", formatearCronometro(599))
        assertEquals("1:05:12", formatearCronometro(3912))
        assertEquals("10:00:00", formatearCronometro(36_000))
    }

    // ---------- Fase del parpadeo (D6) ----------

    @Test
    fun `Fase del parpadeo · un segundo par es la fase base`() {
        assertFalse(esFaseAlterna(t))
        assertFalse(esFaseAlterna(mas(2)))
        assertFalse(esFaseAlterna(mas(2).plusMillis(999)))
    }

    @Test
    fun `Fase del parpadeo · un segundo impar es la fase alterna`() {
        assertTrue(esFaseAlterna(mas(1)))
        assertTrue(esFaseAlterna(mas(1).plusMillis(999)))
        assertTrue(esFaseAlterna(mas(181)))
    }
}
