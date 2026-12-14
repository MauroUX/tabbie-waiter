package com.tabbie.waiter.cobros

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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** El diálogo de "Confirmar pago", con la solicitud tal como estaba al tocar (D5). */
data class DialogoDePago(val solicitud: SolicitudDeCobro, val confirmando: Boolean)

/** Qué acción tiene tomada una solicitud y en qué estado (D7). */
data class AccionEnSolicitud(val accion: String, val estado: EstadoDeAccion)

/**
 * Las acciones de "Pagos": el diálogo, confirmar y eliminar (D5). Las acciones no corren acá sino en
 * el alcance de la app (`ReglasDeAcciones`): limpiar este ViewModel no las corta.
 */
@HiltViewModel
class AccionesDePagosViewModel @Inject constructor(
    private val reglas: ReglasDeAcciones,
    private val confirmarPago: ConfirmarPago,
    private val eliminarSolicitud: EliminarSolicitud
) : ViewModel() {
    /** El diálogo abierto, y si el mozo ya confirmó desde él. */
    private data class Abierto(val solicitud: SolicitudDeCobro, val confirmo: Boolean)

    private val abierto = MutableStateFlow<Abierto?>(null)

    /**
     * El diálogo, con la solicitud de al tocar. Mientras la confirmación corre sigue abierto en
     * "Confirmando…"; cuando pasa a Actualizando o termina, se cierra (D5).
     */
    val dialogo: StateFlow<DialogoDePago?> = combine(
        abierto,
        reglas.estados,
        reglas.nombresEnCurso,
        ::dialogoDe
    ).stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        dialogoDe(abierto.value, reglas.estados.value, reglas.nombresEnCurso.value)
    )

    /** La acción de cada solicitud que tiene una tomada, por requestId. */
    val acciones: StateFlow<Map<String, AccionEnSolicitud>> = combine(
        reglas.estados,
        reglas.nombresEnCurso,
        ::accionesDe
    ).stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        accionesDe(reglas.estados.value, reglas.nombresEnCurso.value)
    )

    /** El aviso de error de cada solicitud, por requestId. */
    val avisos: StateFlow<Map<String, Aviso.EnTarjeta>> = reglas.avisosEnTarjeta
        .map { it.deSolicitudes() }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            reglas.avisosEnTarjeta.value.deSolicitudes()
        )

    val avisoAlPie: StateFlow<Aviso.AlPie?> get() = reglas.avisoAlPie

    /**
     * Abre el diálogo con [solicitud] tal como está. No lo abre sin comensal identificado (HU-07.h5) ni
     * con la solicitud tomada por otra acción (D1); y no manda ninguna petición.
     */
    fun abrirConfirmacion(solicitud: SolicitudDeCobro) {
        if (solicitud.comensal() == Comensal.SinIdentificar) return
        if (claveDeSolicitud(solicitud.id) in reglas.estados.value) return
        abierto.value = Abierto(solicitud, confirmo = false)
    }

    /** "Volver", el velo y "Atrás". Mientras confirma, no cierra (guía 4.8). */
    fun cerrarConfirmacion() {
        val actual = abierto.value ?: return
        if (confirmando(actual, reglas.estados.value, reglas.nombresEnCurso.value)) return
        abierto.value = null
    }

    /** Confirma la solicitud del diálogo; sin diálogo abierto, no hace nada. */
    fun confirmar() {
        val actual = abierto.value ?: return
        if (actual.confirmo) return
        if (reglas.lanzar(confirmarPago.para(actual.solicitud))) {
            abierto.value = actual.copy(confirmo = true)
        } else {
            abierto.value = null
        }
    }

    /** "Eliminar": sin diálogo ni revisión previa (RNF-9, guía 4.3). */
    fun eliminar(solicitud: SolicitudDeCobro) {
        reglas.lanzar(eliminarSolicitud.para(solicitud))
    }

    private fun dialogoDe(
        actual: Abierto?,
        estados: Map<ClaveDeAccion, EstadoDeAccion>,
        nombres: Map<ClaveDeAccion, String>
    ): DialogoDePago? {
        if (actual == null) return null
        val confirmando = confirmando(actual, estados, nombres)
        // Ya confirmó y la acción dejó de estar en curso (actualizando o terminada): se cierra.
        if (actual.confirmo && !confirmando) return null
        return DialogoDePago(actual.solicitud, confirmando)
    }

    private fun confirmando(
        actual: Abierto,
        estados: Map<ClaveDeAccion, EstadoDeAccion>,
        nombres: Map<ClaveDeAccion, String>
    ): Boolean {
        val clave = claveDeSolicitud(actual.solicitud.id)
        return actual.confirmo &&
            estados[clave] == EstadoDeAccion.EnCurso &&
            nombres[clave] == ConfirmarPago.ACCION
    }

    private fun accionesDe(
        estados: Map<ClaveDeAccion, EstadoDeAccion>,
        nombres: Map<ClaveDeAccion, String>
    ): Map<String, AccionEnSolicitud> = estados.entries
        .filter { it.key.accion == BLOQUEO_DE_SOLICITUD }
        .mapNotNull { (clave, estado) ->
            nombres[clave]?.let { clave.objetivo to AccionEnSolicitud(it, estado) }
        }
        .toMap()

    private fun Map<ClaveDeAccion, Aviso.EnTarjeta>.deSolicitudes(): Map<String, Aviso.EnTarjeta> =
        entries
            .filter { it.key.accion == BLOQUEO_DE_SOLICITUD }
            .associate { it.key.objetivo to it.value }
}
