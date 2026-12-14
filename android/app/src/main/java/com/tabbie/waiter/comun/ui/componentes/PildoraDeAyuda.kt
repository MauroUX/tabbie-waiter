package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

/** La píldora "Pide ayuda" (guía, 5.3): superficie inversa, 32 dp de alto, icono y texto blancos. */
@Composable
fun PildoraDeAyuda(modifier: Modifier = Modifier) {
    val descripcion = stringResource(R.string.tarjeta_pedido_de_ayuda)
    Row(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = descripcion }
            .height(32.dp)
            .clip(Formas.pildora)
            .background(Colores.superficieInversa)
            .padding(horizontal = Medidas.espacio3),
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_support_agent),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = Colores.textoSobreColor
        )
        Text(
            text = stringResource(R.string.tarjeta_pide_ayuda),
            color = Colores.textoSobreColor,
            style = Tipografia.chicoFuerte
        )
    }
}
