// Change tk-10-tarjeta-y-cronometro (TK-10) · Las muestras de PildoraDeDemora
// (sistema-de-diseno.md, sección 5.2; design D8): una por nivel, sobre el color de la cabecera de
// ese nivel, con el tiempo de la mesa del salón de ejemplo que está en él (1 en el 0, 4 en el 1, 5
// en el 2 y 7 en el 3), y la del nivel 3 también sobre la fase alterna de la cabecera, como en O-09.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.TabbieTheme

/** Una píldora sobre [cabecera], el color de la cabecera de su nivel. */
@Composable
private fun PildoraSobreLaCabecera(
    cabecera: Color,
    tiempo: String,
    nivel: NivelDeDemora,
    descripcion: String
) {
    TabbieTheme {
        Box(Modifier.background(cabecera).padding(Medidas.espacio4)) {
            PildoraDeDemora(tiempo = tiempo, nivel = nivel, descripcion = descripcion)
        }
    }
}

@Preview
@Composable
fun PildoraDeDemoraEnTiempo() {
    PildoraSobreLaCabecera(
        Colores.demora0Cabecera,
        "04:12",
        NivelDeDemora.EN_TIEMPO,
        "Demora de 4 minutos 12 segundos, en tiempo"
    )
}

@Preview
@Composable
fun PildoraDeDemoraAmarillo() {
    PildoraSobreLaCabecera(
        Colores.demora1Cabecera,
        "12:05",
        NivelDeDemora.AMARILLO,
        "Demora de 12 minutos 5 segundos, primer umbral superado"
    )
}

@Preview
@Composable
fun PildoraDeDemoraRojo() {
    PildoraSobreLaCabecera(
        Colores.demora2Cabecera,
        "24:10",
        NivelDeDemora.ROJO,
        "Demora de 24 minutos 10 segundos, segundo umbral superado"
    )
}

@Preview
@Composable
fun PildoraDeDemoraRojoParpadeante() {
    PildoraSobreLaCabecera(
        Colores.demora3Cabecera,
        "1:05:12",
        NivelDeDemora.ROJO_PARPADEANTE,
        "Demora de 1 hora 5 minutos 12 segundos, tercer umbral superado"
    )
}

@Preview
@Composable
fun PildoraDeDemoraRojoParpadeanteAlterna() {
    PildoraSobreLaCabecera(
        Colores.demora3CabeceraAlterna,
        "1:05:12",
        NivelDeDemora.ROJO_PARPADEANTE,
        "Demora de 1 hora 5 minutos 12 segundos, tercer umbral superado"
    )
}
