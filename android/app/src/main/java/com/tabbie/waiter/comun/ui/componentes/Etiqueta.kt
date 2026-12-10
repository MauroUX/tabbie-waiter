package com.tabbie.waiter.comun.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

/** Neutra para el medio de pago y "Cobrado"; Exito para "Pagado". */
enum class TipoDeEtiqueta { Neutra, Exito }

/** Etiqueta de la sección 4.7 de la guía. No se toca. */
@Composable
fun Etiqueta(
    texto: String,
    modifier: Modifier = Modifier,
    tipo: TipoDeEtiqueta = TipoDeEtiqueta.Neutra,
    @DrawableRes icono: Int? = null
) {
    val neutra = tipo == TipoDeEtiqueta.Neutra
    val fondo = if (neutra) Colores.superficie else Colores.exitoFondo
    val contenido = if (neutra) Colores.texto else Colores.textoExito
    Row(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .height(28.dp)
            .background(fondo, Formas.control)
            .then(
                if (neutra) {
                    Modifier.border(Medidas.grosorBorde, Colores.bordeControl, Formas.control)
                } else {
                    Modifier
                }
            )
            // La de éxito no tiene borde, pero ocupa el mismo lugar.
            .padding(
                horizontal = if (neutra) {
                    Medidas.espacio2
                } else {
                    Medidas.espacio2 +
                        Medidas.grosorBorde
                }
            ),
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icono != null) {
            Icon(
                painter = painterResource(icono),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = contenido
            )
        }
        Text(
            text = texto,
            color = contenido,
            style = Tipografia.chicoFuerte,
            maxLines = 1,
            softWrap = false
        )
    }
}
