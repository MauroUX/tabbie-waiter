package com.tabbie.waiter.comun.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

/** Un icono de 20 dp y el [texto] en `chico`, que pasa a otra línea sin cortarse (guía, 3.1). */
@Composable
fun DatoConIcono(
    @DrawableRes icono: Int,
    texto: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio2),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            painter = painterResource(icono),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = color
        )
        Text(
            text = texto,
            color = color,
            style = Tipografia.chico,
            modifier = Modifier.weight(1f)
        )
    }
}
