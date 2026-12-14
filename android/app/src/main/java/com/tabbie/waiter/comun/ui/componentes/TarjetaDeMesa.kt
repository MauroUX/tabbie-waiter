package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

/**
 * La tarjeta de la sección 5.1 de la guía: blanca, con radio de tarjeta y su elevación. La cabecera
 * lleva "Mesa N" a la izquierda, [accesorioDeCabecera] a la derecha y [datosDeCabecera] debajo;
 * después, el [cuerpo]. [fondoDeCabecera], si viene, reemplaza a [colorCabecera] y se lee al dibujar;
 * [modificadorDeCabecera] se aplica a la cabecera (por ejemplo, para su `testTag`).
 */
@Composable
fun TarjetaDeMesa(
    numero: Int,
    modifier: Modifier = Modifier,
    colorCabecera: Color = Colores.demora0Cabecera,
    colorTextoCabecera: Color = Colores.texto,
    accesorioDeCabecera: @Composable () -> Unit = {},
    datosDeCabecera: @Composable ColumnScope.() -> Unit = {},
    fondoDeCabecera: (() -> Color)? = null,
    modificadorDeCabecera: Modifier = Modifier,
    cuerpo: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(Medidas.elevacionTarjeta, Formas.tarjeta)
            .clip(Formas.tarjeta)
            .background(Colores.superficie)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(modificadorDeCabecera)
                .then(
                    if (fondoDeCabecera == null) {
                        Modifier.background(colorCabecera)
                    } else {
                        // Se lee al dibujar: un cambio de color no recompone la tarjeta.
                        Modifier.drawBehind { drawRect(fondoDeCabecera()) }
                    }
                )
                .padding(Medidas.espacio3),
            verticalArrangement = Arrangement.spacedBy(Medidas.espacio1)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.tarjeta_mesa, numero),
                    color = colorTextoCabecera,
                    style = Tipografia.mesa
                )
                accesorioDeCabecera()
            }
            datosDeCabecera()
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(Medidas.espacio3),
            verticalArrangement = Arrangement.spacedBy(Medidas.espacio4),
            content = cuerpo
        )
    }
}

/** El título "Pedidos" con [accion] a su derecha, y debajo los bloques o la línea "Sin pedidos". */
@Composable
fun SeccionDePedidos(
    sinPedidos: Boolean,
    modifier: Modifier = Modifier,
    accion: @Composable () -> Unit = {},
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Medidas.espacio2)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.tarjeta_pedidos),
                color = Colores.texto,
                style = Tipografia.chicoFuerte
            )
            accion()
        }
        if (sinPedidos) {
            Text(
                text = stringResource(R.string.tarjeta_sin_pedidos),
                color = Colores.textoSecundario,
                style = Tipografia.chico
            )
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(Medidas.espacio2),
                content = contenido
            )
        }
    }
}

/** Un bloque Gris 100 con radio 8: el nombre de la categoría y sus filas. */
@Composable
fun BloqueDeCategoria(
    nombre: String,
    modifier: Modifier = Modifier,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(Formas.control)
            .background(Colores.superficieAgrupada)
            .padding(Medidas.espacio3),
        verticalArrangement = Arrangement.spacedBy(Medidas.espacio2)
    ) {
        Text(text = nombre, color = Colores.texto, style = Tipografia.chicoFuerte)
        contenido()
    }
}

/** "2 × Bastones de muzzarella" y, si hay, las opciones en una línea debajo, en Gris 600. */
@Composable
fun FilaDePedido(cantidad: Int?, nombre: String, opciones: String?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        val linea = if (cantidad == null) {
            AnnotatedString(nombre)
        } else {
            val texto = stringResource(R.string.tarjeta_fila_pedido, cantidad, nombre)
            // La cantidad abre el texto: sus cifras van tabulares y el nombre no (sección 5.1).
            buildAnnotatedString {
                append(texto)
                addStyle(SpanStyle(fontFeatureSettings = "tnum"), 0, cantidad.toString().length)
            }
        }
        Text(text = linea, color = Colores.texto, style = Tipografia.cuerpo)
        if (!opciones.isNullOrEmpty()) {
            Text(text = opciones, color = Colores.textoSecundario, style = Tipografia.chico)
        }
    }
}
