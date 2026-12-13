package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia
import com.tabbie.waiter.comun.ui.tema.conCifrasTabulares

private const val PUNTO_DE_CONTRASENA = '•'

/** Campo de texto de la sección 4.4 de la guía. Con [error], lo muestra en lugar de [ayuda]. */
@Composable
fun CampoDeTexto(
    valor: String,
    alCambiar: (String) -> Unit,
    rotulo: String,
    modifier: Modifier = Modifier,
    ayuda: String? = null,
    error: String? = null,
    prefijo: String? = null,
    habilitado: Boolean = true,
    opcionesDeTeclado: KeyboardOptions = KeyboardOptions.Default,
    interacciones: MutableInteractionSource = remember { MutableInteractionSource() },
    modificadorDelCampo: Modifier = Modifier,
    accionesDeTeclado: KeyboardActions = KeyboardActions.Default
) {
    CampoBase(
        valor = valor,
        alCambiar = alCambiar,
        rotulo = rotulo,
        modifier = modifier,
        ayuda = ayuda,
        error = error,
        prefijo = prefijo,
        habilitado = habilitado,
        opcionesDeTeclado = opcionesDeTeclado,
        interacciones = interacciones,
        transformacion = VisualTransformation.None,
        modificadorDelCampo = modificadorDelCampo,
        accionesDeTeclado = accionesDeTeclado,
        alFinal = null
    )
}

/** Campo de contraseña, con el botón que la muestra y la oculta (sección 4.4 de la guía). */
@Composable
fun CampoDeContrasena(
    valor: String,
    alCambiar: (String) -> Unit,
    rotulo: String,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    visibleAlInicio: Boolean = false,
    modificadorDelCampo: Modifier = Modifier,
    opcionesDeTeclado: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    accionesDeTeclado: KeyboardActions = KeyboardActions.Default
) {
    var visible by rememberSaveable { mutableStateOf(visibleAlInicio) }
    CampoBase(
        valor = valor,
        alCambiar = alCambiar,
        rotulo = rotulo,
        modifier = modifier,
        ayuda = null,
        error = null,
        prefijo = null,
        habilitado = habilitado,
        opcionesDeTeclado = opcionesDeTeclado,
        interacciones = remember { MutableInteractionSource() },
        transformacion = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation(PUNTO_DE_CONTRASENA)
        },
        modificadorDelCampo = modificadorDelCampo,
        accionesDeTeclado = accionesDeTeclado,
        alFinal = {
            BotonDeIcono(
                icono = if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                descripcion = stringResource(
                    if (visible) {
                        R.string.campo_ocultar_contrasena
                    } else {
                        R.string.campo_mostrar_contrasena
                    }
                ),
                alTocar = { visible = !visible },
                habilitado = habilitado
            )
        }
    )
}

@Composable
private fun CampoBase(
    valor: String,
    alCambiar: (String) -> Unit,
    rotulo: String,
    modifier: Modifier,
    ayuda: String?,
    error: String?,
    prefijo: String?,
    habilitado: Boolean,
    opcionesDeTeclado: KeyboardOptions,
    interacciones: MutableInteractionSource,
    transformacion: VisualTransformation,
    modificadorDelCampo: Modifier,
    accionesDeTeclado: KeyboardActions,
    alFinal: (@Composable () -> Unit)?
) {
    val conFoco by interacciones.collectIsFocusedAsState()
    val esMonto = prefijo != null
    val estiloDelValor = Tipografia.cuerpo.let { if (esMonto) it.conCifrasTabulares() else it }
        .copy(color = if (habilitado) Colores.texto else Colores.deshabilitadoTexto)

    // Con error o con foco el borde pasa a 2 dp; el relleno baja 1 dp para que el texto no se mueva.
    val grosor = if (error != null || (conFoco && habilitado)) {
        Medidas.grosorBordeFoco
    } else {
        Medidas.grosorBorde
    }
    val colorDelBorde = when {
        !habilitado -> null
        error != null -> Colores.textoError
        conFoco -> Colores.bordeFoco
        else -> Colores.bordeControl
    }
    val relleno = Medidas.espacio4 + Medidas.grosorBorde - grosor
    // Sin borde (deshabilitado) el texto queda donde estaría con el borde de 1 dp.
    val rellenoDeLado = if (colorDelBorde !=
        null
    ) {
        relleno
    } else {
        Medidas.espacio4 + Medidas.grosorBorde
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Medidas.espacio1)) {
        Text(text = rotulo, color = Colores.texto, style = Tipografia.chicoFuerte)
        BasicTextField(
            value = valor,
            onValueChange = alCambiar,
            modifier = Modifier
                .fillMaxWidth()
                .then(modificadorDelCampo)
                .semantics {
                    contentDescription = rotulo
                    if (error != null) error(error)
                },
            enabled = habilitado,
            textStyle = estiloDelValor,
            keyboardOptions = opcionesDeTeclado,
            keyboardActions = accionesDeTeclado,
            singleLine = true,
            visualTransformation = transformacion,
            interactionSource = interacciones,
            cursorBrush = SolidColor(Colores.texto)
        ) { campo ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Medidas.altoCampo)
                    .background(
                        if (habilitado) Colores.superficie else Colores.superficieAgrupada,
                        Formas.control
                    )
                    .then(
                        if (colorDelBorde != null) {
                            Modifier.border(grosor, colorDelBorde, Formas.control)
                        } else {
                            Modifier
                        }
                    )
                    .padding(
                        start = rellenoDeLado,
                        end = if (alFinal !=
                            null
                        ) {
                            0.dp
                        } else {
                            rellenoDeLado
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (prefijo != null) {
                    Text(
                        text = prefijo,
                        modifier = Modifier.padding(end = Medidas.espacio1),
                        color = estiloDelValor.color,
                        style = estiloDelValor
                    )
                }
                Box(Modifier.weight(1f)) { campo() }
                alFinal?.invoke()
            }
        }
        if (error != null) {
            Row(
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(Medidas.espacio1),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_error),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = Colores.textoError
                )
                Text(
                    text = error,
                    color = Colores.textoError,
                    style = Tipografia.chico.let { if (esMonto) it.conCifrasTabulares() else it }
                )
            }
        } else if (ayuda != null) {
            Text(
                text = ayuda,
                color = Colores.textoSecundario,
                style = Tipografia.chico.let { if (esMonto) it.conCifrasTabulares() else it }
            )
        }
    }
}
