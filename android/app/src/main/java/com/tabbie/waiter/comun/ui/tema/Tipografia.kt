package com.tabbie.waiter.comun.ui.tema

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private const val CIFRAS_TABULARES = "tnum"

/** El interlineado se reparte arriba y abajo, como en CSS, y no se suma relleno de fuente. */
private val interlineado = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

private fun estilo(
    peso: FontWeight,
    tamano: TextUnit,
    interlinea: TextUnit,
    tabulares: Boolean = false
) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = peso,
    fontSize = tamano,
    lineHeight = interlinea,
    lineHeightStyle = interlineado,
    fontFeatureSettings = if (tabulares) CIFRAS_TABULARES else null
)

/** Los estilos de texto de la guía (sección 3.1): cada --texto-… de tokens.css, con su nombre. */
object Tipografia {
    val montoGrande: TextStyle = estilo(FontWeight.Bold, 28.sp, 36.sp, tabulares = true)
    val titulo: TextStyle = estilo(FontWeight.SemiBold, 22.sp, 28.sp)
    val mesa: TextStyle = estilo(FontWeight.Bold, 22.sp, 28.sp)
    val monto: TextStyle = estilo(FontWeight.Bold, 20.sp, 28.sp, tabulares = true)
    val cuerpo: TextStyle = estilo(FontWeight.Normal, 16.sp, 24.sp)
    val cuerpoFuerte: TextStyle = estilo(FontWeight.SemiBold, 16.sp, 24.sp)
    val boton: TextStyle = estilo(FontWeight.Medium, 16.sp, 24.sp)
    val cronometro: TextStyle = estilo(FontWeight.Bold, 16.sp, 20.sp, tabulares = true)
    val chico: TextStyle = estilo(FontWeight.Normal, 14.sp, 20.sp)
    val chicoFuerte: TextStyle = estilo(FontWeight.SemiBold, 14.sp, 20.sp)
    val insignia: TextStyle = estilo(FontWeight.Bold, 12.sp, 16.sp, tabulares = true)
}

/** El mismo estilo con cifras tabulares: para los montos, que alinean sus dígitos. */
fun TextStyle.conCifrasTabulares(): TextStyle = copy(fontFeatureSettings = CIFRAS_TABULARES)
