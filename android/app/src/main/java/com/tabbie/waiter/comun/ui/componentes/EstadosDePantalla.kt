package com.tabbie.waiter.comun.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

/** El contenedor de los tres estados: centra lo suyo en el espacio de [modifier]. */
@Composable
private fun CentroDeEstado(modifier: Modifier, contenido: @Composable () -> Unit) {
    Column(
        modifier = modifier.padding(Medidas.espacio4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Medidas.espacio2, Alignment.CenterVertically)
    ) {
        contenido()
    }
}

@Composable
private fun TextoDeEstado(texto: String, estilo: TextStyle, color: Color) {
    Text(text = texto, color = color, style = estilo, textAlign = TextAlign.Center)
}

/** Los estados de la sección 4.11 de la guía. Centran su contenido en el espacio que les da [modifier]. */
@Composable
fun EstadoDeCarga(texto: String, modifier: Modifier = Modifier) {
    CentroDeEstado(
        modifier.semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        }
    ) {
        IndicadorCircular(
            color = Colores.primario,
            modifier = Modifier.padding(bottom = Medidas.espacio2).size(Medidas.iconoEstado),
            grosor = Medidas.grosorBordeFoco * 2
        )
        TextoDeEstado(texto, Tipografia.chico, Colores.textoSecundario)
    }
}

@Composable
fun EstadoDeError(
    titulo: String,
    linea: String,
    alVolverACargar: () -> Unit,
    modifier: Modifier = Modifier
) {
    CentroDeEstado(modifier) {
        Icon(
            painter = painterResource(R.drawable.ic_error),
            contentDescription = null,
            modifier = Modifier.padding(bottom = Medidas.espacio2).size(Medidas.iconoEstado),
            tint = Colores.textoError
        )
        TextoDeEstado(titulo, Tipografia.cuerpoFuerte, Colores.texto)
        TextoDeEstado(linea, Tipografia.chico, Colores.textoSecundario)
        Boton(
            texto = stringResource(R.string.boton_volver_a_cargar),
            alTocar = alVolverACargar,
            modifier = Modifier.padding(top = Medidas.espacio2),
            variante = VarianteDeBoton.Secundario
        )
    }
}

@Composable
fun EstadoVacio(
    @DrawableRes icono: Int,
    titulo: String,
    linea: String,
    modifier: Modifier = Modifier
) {
    CentroDeEstado(modifier) {
        Icon(
            painter = painterResource(icono),
            contentDescription = null,
            modifier = Modifier.padding(bottom = Medidas.espacio2).size(Medidas.iconoEstado),
            tint = Colores.textoSecundario
        )
        TextoDeEstado(titulo, Tipografia.cuerpoFuerte, Colores.texto)
        TextoDeEstado(linea, Tipografia.chico, Colores.textoSecundario)
    }
}
