package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Tipografia

/**
 * "Pagado $ 2.000,00 de $ 5.000,00" (DS-24): el texto en `chico` y los dos montos en `chicoFuerte`.
 * Los montos llegan ya formateados.
 */
@Composable
fun LineaDePagado(pagado: String, total: String, modifier: Modifier = Modifier) {
    val texto = stringResource(R.string.tarjeta_pagado, pagado, total)
    val linea = remember(texto, pagado, total) {
        buildAnnotatedString {
            append(texto)
            val negrita = SpanStyle(fontWeight = Tipografia.chicoFuerte.fontWeight)
            val desdePagado = texto.indexOf(pagado)
            if (desdePagado >= 0) {
                addStyle(negrita, desdePagado, desdePagado + pagado.length)
                val desdeTotal = texto.indexOf(total, desdePagado + pagado.length)
                if (desdeTotal >= 0) addStyle(negrita, desdeTotal, desdeTotal + total.length)
            }
        }
    }
    Text(
        text = linea,
        color = Colores.texto,
        style = Tipografia.chico,
        modifier = modifier.fillMaxWidth()
    )
}
