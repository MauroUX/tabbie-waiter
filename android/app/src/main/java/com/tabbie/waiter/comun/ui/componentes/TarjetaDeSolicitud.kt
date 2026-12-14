package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

/**
 * La tarjeta de solicitud de cobro de la sección 5.5 de la guía. Recibe los textos ya formateados:
 * no sabe de solicitudes. Con [comensal] nulo es la variante sin comensal identificado: "Comensal sin
 * identificar", la explicación de DS-26 y "Confirmar pago" deshabilitado; "Eliminar" sigue disponible.
 *
 * [confirmarEnCurso] y [eliminarEnCurso] son el rótulo del botón mientras su acción corre ("Confirmando…",
 * "Actualizando…"); [confirmarHabilitado] y [eliminarHabilitado] los deshabilitan; [aviso] va dentro de
 * la tarjeta, arriba de "Confirmar pago" (guía 5.5). Con los valores por defecto se ve como en TK-14.
 */
@Composable
fun TarjetaDeSolicitud(
    comensal: String?,
    monto: String,
    medioDePago: String,
    propina: String?,
    alConfirmar: () -> Unit,
    alEliminar: () -> Unit,
    modifier: Modifier = Modifier,
    modificadorDeConfirmar: Modifier = Modifier,
    modificadorDeEliminar: Modifier = Modifier,
    confirmarEnCurso: String? = null,
    eliminarEnCurso: String? = null,
    confirmarHabilitado: Boolean = true,
    eliminarHabilitado: Boolean = true,
    aviso: (@Composable () -> Unit)? = null
) {
    // Como la maqueta (.solicitud .fila1): el botón arriba y a la derecha, con su área de 48 dp entera, y el
    // nombre alineado con él. Los márgenes negativos del CSS se resuelven sin ellos: la tarjeta no tiene
    // relleno arriba ni a la derecha en la fila 1, y el relleno va en cada parte.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Colores.superficieAgrupada, Formas.tarjeta)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = Medidas.espacio3,
                        top = Medidas.espacio3 + Medidas.espacio1,
                        end = Medidas.espacio2,
                        bottom = Medidas.espacio2
                    ),
                horizontalArrangement = Arrangement.spacedBy(Medidas.espacio1),
                verticalAlignment = Alignment.Top
            ) {
                if (comensal == null) {
                    Icon(
                        painter = painterResource(R.drawable.ic_person_off),
                        contentDescription = null,
                        modifier = Modifier.size(Medidas.icono),
                        tint = Colores.textoSecundario
                    )
                }
                Text(
                    text = comensal ?: stringResource(R.string.solicitud_sin_identificar),
                    color = Colores.texto,
                    style = Tipografia.cuerpoFuerte
                )
            }
            Boton(
                texto = stringResource(R.string.solicitud_eliminar),
                alTocar = alEliminar,
                modifier = modificadorDeEliminar,
                variante = VarianteDeBoton.DestructivoDeTexto,
                icono = R.drawable.ic_delete,
                fondoBase = Colores.superficieAgrupada,
                habilitado = eliminarHabilitado,
                enCurso = eliminarEnCurso
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = Medidas.espacio3,
                    end = Medidas.espacio3,
                    bottom = Medidas.espacio3
                ),
            verticalArrangement = Arrangement.spacedBy(Medidas.espacio2)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = monto, color = Colores.texto, style = Tipografia.monto)
                Etiqueta(texto = medioDePago)
            }
            if (propina != null) {
                Text(
                    text = stringResource(R.string.solicitud_propina, propina),
                    color = Colores.textoSecundario,
                    style = Tipografia.chico
                )
            }
            if (comensal == null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Medidas.espacio2),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_info),
                        contentDescription = null,
                        modifier = Modifier.size(Medidas.icono),
                        tint = Colores.texto
                    )
                    Text(
                        text = stringResource(R.string.solicitud_sin_comensal_explicacion),
                        color = Colores.texto,
                        style = Tipografia.chico
                    )
                }
            }
            aviso?.invoke()
            Boton(
                texto = stringResource(R.string.solicitud_confirmar_pago),
                alTocar = alConfirmar,
                modifier = modificadorDeConfirmar.fillMaxWidth(),
                habilitado = comensal != null && confirmarHabilitado,
                enCurso = confirmarEnCurso
            )
        }
    }
}
