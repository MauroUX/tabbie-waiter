package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Tipografia

private val minimoDeLaInsignia = 20.dp
private val relleno = 6.dp
private const val TOPE = 99

/**
 * La insignia de la sección 4.6 de la guía: un círculo Rojo 600 de 20 dp como mínimo con el número en
 * blanco. Desde 100 dice "99+", y con 0 no se dibuja. [descripcion] es lo que lee el lector de pantalla.
 */
@Composable
fun Insignia(cantidad: Int, descripcion: String, modifier: Modifier = Modifier) {
    if (cantidad <= 0) return
    Box(
        modifier = modifier
            .testTag("insignia")
            .semantics { contentDescription = descripcion }
            .defaultMinSize(minimoDeLaInsignia, minimoDeLaInsignia)
            .background(Colores.insignia, Formas.pildora)
            .padding(horizontal = relleno),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (cantidad > TOPE) "$TOPE+" else cantidad.toString(),
            color = Colores.textoSobreColor,
            style = Tipografia.insignia
        )
    }
}
