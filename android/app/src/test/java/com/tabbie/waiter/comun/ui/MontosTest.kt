// Change tk-14-pagos-solicitudes (TK-14) · El formateador único de montos (design D3 y D8, guía
// sección 6.1): "$", un espacio duro (U+00A0), los miles con punto, la coma decimal y siempre dos
// decimales, con redondeo HALF_UP.
// Cubre los bordes del plan: 0, 999,99, 1000, 1234567,5 y 0,005; y, del otro lado de cada borde de
// redondeo, 0,004 y 999,995. Más la escala del BigDecimal y el idioma del sistema, que no cambian
// el resultado.
package com.tabbie.waiter.comun.ui

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class MontosTest {
    private val nbsp = " "

    private fun formateado(monto: String) = formatearMonto(BigDecimal(monto))

    @Test
    fun `Borde de montos · 0 es $ 0,00`() {
        assertEquals("$${nbsp}0,00", formateado("0"))
    }

    @Test
    fun `Borde de montos · 999,99 es $ 999,99, sin separador de miles`() {
        assertEquals("$${nbsp}999,99", formateado("999.99"))
    }

    @Test
    fun `Borde de montos · 1000 da 1 000,00 con separador de miles`() {
        assertEquals("$${nbsp}1.000,00", formateado("1000"))
    }

    @Test
    fun `Borde de montos · 1234567,5 da 1 234 567,50`() {
        assertEquals("$${nbsp}1.234.567,50", formateado("1234567.5"))
    }

    @Test
    fun `Borde de redondeo · 0,005 sube a $ 0,01`() {
        assertEquals("$${nbsp}0,01", formateado("0.005"))
    }

    @Test
    fun `Borde de redondeo · 0,004 queda en $ 0,00`() {
        assertEquals("$${nbsp}0,00", formateado("0.004"))
    }

    @Test
    fun `Borde de redondeo · 999,995 sube a 1 000,00`() {
        assertEquals("$${nbsp}1.000,00", formateado("999.995"))
    }

    @Test
    fun `Montos · los de Pagos, 1500 y 150, con cualquier escala`() {
        assertEquals("$${nbsp}1.500,00", formateado("1500"))
        assertEquals("$${nbsp}1.500,00", formateado("1500.00"))
        assertEquals("$${nbsp}1.500,00", formateado("1.5E+3"))
        assertEquals("$${nbsp}150,00", formateado("150"))
    }

    @Test
    fun `Montos · el idioma del sistema no cambia el formato`() {
        val antes = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("$${nbsp}1.234.567,50", formateado("1234567.5"))
            Locale.setDefault(Locale.GERMANY)
            assertEquals("$${nbsp}1.234.567,50", formateado("1234567.5"))
        } finally {
            Locale.setDefault(antes)
        }
    }
}
