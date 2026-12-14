// Change tk-10-tarjeta-y-cronometro (TK-10) · Las muestras de LineaDePagado (sistema-de-diseno.md,
// sección 5.1, DS-24; design D8): lo pagado de la mesa 4 ($ 2.000,00 de $ 5.000,00), la mesa 1 sin
// nada pagado ($ 0,00 de $ 3.000,00) y la mesa 3 saldada ($ 8.400,00 de $ 8.400,00), como en O-08 y
// O-10. "Sin consumo" no es de este componente: lo dibuja la tarjeta en su lugar.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.comun.ui.formatearMonto
import java.math.BigDecimal

@Composable
private fun LineaDeMuestra(pagado: String, total: String) {
    Muestra {
        LineaDePagado(
            pagado = formatearMonto(BigDecimal(pagado)),
            total = formatearMonto(BigDecimal(total))
        )
    }
}

@Preview
@Composable
fun LineaDePagadoParcial() {
    LineaDeMuestra("2000", "5000")
}

@Preview
@Composable
fun LineaDePagadoSinPagos() {
    LineaDeMuestra("0", "3000")
}

@Preview
@Composable
fun LineaDePagadoCompleta() {
    LineaDeMuestra("8400", "8400")
}
