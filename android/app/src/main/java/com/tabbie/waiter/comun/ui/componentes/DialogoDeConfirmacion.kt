package com.tabbie.waiter.comun.ui.componentes

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia
import com.tabbie.waiter.comun.ui.tema.conCifrasTabulares

/**
 * Diálogo de la sección 4.8 de la guía: "Volver" y la acción. Con [enCurso], la acción muestra ese
 * rótulo y nada cierra el diálogo.
 */
@Composable
fun DialogoDeConfirmacion(
    titulo: String,
    accion: String,
    alConfirmar: () -> Unit,
    alVolver: () -> Unit,
    variante: VarianteDeBoton = VarianteDeBoton.Primario,
    enCurso: String? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    val puedeCerrar = enCurso == null
    val volver = rememberUpdatedState { if (puedeCerrar) alVolver() }
    Dialog(
        onDismissRequest = { volver.value() },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        // La ventana es la pantalla entera y el velo lo dibujamos nosotros: sin oscurecer la de atrás.
        val ventana = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            ventana?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .fillMaxSize()
                    .testTag("velo")
                    .background(Colores.velo)
                    .pointerInput(Unit) { detectTapGestures { volver.value() } }
            )
            Column(
                modifier = Modifier
                    .padding(Medidas.espacio4)
                    .widthIn(max = Medidas.anchoDialogo)
                    .fillMaxWidth()
                    .testTag("dialogo")
                    .shadow(Medidas.elevacionFlotante, Formas.dialogo)
                    .background(Colores.superficie, Formas.dialogo)
                    // Tocar la tarjeta no llega al velo.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(Medidas.espacio6),
                verticalArrangement = Arrangement.spacedBy(Medidas.espacio4)
            ) {
                Text(text = titulo, color = Colores.texto, style = Tipografia.titulo)
                Column(verticalArrangement = Arrangement.spacedBy(Medidas.espacio2)) {
                    contenido()
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = Medidas.espacio2),
                    horizontalArrangement = Arrangement.spacedBy(Medidas.espacio2, Alignment.End)
                ) {
                    Boton(
                        texto = stringResource(R.string.dialogo_volver),
                        alTocar = alVolver,
                        variante = VarianteDeBoton.Secundario,
                        habilitado = puedeCerrar
                    )
                    Boton(
                        texto = accion,
                        alTocar = alConfirmar,
                        variante = variante,
                        enCurso = enCurso
                    )
                }
            }
        }
    }
}

/** Un par rótulo y valor del cuerpo de un diálogo (sección 4.8 de la guía). */
@Composable
fun ParDeDialogo(rotulo: String, valor: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio4, Alignment.Start)
    ) {
        Text(
            text = rotulo,
            modifier = Modifier.weight(1f).alignByBaseline(),
            color = Colores.textoSecundario,
            style = Tipografia.chicoFuerte
        )
        Text(
            text = valor,
            modifier = Modifier.alignByBaseline(),
            color = Colores.texto,
            style = Tipografia.cuerpoFuerte.conCifrasTabulares()
        )
    }
}
