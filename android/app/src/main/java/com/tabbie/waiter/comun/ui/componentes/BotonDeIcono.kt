package com.tabbie.waiter.comun.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas

/** Botón de icono de 48 dp, de la sección 4.2 de la guía. */
@Composable
fun BotonDeIcono(
    @DrawableRes icono: Int,
    descripcion: String,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    interacciones: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val presionado by interacciones.collectIsPressedAsState()
    val conFoco by interacciones.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(Medidas.areaTactil)
            .clickable(
                interactionSource = interacciones,
                indication = null,
                enabled = habilitado,
                role = Role.Button,
                onClick = alTocar
            ),
        contentAlignment = Alignment.Center
    ) {
        // El círculo de 40 dp de la guía: gris al presionar, y el anillo de foco alrededor.
        Box(
            Modifier
                .size(40.dp)
                .anilloDeFoco(conFoco, 20.dp)
                .then(
                    if (presionado && habilitado) {
                        Modifier.background(Colores.seleccion, Formas.pildora)
                    } else {
                        Modifier
                    }
                )
        )
        Icon(
            painter = painterResource(icono),
            contentDescription = descripcion,
            modifier = Modifier.size(Medidas.icono),
            tint = if (habilitado) Colores.texto else Colores.deshabilitadoTexto
        )
    }
}
