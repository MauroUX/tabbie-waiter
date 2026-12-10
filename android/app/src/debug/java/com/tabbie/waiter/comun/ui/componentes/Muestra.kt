// S-008 · Ayudantes de los @Preview de los componentes genéricos: el fondo de cada muestra y las
// interacciones fijas, para dibujar un control presionado o con foco sin tocar nada.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Un componente suelto, sobre la superficie y con aire alrededor. */
@Composable
internal fun Muestra(contenido: @Composable () -> Unit) {
    TabbieTheme {
        Box(Modifier.background(Colores.superficie).padding(Medidas.espacio4)) {
            contenido()
        }
    }
}

/** Lo que ocupa la pantalla entera (los diálogos): la superficie queda detrás del velo. */
@Composable
internal fun MuestraDePantalla(contenido: @Composable () -> Unit) {
    TabbieTheme {
        Box(Modifier.fillMaxSize().background(Colores.superficie)) {
            contenido()
        }
    }
}

/** Emite una sola interacción, y ninguna más: el control queda dibujado en ese estado. */
private class InteraccionFija(interaccion: Interaction) : MutableInteractionSource {
    override val interactions: Flow<Interaction> = flowOf(interaccion)

    override suspend fun emit(interaction: Interaction) = Unit

    override fun tryEmit(interaction: Interaction): Boolean = true
}

internal fun interaccionPresionado(): MutableInteractionSource =
    InteraccionFija(PressInteraction.Press(Offset.Zero))

internal fun interaccionConFoco(): MutableInteractionSource =
    InteraccionFija(FocusInteraction.Focus())
