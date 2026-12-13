package com.tabbie.waiter.cobros

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tabbie.waiter.salon.RepositorioDeSalon
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Lo que se ve en "Pagos": solo lee el Salón y Cobros, que son los dueños del estado (DP-109). */
@HiltViewModel
class PagosViewModel @Inject constructor(
    private val salon: RepositorioDeSalon,
    private val cobros: RepositorioDeCobros
) : ViewModel() {
    val estado: StateFlow<EstadoPagos> = estadoDePagos(salon, cobros, viewModelScope)

    /** Es una consulta que pide el mozo, no un reintento: el Salón solo actúa si está en error. */
    fun volverACargar() {
        salon.volverACargar()
        cobros.volverACargar()
    }
}

/** El conteo del indicador sobre "Pagos": cuenta lo mismo que se ve, con la misma función. */
@HiltViewModel
class IndicadorDePagosViewModel @Inject constructor(
    salon: RepositorioDeSalon,
    cobros: RepositorioDeCobros
) : ViewModel() {
    val cantidad: StateFlow<Int> = estadoDePagos(salon, cobros, viewModelScope)
        .map { it.cantidadDeSolicitudes }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            estadoPagos(salon.estado.value, cobros.estado.value).cantidadDeSolicitudes
        )
}

private fun estadoDePagos(
    salon: RepositorioDeSalon,
    cobros: RepositorioDeCobros,
    scope: CoroutineScope
): StateFlow<EstadoPagos> = combine(salon.estado, cobros.estado, ::estadoPagos).stateIn(
    scope,
    SharingStarted.Eagerly,
    estadoPagos(salon.estado.value, cobros.estado.value)
)
