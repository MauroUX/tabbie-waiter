package com.tabbie.waiter.comun.ui.componentes

import androidx.annotation.DrawableRes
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

/** Los cuatro niveles de la demora (guía, sección 5.2). */
enum class NivelDeDemora { EN_TIEMPO, AMARILLO, ROJO, ROJO_PARPADEANTE }

private class AspectoDeLaPildora(val fondo: Color, val texto: Color, @DrawableRes val icono: Int)

private fun NivelDeDemora.aspecto() = when (this) {
    NivelDeDemora.EN_TIEMPO ->
        AspectoDeLaPildora(Colores.superficie, Colores.texto, R.drawable.ic_schedule)

    NivelDeDemora.AMARILLO ->
        AspectoDeLaPildora(Colores.superficie, Colores.texto, R.drawable.ic_hourglass_bottom)

    NivelDeDemora.ROJO ->
        AspectoDeLaPildora(Colores.demora2Pildora, Colores.textoSobreColor, R.drawable.ic_warning)

    NivelDeDemora.ROJO_PARPADEANTE ->
        AspectoDeLaPildora(Colores.superficie, Colores.demora3TextoPildora, R.drawable.ic_error)
}

/**
 * La píldora del cronómetro (guía, 5.2): 32 dp de alto, icono de 20 dp y el [tiempo] en cifras
 * tabulares, así no cambia de ancho mientras cuenta. [descripcion] es lo que lee el lector de pantalla.
 */
@Composable
fun PildoraDeDemora(
    tiempo: String,
    nivel: NivelDeDemora,
    descripcion: String,
    modifier: Modifier = Modifier
) {
    val aspecto = nivel.aspecto()
    Row(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = descripcion }
            .height(32.dp)
            .clip(Formas.pildora)
            .background(aspecto.fondo)
            .padding(horizontal = Medidas.espacio3),
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(aspecto.icono),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = aspecto.texto
        )
        Text(text = tiempo, color = aspecto.texto, style = Tipografia.cronometro)
    }
}
