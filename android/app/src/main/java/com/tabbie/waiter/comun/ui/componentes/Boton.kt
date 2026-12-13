package com.tabbie.waiter.comun.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

/** Las variantes de la sección 4.1 de la guía. */
enum class VarianteDeBoton {
    Primario,
    Secundario,
    DestructivoConBorde,
    DestructivoLleno,
    DestructivoDeTexto
}

/** Cómo se dibuja un botón: fondo, borde (o ninguno) y color del texto y del icono. */
private class Aspecto(val fondo: Color, val borde: Color?, val contenido: Color)

private fun aspectoDe(variante: VarianteDeBoton, presionado: Boolean, fondoBase: Color): Aspecto =
    when (variante) {
        VarianteDeBoton.Primario -> {
            val fondo = if (presionado) Colores.primarioPresionado else Colores.primario
            Aspecto(fondo, fondo, Colores.textoSobreColor)
        }

        VarianteDeBoton.Secundario -> Aspecto(
            if (presionado) Colores.secundarioPresionado else Colores.superficie,
            Colores.bordeControl,
            Colores.texto
        )

        VarianteDeBoton.DestructivoConBorde -> Aspecto(
            if (presionado) Colores.destructivoPresionadoFondo else Colores.superficie,
            Colores.destructivo,
            Colores.destructivo
        )

        VarianteDeBoton.DestructivoLleno -> {
            val fondo =
                if (presionado) Colores.destructivoLlenoPresionado else Colores.destructivoLleno
            Aspecto(fondo, fondo, Colores.textoSobreColor)
        }

        VarianteDeBoton.DestructivoDeTexto -> Aspecto(
            if (presionado) Colores.destructivoPresionadoFondo else fondoBase,
            null,
            Colores.destructivo
        )
    }

/** Los botones sin borde dibujan el fondo sobre la superficie: la de texto no tiene fondo propio. */
private fun aspectoDeshabilitadoDe(variante: VarianteDeBoton, fondoBase: Color): Aspecto =
    when (variante) {
        VarianteDeBoton.Primario, VarianteDeBoton.DestructivoLleno ->
            Aspecto(Colores.deshabilitadoFondo, null, Colores.deshabilitadoTexto)

        VarianteDeBoton.Secundario, VarianteDeBoton.DestructivoConBorde ->
            Aspecto(Colores.superficieAgrupada, null, Colores.deshabilitadoTexto)

        VarianteDeBoton.DestructivoDeTexto ->
            Aspecto(fondoBase, null, Colores.deshabilitadoTexto)
    }

/**
 * El anillo de foco de teclado de la sección 2.3: 2 dp, [Colores.marca], a 2 dp por fuera del
 * control. Se dibuja detrás, sin ocupar lugar.
 */
internal fun Modifier.anilloDeFoco(visible: Boolean, radio: Dp): Modifier = if (!visible) {
    this
} else {
    drawBehind {
        val grosor = Medidas.grosorBordeFoco.toPx()
        val separacion = Medidas.grosorBordeFoco.toPx()
        // El trazo se centra en el borde del anillo: 2 dp de separación y 1 dp de mitad de trazo.
        val afuera = separacion + grosor / 2
        drawRoundRect(
            color = Colores.marca,
            topLeft = Offset(-afuera, -afuera),
            size = Size(size.width + 2 * afuera, size.height + 2 * afuera),
            cornerRadius = CornerRadius(radio.toPx() + afuera),
            style = Stroke(width = grosor)
        )
    }
}

/**
 * Botón de la sección 4.1 de la guía. Con [enCurso], muestra ese rótulo y no se puede tocar.
 * [fondoBase] es el fondo del destructivo de texto, que no tiene uno propio: el de la superficie donde va.
 */
@Composable
fun Boton(
    texto: String,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    variante: VarianteDeBoton = VarianteDeBoton.Primario,
    habilitado: Boolean = true,
    enCurso: String? = null,
    @DrawableRes icono: Int? = null,
    fondoBase: Color = Colores.superficie,
    interacciones: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val presionado by interacciones.collectIsPressedAsState()
    val conFoco by interacciones.collectIsFocusedAsState()
    val aspecto = when {
        enCurso != null -> aspectoDe(variante, presionado = false, fondoBase)
        !habilitado -> aspectoDeshabilitadoDe(variante, fondoBase)
        else -> aspectoDe(variante, presionado, fondoBase)
    }
    val relleno = if (variante == VarianteDeBoton.DestructivoDeTexto) {
        Medidas.espacio3
    } else {
        Medidas.espacio4
    }
    val anchoDelIcono = Medidas.icono
    val anchoDelIndicador = 20.dp
    val separacion = Medidas.espacio2

    // El ancho del botón normal, medido sin dibujarlo: en curso nunca queda más angosto.
    val medidor = rememberTextMeasurer()
    val densidad = LocalDensity.current
    val anchoNormal = remember(texto, icono, relleno, densidad) {
        val rotulo = medidor.measure(
            text = texto,
            style = Tipografia.boton,
            softWrap = false,
            maxLines = 1
        ).size.width
        val delIcono = if (icono != null) anchoDelIcono + separacion else 0.dp
        with(densidad) { rotulo.toDp() } + delIcono + (relleno + Medidas.grosorBorde) * 2
    }

    val forma = Formas.control
    Row(
        modifier = modifier
            .widthIn(min = anchoNormal)
            .height(Medidas.altoControl)
            .anilloDeFoco(conFoco, Medidas.radioControl)
            .background(aspecto.fondo, forma)
            .then(
                if (aspecto.borde != null) {
                    Modifier.border(BorderStroke(Medidas.grosorBorde, aspecto.borde), forma)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interacciones,
                indication = null,
                enabled = habilitado && enCurso == null,
                role = Role.Button,
                onClick = alTocar
            )
            .padding(
                horizontal = if (aspecto.borde != null) relleno else relleno + Medidas.grosorBorde
            ),
        horizontalArrangement = Arrangement.spacedBy(separacion, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (enCurso != null) {
            IndicadorCircular(
                color = aspecto.contenido,
                modifier = Modifier.size(anchoDelIndicador),
                grosor = Medidas.grosorBordeFoco
            )
        } else if (icono != null) {
            Icon(
                painter = painterResource(icono),
                contentDescription = null,
                modifier = Modifier.size(anchoDelIcono),
                tint = aspecto.contenido
            )
        }
        Text(
            text = enCurso ?: texto,
            color = aspecto.contenido,
            style = Tipografia.boton,
            maxLines = 1,
            softWrap = false,
            // Sin este callback, el layout que expone la semántica del texto (GetTextLayoutResult)
            // dice que se corta aunque el real no se corte. Con él, dice lo que se dibuja.
            onTextLayout = {}
        )
    }
}

/**
 * El indicador circular de la guía (secciones 4.1 y 4.11): tres cuartos de anillo que giran, una
 * vuelta por segundo. Lo usan el botón en curso y el estado de carga.
 */
@Composable
internal fun IndicadorCircular(color: Color, modifier: Modifier = Modifier, grosor: Dp) {
    val giro by rememberInfiniteTransition(label = "indicador").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis = 1000, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "giro"
    )
    Canvas(modifier.rotate(giro)) {
        val trazo = grosor.toPx()
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(trazo / 2, trazo / 2),
            size = Size(size.width - trazo, size.height - trazo),
            style = Stroke(width = trazo)
        )
    }
}
