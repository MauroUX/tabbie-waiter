package com.tabbie.waiter.cobros

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.componentes.DialogoDeConfirmacion
import com.tabbie.waiter.comun.ui.componentes.ParDeDialogo
import com.tabbie.waiter.comun.ui.formatearMonto
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Tipografia
import java.math.BigDecimal

/**
 * El diálogo "¿Confirmar el pago de la mesa N?" (P-07 y P-08, DS-31, guía 4.8): los datos de la
 * solicitud tal como estaban al tocar. Sin propina, "Propina" dice `$ 0,00` y el total es el `amount`.
 */
@Composable
fun DialogoConfirmarPago(
    dialogo: DialogoDePago,
    mesa: Int,
    alConfirmar: () -> Unit,
    alVolver: () -> Unit
) {
    val solicitud = dialogo.solicitud
    DialogoDeConfirmacion(
        titulo = stringResource(R.string.pagos_dialogo_titulo, mesa),
        accion = stringResource(R.string.solicitud_confirmar_pago),
        alConfirmar = alConfirmar,
        alVolver = alVolver,
        enCurso = if (dialogo.confirmando) stringResource(R.string.pagos_confirmando) else null
    ) {
        ParDeDialogo(
            rotulo = stringResource(R.string.pagos_dialogo_comensal),
            valor = solicitud.nombreParaMostrar()
        )
        ParDeDialogo(
            rotulo = stringResource(R.string.pagos_dialogo_monto),
            valor = formatearMonto(solicitud.montoAMostrar())
        )
        ParDeDialogo(
            rotulo = stringResource(R.string.pagos_dialogo_propina),
            valor = formatearMonto(solicitud.propina() ?: BigDecimal.ZERO)
        )
        ParDeDialogo(
            rotulo = stringResource(R.string.pagos_dialogo_total),
            valor = formatearMonto(solicitud.monto)
        )
        ParDeDialogo(
            rotulo = stringResource(R.string.pagos_dialogo_tipo_de_pago),
            valor = solicitud.medioDePago().texto()
        )
        Text(
            text = stringResource(R.string.pagos_dialogo_linea),
            modifier = Modifier.align(Alignment.End),
            color = Colores.textoSecundario,
            style = Tipografia.chico
        )
    }
}
