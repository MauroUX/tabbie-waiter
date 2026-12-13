package com.tabbie.waiter.sesion

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.componentes.AvisoEnBloque
import com.tabbie.waiter.comun.ui.componentes.Boton
import com.tabbie.waiter.comun.ui.componentes.CampoDeContrasena
import com.tabbie.waiter.comun.ui.componentes.CampoDeTexto
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Formas
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** El aviso del formulario (design D6, DP-183). */
enum class AvisoDeInicio { DATOS_INCORRECTOS, SIN_CONEXION, NO_ES_MOZO, ERROR }

/** El formulario del inicio de sesión. La contraseña vive solo en memoria. */
data class FormularioDeInicio(
    val email: String = "",
    val contrasena: String = "",
    val enviando: Boolean = false,
    val aviso: AvisoDeInicio? = null
) {
    val puedeEntrar: Boolean
        get() = !enviando && email.isNotBlank() && contrasena.isNotEmpty()

    /** Sin la contraseña (PA-6). */
    override fun toString(): String =
        "FormularioDeInicio(email=$email, enviando=$enviando, aviso=$aviso)"
}

@HiltViewModel
class InicioDeSesionViewModel @Inject constructor(private val repositorio: RepositorioDeSesion) :
    ViewModel() {
    private val actual = MutableStateFlow(FormularioDeInicio())

    val formulario: StateFlow<FormularioDeInicio> get() = actual.asStateFlow()

    fun alCambiarEmail(valor: String) {
        actual.update { it.copy(email = valor) }
    }

    fun alCambiarContrasena(valor: String) {
        actual.update { it.copy(contrasena = valor) }
    }

    /** Sin efecto si no [FormularioDeInicio.puedeEntrar]: un envío en curso no se repite (RNF-6). */
    fun entrar() {
        val enviado = actual.value
        if (!enviado.puedeEntrar) return
        actual.value = enviado.copy(enviando = true, aviso = null)
        viewModelScope.launch {
            val resultado = try {
                repositorio.iniciarSesion(enviado.email.trim(), enviado.contrasena)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ResultadoInicioDeSesion.Fallida
            }
            actual.update { terminarCon(it, resultado) }
        }
    }

    private fun terminarCon(
        formulario: FormularioDeInicio,
        resultado: ResultadoInicioDeSesion
    ): FormularioDeInicio = when (resultado) {
        ResultadoInicioDeSesion.Iniciada -> formulario.copy(enviando = false)

        ResultadoInicioDeSesion.NoEsMozo ->
            FormularioDeInicio(aviso = AvisoDeInicio.NO_ES_MOZO)

        ResultadoInicioDeSesion.Rechazada ->
            formulario.copy(enviando = false, aviso = AvisoDeInicio.DATOS_INCORRECTOS)

        ResultadoInicioDeSesion.SinConexion ->
            formulario.copy(enviando = false, aviso = AvisoDeInicio.SIN_CONEXION)

        ResultadoInicioDeSesion.Fallida ->
            formulario.copy(enviando = false, aviso = AvisoDeInicio.ERROR)
    }
}

/** Conecta la pantalla con su ViewModel. */
@Composable
fun InicioDeSesionConectado(viewModel: InicioDeSesionViewModel = hiltViewModel()) {
    val formulario by viewModel.formulario.collectAsState()
    PantallaInicioDeSesion(
        formulario = formulario,
        alCambiarEmail = viewModel::alCambiarEmail,
        alCambiarContrasena = viewModel::alCambiarContrasena,
        alEntrar = viewModel::entrar
    )
}

private val margenLateral = Medidas.espacio8 * 2
private val anclaDeLaTarjeta = Medidas.espacio6 * 2

/** El inicio de sesión de I-01 a I-07 (design D7). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PantallaInicioDeSesion(
    formulario: FormularioDeInicio,
    alCambiarEmail: (String) -> Unit,
    alCambiarContrasena: (String) -> Unit,
    alEntrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val botonAlaVista = remember { BringIntoViewRequester() }
    val alcance = rememberCoroutineScope()
    var conFoco by remember { mutableStateOf(false) }
    val densidad = LocalDensity.current
    val teclado = WindowInsets.ime
    var tamanoDeEntrar by remember { mutableStateOf(IntSize.Zero) }
    // "Entrar" con el margen de la tarjeta debajo, como en I-07: sin él, el teclado tapa el borde del botón.
    val mostrarEntrar: suspend () -> Unit = {
        val margen = with(densidad) { Medidas.espacio6.toPx() }
        botonAlaVista.bringIntoView(
            Rect(
                0f,
                0f,
                tamanoDeEntrar.width.toFloat(),
                tamanoDeEntrar.height + margen
            )
        )
    }
    // Con el teclado abierto, el campo con foco y "Entrar" quedan a la vista (I-07).
    LaunchedEffect(densidad) {
        snapshotFlow { teclado.getBottom(densidad) }.collect {
            if (it > 0 && conFoco) mostrarEntrar()
        }
    }
    val alCambiarElFoco = Modifier.onFocusChanged {
        conFoco = it.isFocused
        if (it.isFocused) alcance.launch { mostrarEntrar() }
    }

    Row(
        modifier = modifier
            .testTag("inicio-de-sesion")
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = margenLateral, top = anclaDeLaTarjeta, end = margenLateral),
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio8)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .align(Alignment.CenterVertically)
                .offset(y = -Medidas.espacio6),
            verticalArrangement = Arrangement.spacedBy(Medidas.espacio3),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.logo_tabbie),
                contentDescription = null,
                modifier = Modifier.size(96.dp)
            )
            Text(
                text = stringResource(R.string.nombre_de_la_app),
                color = Colores.texto,
                style = Tipografia.titulo
            )
        }
        Column(
            modifier = Modifier
                .width(Medidas.anchoFormulario)
                .shadow(Medidas.elevacionTarjeta, Formas.dialogo)
                .background(Colores.superficie, Formas.dialogo)
                .padding(Medidas.espacio6),
            verticalArrangement = Arrangement.spacedBy(Medidas.espacio4)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.inicio_titulo),
                    color = Colores.texto,
                    style = Tipografia.titulo
                )
                Text(
                    text = stringResource(R.string.inicio_subtitulo),
                    modifier = Modifier.padding(top = Medidas.espacio1),
                    color = Colores.textoSecundario,
                    style = Tipografia.cuerpo
                )
            }
            formulario.aviso?.let {
                AvisoEnBloque(
                    texto = stringResource(textoDelAviso(it)),
                    modifier = Modifier.testTag("aviso-inicio")
                )
            }
            CampoDeTexto(
                valor = formulario.email,
                alCambiar = alCambiarEmail,
                rotulo = stringResource(R.string.campo_email),
                habilitado = !formulario.enviando,
                opcionesDeTeclado = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                modificadorDelCampo = Modifier.testTag("campo-email").then(alCambiarElFoco)
            )
            CampoDeContrasena(
                valor = formulario.contrasena,
                alCambiar = alCambiarContrasena,
                rotulo = stringResource(R.string.campo_contrasena),
                habilitado = !formulario.enviando,
                modificadorDelCampo = Modifier.testTag("campo-contrasena").then(alCambiarElFoco),
                opcionesDeTeclado = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Go
                ),
                accionesDeTeclado = KeyboardActions(
                    onGo = { if (formulario.puedeEntrar) alEntrar() }
                )
            )
            Column(
                modifier = Modifier
                    .padding(top = Medidas.espacio2)
                    .onSizeChanged { tamanoDeEntrar = it }
                    .bringIntoViewRequester(botonAlaVista),
                verticalArrangement = Arrangement.spacedBy(Medidas.espacio2)
            ) {
                Boton(
                    texto = stringResource(R.string.boton_entrar),
                    alTocar = alEntrar,
                    modifier = Modifier.fillMaxWidth().testTag("boton-entrar"),
                    habilitado = formulario.puedeEntrar,
                    enCurso = if (formulario.enviando) {
                        stringResource(R.string.inicio_entrando)
                    } else {
                        null
                    }
                )
                if (!formulario.puedeEntrar && !formulario.enviando) {
                    Text(
                        text = stringResource(R.string.inicio_porque_entrar),
                        modifier = Modifier.testTag("porque-entrar"),
                        color = Colores.textoSecundario,
                        style = Tipografia.chico
                    )
                }
            }
        }
    }
}

private fun textoDelAviso(aviso: AvisoDeInicio): Int = when (aviso) {
    AvisoDeInicio.DATOS_INCORRECTOS -> R.string.inicio_datos_incorrectos
    AvisoDeInicio.SIN_CONEXION -> R.string.inicio_sin_conexion
    AvisoDeInicio.NO_ES_MOZO -> R.string.inicio_no_es_mozo
    AvisoDeInicio.ERROR -> R.string.inicio_error
}
