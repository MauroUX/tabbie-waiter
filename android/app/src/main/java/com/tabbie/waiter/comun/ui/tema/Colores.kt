package com.tabbie.waiter.comun.ui.tema

import androidx.compose.ui.graphics.Color

/** La escala de docs/design/tokens.css. Solo la usa el tema: las pantallas usan los roles de [Colores]. */
internal object Escala {
    val rojo50 = Color(0xFFFFF0F1)
    val rojo100 = Color(0xFFFFDBDE)
    val rojo500 = Color(0xFFFF3345)
    val rojo600 = Color(0xFFDE1428)
    val rojo700 = Color(0xFFC6101F)
    val rojo800 = Color(0xFFA00D19)
    val rojo900 = Color(0xFF730D15)
    val negroNocturno = Color(0xFF1D1F23)
    val gris600 = Color(0xFF5C5F66)
    val gris500 = Color(0xFF74777F)
    val gris200 = Color(0xFFE4E4E7)
    val gris100 = Color(0xFFF4F4F5)
    val blanco = Color(0xFFFFFFFF)
    val verde700 = Color(0xFF1F7A3D)
    val verde50 = Color(0xFFE6F4EA)
    val amarillo200 = Color(0xFFFFE08A)
}

/** Los colores por rol de docs/design/tokens.css, con el mismo nombre sin el prefijo `--color-`. */
object Colores {
    val texto: Color = Escala.negroNocturno
    val textoSecundario: Color = Escala.gris600
    val textoSobreColor: Color = Escala.blanco
    val textoPendiente: Color = Escala.rojo700
    val textoExito: Color = Escala.verde700
    val textoError: Color = Escala.rojo700
    val textoSobreRojoClaro: Color = Escala.rojo800
    val fondo: Color = Escala.gris100
    val superficie: Color = Escala.blanco
    val superficieAgrupada: Color = Escala.gris100
    val superficieInversa: Color = Escala.negroNocturno
    val seleccion: Color = Escala.gris200
    val velo = Color(0x801D1F23)
    val bordeControl: Color = Escala.gris500
    val bordeFoco: Color = Escala.negroNocturno
    val divisor: Color = Escala.gris200
    val marca: Color = Escala.rojo500
    val primario: Color = Escala.rojo600
    val primarioPresionado: Color = Escala.rojo700
    val destructivo: Color = Escala.rojo700
    val destructivoPresionadoFondo: Color = Escala.rojo50
    val destructivoLleno: Color = Escala.rojo800
    val destructivoLlenoPresionado: Color = Escala.rojo900
    val secundarioPresionado: Color = Escala.gris100
    val deshabilitadoFondo: Color = Escala.gris200
    val deshabilitadoTexto: Color = Escala.gris600
    val errorFondo: Color = Escala.rojo50
    val exitoFondo: Color = Escala.verde50
    val insignia: Color = Escala.rojo600
    val demora0Cabecera: Color = Escala.gris100
    val demora1Cabecera: Color = Escala.amarillo200
    val demora2Cabecera: Color = Escala.rojo100
    val demora2Pildora: Color = Escala.rojo700
    val demora3Cabecera: Color = Escala.rojo700
    val demora3CabeceraAlterna: Color = Escala.rojo800
    val demora3TextoPildora: Color = Escala.rojo800
}
