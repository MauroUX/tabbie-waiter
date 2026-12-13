// Change tk-14-pagos-solicitudes (TK-14) · Las muestras de TarjetaDeSolicitud (sistema-de-diseno.md,
// sección 5.5; design D8): con comensal (Carla, $ 1.000,00 en efectivo), con propina (Gonzalo,
// $ 1.500,00 por POS, propina $ 150,00) y sin comensal identificado ($ 500,00 en efectivo), como en
// P-04 y P-05. El ancho es el del cuerpo de una tarjeta de la grilla a 960 dp.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.comun.ui.formatearMonto
import java.math.BigDecimal

private val anchoDeTarjeta = Modifier.width(251.dp)

@Preview
@Composable
fun TarjetaDeSolicitudConComensal() {
    Muestra {
        TarjetaDeSolicitud(
            comensal = "Carla",
            monto = formatearMonto(BigDecimal("1000")),
            medioDePago = "Efectivo",
            propina = null,
            alConfirmar = {},
            alEliminar = {},
            modifier = anchoDeTarjeta
        )
    }
}

@Preview
@Composable
fun TarjetaDeSolicitudConPropina() {
    Muestra {
        TarjetaDeSolicitud(
            comensal = "Gonzalo",
            monto = formatearMonto(BigDecimal("1500")),
            medioDePago = "POS",
            propina = formatearMonto(BigDecimal("150")),
            alConfirmar = {},
            alEliminar = {},
            modifier = anchoDeTarjeta
        )
    }
}

@Preview
@Composable
fun TarjetaDeSolicitudSinComensal() {
    Muestra {
        TarjetaDeSolicitud(
            comensal = null,
            monto = formatearMonto(BigDecimal("500")),
            medioDePago = "Efectivo",
            propina = null,
            alConfirmar = {},
            alEliminar = {},
            modifier = anchoDeTarjeta
        )
    }
}
