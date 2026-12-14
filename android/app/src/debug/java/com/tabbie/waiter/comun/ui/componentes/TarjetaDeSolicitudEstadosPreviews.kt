// Change tk-15-confirmar-o-eliminar (TK-15) · Las muestras de los estados nuevos de
// TarjetaDeSolicitud (design D7; sistema-de-diseno.md, secciones 4.10 y 5.5), con la solicitud de
// Gonzalo ($ 1.500,00 por POS, propina $ 150,00) como en P-08, P-08b y P-10, y la de Carla
// ($ 1.000,00 en efectivo) como en P-06: confirmando, actualizando la confirmación, eliminando,
// actualizando la eliminación y con el aviso de error arriba de "Confirmar pago". El ancho es el del
// cuerpo de una tarjeta de la grilla a 960 dp, como en TarjetaDeSolicitudPreviews.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.comun.ui.formatearMonto
import java.math.BigDecimal

private val anchoDeTarjeta = Modifier.width(251.dp)

/** La de Gonzalo, con propina, en el estado que dicen los parámetros. */
@Composable
private fun DeGonzalo(
    confirmarEnCurso: String? = null,
    eliminarHabilitado: Boolean = true,
    aviso: (@Composable () -> Unit)? = null
) {
    Muestra {
        TarjetaDeSolicitud(
            comensal = "Gonzalo",
            monto = formatearMonto(BigDecimal("1500")),
            medioDePago = "POS",
            propina = formatearMonto(BigDecimal("150")),
            alConfirmar = {},
            alEliminar = {},
            modifier = anchoDeTarjeta,
            confirmarEnCurso = confirmarEnCurso,
            eliminarHabilitado = eliminarHabilitado,
            aviso = aviso
        )
    }
}

/** La de Carla, sin propina, con "Eliminar" en curso con [rotulo]. */
@Composable
private fun DeCarlaEliminando(rotulo: String) {
    Muestra {
        TarjetaDeSolicitud(
            comensal = "Carla",
            monto = formatearMonto(BigDecimal("1000")),
            medioDePago = "Efectivo",
            propina = null,
            alConfirmar = {},
            alEliminar = {},
            modifier = anchoDeTarjeta,
            eliminarEnCurso = rotulo,
            confirmarHabilitado = false
        )
    }
}

@Preview
@Composable
fun TarjetaDeSolicitudConfirmando() {
    DeGonzalo(confirmarEnCurso = "Confirmando…", eliminarHabilitado = false)
}

@Preview
@Composable
fun TarjetaDeSolicitudActualizandoConfirmacion() {
    DeGonzalo(confirmarEnCurso = "Actualizando…", eliminarHabilitado = false)
}

@Preview
@Composable
fun TarjetaDeSolicitudEliminando() {
    DeCarlaEliminando("Eliminando…")
}

@Preview
@Composable
fun TarjetaDeSolicitudActualizandoEliminacion() {
    DeCarlaEliminando("Actualizando…")
}

@Preview
@Composable
fun TarjetaDeSolicitudConAvisoDeError() {
    DeGonzalo(
        aviso = {
            AvisoEnTarjeta(
                TipoDeAviso.Error,
                "No se pudo confirmar el pago, y la solicitud sigue pendiente. Puedes volver a " +
                    "intentar.",
                Modifier
            )
        }
    )
}
