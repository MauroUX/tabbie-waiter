// Change tk-10-tarjeta-y-cronometro (TK-10) · Las reglas de la mesa saldada y del tiempo de
// ocupación (salon/Demora.kt, design D5 y D7), sin interfaz y con instantes literales.
// Cubre: HU-02.h4 (saldada con los dos lados de la tolerancia de $ 0,01: con total 8400,00,
// pagado 8399,99 sí y 8399,98 no; saldada no tiene demora) y los bordes: total nulo (no está
// saldada), total 0 (sí), pagado nulo (cuenta como 0) y los minutos de ocupación truncados a cada
// lado de 60 s y de 3600 s, y con la hora de la tablet atrasada (D5).
package com.tabbie.waiter.salon

import com.tabbie.waiter.comun.ui.componentes.NivelDeDemora
import com.tabbie.waiter.salon.MesasDePrueba.enCocina
import com.tabbie.waiter.salon.MesasDePrueba.item
import java.math.BigDecimal
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasDeLaTarjetaTest {
    private val t: Instant = Instant.parse("2026-12-08T21:00:00Z")

    /** La mesa 3 de HU-02.h4: todo en cocina desde T, en el nivel 1 a las T + 1110 s. */
    private fun mesa3(total: String?, pagado: String?) = MesaActiva(
        numero = 3,
        sesionDeMesaId = 103,
        pedidos = listOf(
            enCocina(301, item(3011, 3, "Empanada de carne", "Entradas")).copy(confirmadoEn = t)
        ),
        total = total?.let { BigDecimal(it) },
        pagado = pagado?.let { BigDecimal(it) },
        ocupadaDesde = t.minusSeconds(65 * 60),
        umbrales = Umbrales(amarillo = 600, rojo = 1200, rojoParpadeante = 1800)
    )

    // ---------- HU-02.h4 ----------

    @Test
    fun `HU-02_h4 · con total 8400,00 y pagado 8399,99 la mesa está saldada`() {
        assertTrue(mesa3("8400.00", "8399.99").estaSaldada())
    }

    @Test
    fun `HU-02_h4 · con total 8400,00 y pagado 8399,98 la mesa no está saldada`() {
        assertFalse(mesa3("8400.00", "8399.98").estaSaldada())
    }

    @Test
    fun `HU-02_h4 · al pagar el total la demora desaparece y antes estaba en el nivel 1`() {
        val antes = mesa3("8400.00", "3000.00")
        val despues = mesa3("8400.00", "8400.00")

        // Control positivo: sin saldar, la demora está.
        assertFalse(antes.estaSaldada())
        assertEquals(Demora(1110, NivelDeDemora.AMARILLO), antes.demora(t.plusSeconds(1110)))

        assertTrue(despues.estaSaldada())
        assertNull(despues.demora(t.plusSeconds(1110)))
        // La ocupación no depende de la demora.
        assertEquals(65L, minutosDeOcupacion(despues.ocupadaDesde ?: t, t))
    }

    @Test
    fun `HU-02_h4 · con 8399,99 no tiene demora y con 8399,98 sí`() {
        assertNull(mesa3("8400.00", "8399.99").demora(t.plusSeconds(1110)))
        assertEquals(
            Demora(1110, NivelDeDemora.AMARILLO),
            mesa3("8400.00", "8399.98").demora(t.plusSeconds(1110))
        )
    }

    // ---------- Bordes de la mesa saldada (D7) ----------

    @Test
    fun `Borde de saldada · pagado mayor que el total está saldada`() {
        assertTrue(mesa3("8400.00", "9000.00").estaSaldada())
    }

    @Test
    fun `Borde de saldada · sin total no está saldada, aunque haya pagado`() {
        assertFalse(mesa3(null, "100.00").estaSaldada())
        assertFalse(mesa3(null, null).estaSaldada())
        // Sin total, la demora sigue.
        assertEquals(
            Demora(1110, NivelDeDemora.AMARILLO),
            mesa3(null, "100.00").demora(t.plusSeconds(1110))
        )
    }

    @Test
    fun `Borde de saldada · con total 0,00 está saldada y no tiene demora`() {
        assertTrue(mesa3("0.00", "0.00").estaSaldada())
        assertTrue(mesa3("0", null).estaSaldada())
        assertNull(mesa3("0.00", null).demora(t.plusSeconds(1110)))
    }

    @Test
    fun `Borde de saldada · sin pagado cuenta como 0 y no está saldada con total 5000`() {
        assertFalse(mesa3("5000.00", null).estaSaldada())
        // Control positivo: con lo pagado igual al total, sí.
        assertTrue(mesa3("5000.00", "5000.00").estaSaldada())
    }

    // ---------- Bordes del tiempo de ocupación (D5) ----------

    @Test
    fun `Borde de ocupación · 59 s son 0 minutos`() {
        assertEquals(0L, minutosDeOcupacion(t, t.plusSeconds(59)))
    }

    @Test
    fun `Borde de ocupación · 60 s son 1 minuto`() {
        assertEquals(1L, minutosDeOcupacion(t, t.plusSeconds(60)))
    }

    @Test
    fun `Borde de ocupación · 3599 s son 59 minutos`() {
        assertEquals(59L, minutosDeOcupacion(t, t.plusSeconds(3599)))
    }

    @Test
    fun `Borde de ocupación · 3600 s son 60 minutos`() {
        assertEquals(60L, minutosDeOcupacion(t, t.plusSeconds(3600)))
    }

    @Test
    fun `Borde de ocupación · con la tablet atrasada 30 s son 0 minutos`() {
        assertEquals(0L, minutosDeOcupacion(t, t.minusSeconds(30)))
    }

    @Test
    fun `Ocupación · 25 min y 1 h 05 min, truncados`() {
        assertEquals(25L, minutosDeOcupacion(t.minusSeconds(25 * 60), t))
        assertEquals(25L, minutosDeOcupacion(t.minusSeconds(25 * 60 + 59), t))
        assertEquals(65L, minutosDeOcupacion(t.minusSeconds(65 * 60), t))
    }
}
