package com.tabbie.waiter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.sesion.EstadoDeSesion
import com.tabbie.waiter.sesion.InicioDeSesionConectado
import com.tabbie.waiter.sesion.SesionEnMemoria
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** Lee el estado de la sesión para decidir qué se ve (design D3). */
@HiltViewModel
class RaizViewModel @Inject constructor(private val sesionEnMemoria: SesionEnMemoria) :
    ViewModel() {
    val estado: StateFlow<EstadoDeSesion> get() = sesionEnMemoria.estado
}

/** Leyendo: solo el fondo; sin sesión: [inicio]; con sesión: [operacion]. */
@Composable
fun RaizDeLaApp(
    estado: EstadoDeSesion,
    inicio: @Composable () -> Unit,
    operacion: @Composable () -> Unit
) {
    when (estado) {
        EstadoDeSesion.Leyendo ->
            Box(Modifier.fillMaxSize().background(Colores.fondo).testTag("leyendo-sesion"))

        EstadoDeSesion.SinSesion -> inicio()

        is EstadoDeSesion.ConSesion -> operacion()
    }
}

@Composable
fun RaizConectada(viewModel: RaizViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsState()
    RaizDeLaApp(
        estado = estado,
        inicio = { InicioDeSesionConectado() },
        operacion = { NavegacionConectada() }
    )
}
