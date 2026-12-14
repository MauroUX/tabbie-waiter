package com.tabbie.waiter.salon

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class SalonViewModel @Inject constructor(
    private val repositorio: RepositorioDeSalon,
    private val reloj: Clock = Clock.systemUTC()
) : ViewModel() {
    val estado: StateFlow<EstadoSalon> get() = repositorio.estado

    /**
     * El único tic de la pantalla (DP-200): la hora del [reloj] al suscribirse y en cada cambio de
     * segundo, solo mientras alguien la mira.
     */
    val ahora: StateFlow<Instant> = flow {
        while (true) {
            val hora = reloj.instant()
            emit(hora)
            delay(MILIS_POR_SEGUNDO - Math.floorMod(hora.toEpochMilli(), MILIS_POR_SEGUNDO))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), reloj.instant())

    private val pestanaElegida = MutableStateFlow(Pestana.PENDIENTES)

    /** La pestaña de "Órdenes", en memoria: abre en "Pendientes" (DP-142). */
    val pestana: StateFlow<Pestana> = pestanaElegida.asStateFlow()

    fun elegirPestana(pestana: Pestana) {
        pestanaElegida.value = pestana
    }

    fun volverACargar() = repositorio.volverACargar()

    private companion object {
        const val MILIS_POR_SEGUNDO = 1000L
    }
}
