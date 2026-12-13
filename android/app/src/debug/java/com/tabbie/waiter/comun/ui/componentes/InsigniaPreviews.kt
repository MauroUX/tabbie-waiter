// Change tk-14-pagos-solicitudes (TK-14) · Las muestras de Insignia (sistema-de-diseno.md, sección
// 4.6; design D8): con 1, con 99 y con 100 ("99+"), y la barra lateral con "Pagos" activa y la
// insignia en 3, como en P-04. Con 0 no se dibuja, así que no tiene muestra.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.R

@Preview
@Composable
fun InsigniaUna() {
    Muestra {
        Insignia(cantidad = 1, descripcion = "1 solicitud de cobro")
    }
}

@Preview
@Composable
fun InsigniaNoventaYNueve() {
    Muestra {
        Insignia(cantidad = 99, descripcion = "99 solicitudes de cobro")
    }
}

@Preview
@Composable
fun InsigniaCien() {
    Muestra {
        Insignia(cantidad = 100, descripcion = "100 solicitudes de cobro")
    }
}

@Preview
@Composable
fun BarraLateralPagosConInsignia() {
    Muestra {
        BarraLateral(Modifier.height(280.dp)) {
            ItemDeBarraLateral(
                icono = R.drawable.ic_receipt_long,
                rotulo = "Órdenes",
                activo = false,
                alTocar = {}
            )
            ItemDeBarraLateral(
                icono = R.drawable.ic_payments,
                rotulo = "Pagos",
                activo = true,
                alTocar = {},
                insignia = 3,
                descripcionDeInsignia = "3 solicitudes de cobro"
            )
        }
    }
}
