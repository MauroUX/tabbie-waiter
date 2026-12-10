// S-008 · Las muestras de DialogoDeConfirmacion (sistema-de-diseno.md, sección 4.8).
// Ocupan la pantalla entera: por eso llevan widthDp y heightDp, el lienzo de 960 × 600 dp.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Tipografia

/** El diálogo de confirmar el pago de la mesa 1, de componentes.html. */
@Composable
private fun MuestraDeConfirmarPago(enCurso: String? = null) {
    MuestraDePantalla {
        DialogoDeConfirmacion(
            titulo = "¿Confirmar el pago de la mesa 1?",
            accion = "Confirmar pago",
            alConfirmar = {},
            alVolver = {},
            enCurso = enCurso
        ) {
            ParesDelPago()
        }
    }
}

@Composable
private fun ColumnScope.ParesDelPago() {
    ParDeDialogo("Comensal", "Gonzalo")
    ParDeDialogo("Monto", "$ 1.500,00")
    ParDeDialogo("Propina", "$ 150,00")
    ParDeDialogo("Total con propina", "$ 1.650,00")
    ParDeDialogo("Tipo de pago", "POS")
    Text(
        "A lo pagado de la mesa se suma el monto, sin la propina.",
        Modifier.align(Alignment.End),
        color = Colores.textoSecundario,
        style = Tipografia.chico
    )
}

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun DialogoNormal() {
    MuestraDeConfirmarPago()
}

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun DialogoEnCurso() {
    MuestraDeConfirmarPago(enCurso = "Confirmando…")
}

// Sin el bloque del saldo, que es de TK-16.
@Preview(widthDp = 960, heightDp = 600)
@Composable
fun DialogoDestructivo() {
    MuestraDePantalla {
        DialogoDeConfirmacion(
            titulo = "¿Cerrar la mesa 2 con saldo pendiente?",
            accion = "Cerrar con saldo",
            alConfirmar = {},
            alVolver = {},
            variante = VarianteDeBoton.DestructivoLleno
        ) {
            ParDeDialogo("Total", "$ 4.000,00")
            ParDeDialogo("Pagado", "$ 3.000,00")
        }
    }
}
