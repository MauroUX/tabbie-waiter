package com.tabbie.waiter.salon

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Separado de [SalonViewModel]: solo lee las reglas de las acciones y lanza "Mandar a cocina" (D11).
 * La acción no corre acá sino en el alcance de la app, así que limpiar este ViewModel no la corta.
 */
@HiltViewModel
class MandarACocinaViewModel @Inject constructor(
    private val reglas: ReglasDeAcciones,
    private val mandarACocina: MandarACocina
) : ViewModel() {
    /** El estado de cada mesa con la acción en curso, por número de mesa. */
    val estados: StateFlow<Map<Int, EstadoDeAccion>> = reglas.estados
        .map { it.deMandarACocina() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, reglas.estados.value.deMandarACocina())

    /** El aviso de cada tarjeta, por número de mesa. */
    val avisos: StateFlow<Map<Int, Aviso.EnTarjeta>> = reglas.avisosEnTarjeta
        .map { it.deMandarACocina() }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            reglas.avisosEnTarjeta.value.deMandarACocina()
        )

    val avisoAlPie: StateFlow<Aviso.AlPie?> get() = reglas.avisoAlPie

    fun mandar(mesa: MesaActiva) {
        reglas.lanzar(mandarACocina.para(mesa))
    }

    private fun <T> Map<ClaveDeAccion, T>.deMandarACocina(): Map<Int, T> = entries
        .mapNotNull { (clave, valor) ->
            if (clave.accion != MandarACocina.ACCION) {
                null
            } else {
                clave.objetivo.toIntOrNull()?.let { it to valor }
            }
        }
        .toMap()
}
