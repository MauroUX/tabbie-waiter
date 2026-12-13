package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

enum class TipoDeAviso { Error, Exito, Informacion }

/**
 * El aviso de resultado en la tarjeta (guía, 4.10): un bloque con radio 8, un icono y el texto. El
 * tipo elige el fondo y el icono.
 */
@Composable
fun AvisoEnTarjeta(tipo: TipoDeAviso, texto: String, modifier: Modifier = Modifier) {
    val (fondo, icono, colorDelIcono) = when (tipo) {
        TipoDeAviso.Error -> Triple(Colores.errorFondo, R.drawable.ic_error, Colores.textoError)

        TipoDeAviso.Exito -> Triple(Colores.exitoFondo, R.drawable.ic_check, Colores.textoExito)

        TipoDeAviso.Informacion ->
            Triple(Colores.superficieAgrupada, R.drawable.ic_info, Colores.texto)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(Formas.control)
            .background(fondo)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(Medidas.espacio3),
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio2),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            painter = painterResource(icono),
            contentDescription = null,
            modifier = Modifier.size(Medidas.icono),
            tint = colorDelIcono
        )
        Text(
            text = texto,
            color = Colores.texto,
            style = Tipografia.chico,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/**
 * El aviso al pie (guía, 4.10): una franja inversa de lado a lado, de 48 dp como mínimo, sin
 * botones.
 */
@Composable
fun AvisoAlPie(texto: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Medidas.altoControl)
            .background(Colores.superficieInversa)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = Medidas.espacio4, vertical = Medidas.espacio3),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = texto, color = Colores.textoSobreColor, style = Tipografia.cuerpo)
    }
}
