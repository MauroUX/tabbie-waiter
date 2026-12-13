package com.tabbie.waiter.comun.ui

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private const val ESPACIO_DURO = "\u00A0"

/**
 * El único formateador de montos (guía, 6.1): "$", un espacio duro (U+00A0), punto para los miles,
 * coma para los decimales y siempre dos decimales, con redondeo HALF_UP. No depende del idioma del
 * sistema.
 */
fun formatearMonto(monto: BigDecimal): String {
    val simbolos = DecimalFormatSymbols(Locale.ROOT).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    val formato = DecimalFormat("#,##0.00", simbolos).apply { roundingMode = RoundingMode.HALF_UP }
    return "$$ESPACIO_DURO${formato.format(monto)}"
}
