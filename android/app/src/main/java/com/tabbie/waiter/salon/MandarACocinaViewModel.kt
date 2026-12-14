package com.tabbie.waiter.salon

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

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

    /** La sesión de cada mesa al tocar "Mandar a cocina": su aviso es de esa sesión, no del número. */
    private val sesionesDeLosToques = MutableStateFlow(emptyMap<Int, Int>())

    fun mandar(mesa: MesaActiva) {
        sesionesDeLosToques.update { it + (mesa.numero to mesa.sesionDeMesaId) }
        reglas.lanzar(mandarACocina.para(mesa))
    }

    /**
     * Los avisos de [avisos] que siguen siendo de las [mesas] dibujadas: el de una mesa que volvió
     * con otro grupo (otro `sesionDeMesaId`) no pasa a su tarjeta (D5, DP-169).
     */
    fun avisosVigentes(
        avisos: Map<Int, Aviso.EnTarjeta>,
        mesas: List<MesaActiva>
    ): Map<Int, Aviso.EnTarjeta> {
        val sesiones = sesionesDeLosToques.value
        return avisos.filter { (numero, _) ->
            val delToque = sesiones[numero] ?: return@filter true
            mesas.none { it.numero == numero && it.sesionDeMesaId != delToque }
        }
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
