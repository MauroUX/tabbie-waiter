// Change tk-10-tarjeta-y-cronometro (TK-10) · Las muestras de DatoConIcono (sistema-de-diseno.md,
// secciones 3.1 y 5.1; design D8): los comensales y la ocupación de la mesa 4 sobre la cabecera del
// nivel 1; los cuatro comensales de la mesa 5, que pasan a otra línea con el ancho de la cabecera de
// una tarjeta a 960 dp; y la ocupación de la mesa 7 en blanco sobre la cabecera del nivel 3.
package com.tabbie.waiter.comun.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.TabbieTheme

/** El ancho del contenido de la cabecera de una tarjeta a 960 dp. */
private val anchoDeCabecera = Modifier.width(251.dp)

@Composable
private fun DatoSobreLaCabecera(
    cabecera: Color,
    @DrawableRes icono: Int,
    texto: String,
    color: Color
) {
    TabbieTheme {
        Box(Modifier.background(cabecera).padding(Medidas.espacio4)) {
            DatoConIcono(icono = icono, texto = texto, color = color, modifier = anchoDeCabecera)
        }
    }
}

@Preview
@Composable
fun DatoConIconoComensales() {
    DatoSobreLaCabecera(
        Colores.demora1Cabecera,
        R.drawable.ic_group,
        "2 comensales · Ana, Beto",
        Colores.texto
    )
}

@Preview
@Composable
fun DatoConIconoOcupacion() {
    DatoSobreLaCabecera(
        Colores.demora1Cabecera,
        R.drawable.ic_schedule,
        "Ocupada hace 25 min",
        Colores.texto
    )
}

@Preview
@Composable
fun DatoConIconoEnDosLineas() {
    DatoSobreLaCabecera(
        Colores.demora2Cabecera,
        R.drawable.ic_group,
        "4 comensales · Mara, Nico, Olga, Pablo",
        Colores.texto
    )
}

@Preview
@Composable
fun DatoConIconoSobreElNivel3() {
    DatoSobreLaCabecera(
        Colores.demora3Cabecera,
        R.drawable.ic_schedule,
        "Ocupada hace 1 h 20 min",
        Colores.textoSobreColor
    )
}
