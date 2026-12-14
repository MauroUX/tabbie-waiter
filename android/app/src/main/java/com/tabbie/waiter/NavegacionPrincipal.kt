package com.tabbie.waiter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tabbie.waiter.cobros.IndicadorDePagosViewModel
import com.tabbie.waiter.cobros.PagosConectada
import com.tabbie.waiter.comun.red.Conexion
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.comun.ui.componentes.AvisoSinConexion
import com.tabbie.waiter.comun.ui.componentes.BarraLateral
import com.tabbie.waiter.comun.ui.componentes.ItemDeBarraLateral
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.salon.OrdenesConectada
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

enum class Seccion { ORDENES, PAGOS }

/** Lee la conexión del Monitor para el aviso, que es de la navegación y no de cada pantalla (D5). */
@HiltViewModel
class NavegacionViewModel @Inject constructor(private val monitor: MonitorDeConexion) :
    ViewModel() {
    val conexion: StateFlow<Conexion> get() = monitor.estado
}

/** Conecta la navegación: la sección en `rememberSaveable` y la conexión de su ViewModel. */
@Composable
fun NavegacionConectada(
    viewModel: NavegacionViewModel = hiltViewModel(),
    indicador: IndicadorDePagosViewModel = hiltViewModel(),
    ordenes: @Composable () -> Unit = { OrdenesConectada() },
    pagos: @Composable () -> Unit = { PagosConectada(acciones = hiltViewModel()) }
) {
    var seccion by rememberSaveable { mutableStateOf(Seccion.ORDENES) }
    val conexion = viewModel.conexion.collectAsStateWithLifecycle()
    val solicitudes = indicador.cantidad.collectAsStateWithLifecycle()
    NavegacionPrincipal(
        seccion = seccion,
        sinConexion = conexion.value == Conexion.SIN_CONEXION,
        alElegirSeccion = { seccion = it },
        solicitudesEnPagos = solicitudes.value
    ) {
        when (seccion) {
            Seccion.ORDENES -> ordenes()
            Seccion.PAGOS -> pagos()
        }
    }
}

/**
 * La estructura de la operación (guía, 1.2): la barra a la izquierda y de alto completo; a la
 * derecha, el aviso sin conexión, solo durante un corte, y debajo el [contenido].
 */
@Composable
fun NavegacionPrincipal(
    seccion: Seccion,
    sinConexion: Boolean,
    alElegirSeccion: (Seccion) -> Unit,
    solicitudesEnPagos: Int = 0,
    contenido: @Composable () -> Unit
) {
    Row(Modifier.fillMaxSize().background(Colores.fondo).testTag("navegacion-principal")) {
        BarraLateral(Modifier.testTag("barra-lateral")) {
            ItemDeBarraLateral(
                icono = R.drawable.ic_receipt_long,
                rotulo = stringResource(R.string.navegacion_ordenes),
                activo = seccion == Seccion.ORDENES,
                alTocar = { alElegirSeccion(Seccion.ORDENES) },
                modifier = Modifier.testTag("item-ordenes")
            )
            ItemDeBarraLateral(
                icono = R.drawable.ic_payments,
                rotulo = stringResource(R.string.navegacion_pagos),
                activo = seccion == Seccion.PAGOS,
                alTocar = { alElegirSeccion(Seccion.PAGOS) },
                modifier = Modifier.testTag("item-pagos"),
                insignia = solicitudesEnPagos,
                descripcionDeInsignia = pluralStringResource(
                    R.plurals.insignia_pagos_descripcion,
                    solicitudesEnPagos,
                    solicitudesEnPagos
                )
            )
        }
        Column(Modifier.weight(1f).fillMaxSize()) {
            if (sinConexion) AvisoSinConexion(Modifier.testTag("aviso-sin-conexion"))
            Box(Modifier.weight(1f).fillMaxWidth()) { contenido() }
        }
    }
}
