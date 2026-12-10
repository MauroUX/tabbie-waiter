package com.tabbie.waiter.comun.ui.tema

import androidx.compose.foundation.shape.RoundedCornerShape

/** Los radios de la guía (sección 3.3). */
object Formas {
    val control: RoundedCornerShape = RoundedCornerShape(Medidas.radioControl)
    val tarjeta: RoundedCornerShape = RoundedCornerShape(Medidas.radioTarjeta)
    val dialogo: RoundedCornerShape = RoundedCornerShape(Medidas.radioDialogo)
    val pildora: RoundedCornerShape = RoundedCornerShape(percent = 50)
    val casilla: RoundedCornerShape = RoundedCornerShape(Medidas.radioCasilla)
}
