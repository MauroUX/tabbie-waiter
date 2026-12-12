// Change tk-09-ordenes (TK-09) · Las muestras de BarraLateral e ItemDeBarraLateral
// (sistema-de-diseno.md, sección 4.6): el logo arriba y los ítems "Órdenes" y "Pagos", con uno activo.
// La insignia de "Pagos" llega con TK-14.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.R

@Composable
private fun BarraDeMuestra(ordenesActiva: Boolean) {
    Muestra {
        BarraLateral(Modifier.height(280.dp)) {
            ItemDeBarraLateral(
                icono = R.drawable.ic_receipt_long,
                rotulo = "Órdenes",
                activo = ordenesActiva,
                alTocar = {}
            )
            ItemDeBarraLateral(
                icono = R.drawable.ic_payments,
                rotulo = "Pagos",
                activo = !ordenesActiva,
                alTocar = {}
            )
        }
    }
}

@Preview
@Composable
fun BarraLateralOrdenesActiva() {
    BarraDeMuestra(ordenesActiva = true)
}

@Preview
@Composable
fun BarraLateralPagosActiva() {
    BarraDeMuestra(ordenesActiva = false)
}
