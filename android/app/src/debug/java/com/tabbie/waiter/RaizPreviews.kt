// Change tk-11-inicio-de-sesion (TK-11) · El @Preview de la raíz mientras se lee la sesión
// guardada (design D3, DP-178): solo el fondo, sin el inicio de sesión ni la operación, a
// 960 × 600 dp. No tiene imagen en docs/design/: es la superficie vacía.
package com.tabbie.waiter

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.sesion.EstadoDeSesion

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun RaizLeyendoSesion() {
    TabbieTheme {
        RaizDeLaApp(estado = EstadoDeSesion.Leyendo, inicio = {}, operacion = {})
    }
}
