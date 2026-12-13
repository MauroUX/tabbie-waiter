package com.tabbie.waiter.comun.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

private val altoDelItem = 64.dp
private val anchoDeLaPildora = 56.dp
private val altoDeLaPildora = 32.dp
private val altoDelLogo = 40.dp

/** La barra lateral de la sección 4.6 de la guía: blanca, de 80 dp, de alto completo y con un divisor a la derecha. */
@Composable
fun BarraLateral(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Row(modifier.width(Medidas.anchoBarraLateral).fillMaxHeight()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Colores.superficie)
                .padding(top = Medidas.espacio4),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.logo_tabbie),
                contentDescription = stringResource(R.string.logo_descripcion),
                modifier = Modifier.size(altoDelLogo)
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = Medidas.espacio6),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = contenido
            )
        }
        Box(
            Modifier
                .width(Medidas.grosorBorde)
                .fillMaxHeight()
                .background(Colores.divisor)
        )
    }
}

/** Un ítem de 80 × 64 dp: icono sobre rótulo. El activo lleva la píldora y la marca del borde izquierdo. */
@Composable
fun ItemDeBarraLateral(
    @DrawableRes icono: Int,
    rotulo: String,
    activo: Boolean,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    insignia: Int = 0,
    descripcionDeInsignia: String? = null
) {
    val color = if (activo) Colores.texto else Colores.textoSecundario
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = altoDelItem)
            .padding(vertical = Medidas.espacio1)
            .selectable(selected = activo, role = Role.Tab, onClick = alTocar)
    ) {
        if (activo) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(Medidas.grosorIndicador)
                    .height(altoDeLaPildora)
                    .background(Colores.marca)
            )
        }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Medidas.espacio1)
        ) {
            Box(Modifier.size(anchoDeLaPildora, altoDeLaPildora)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(Formas.pildora)
                        .then(if (activo) Modifier.background(Colores.seleccion) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(icono),
                        contentDescription = null,
                        modifier = Modifier.size(Medidas.icono),
                        tint = color
                    )
                }
                Insignia(
                    cantidad = insignia,
                    descripcion = descripcionDeInsignia.orEmpty(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = Medidas.espacio1, y = -Medidas.espacio1)
                )
            }
            Text(
                text = rotulo,
                color = color,
                style = Tipografia.chicoFuerte.copy(
                    fontWeight = if (activo) FontWeight.Bold else FontWeight.SemiBold
                ),
                textAlign = TextAlign.Center
            )
        }
    }
}

/** La franja de pestañas de la sección 4.5: blanca, de 48 dp, de lado a lado y con un divisor abajo. */
@Composable
fun FranjaDePestanas(modifier: Modifier = Modifier, contenido: @Composable RowScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Medidas.altoControl)
                .background(Colores.superficie),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            content = contenido
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(Medidas.grosorBorde)
                .background(Colores.divisor)
        )
    }
}

/** Una pestaña de al menos 160 dp: la activa, con su indicador Rojo 500 de 3 dp debajo del texto. */
@Composable
fun Pestana(texto: String, activa: Boolean, alTocar: () -> Unit, modifier: Modifier = Modifier) {
    val fuente = remember { MutableInteractionSource() }
    val presionada by fuente.collectIsPressedAsState()
    Box(
        modifier = modifier
            .widthIn(min = anchoMinimoDePestana)
            .height(Medidas.altoControl)
            .background(if (presionada) Colores.secundarioPresionado else Colores.superficie)
            .selectable(
                selected = activa,
                interactionSource = fuente,
                indication = null,
                role = Role.Tab,
                onClick = alTocar
            )
            .padding(horizontal = Medidas.espacio4),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxHeight().width(IntrinsicSize.Max),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = texto,
                    color = if (activa) Colores.texto else Colores.textoSecundario,
                    style = Tipografia.boton
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(Medidas.grosorIndicador)
                    .then(if (activa) Modifier.background(Colores.marca) else Modifier)
            )
        }
    }
}

private val anchoMinimoDePestana = 160.dp
