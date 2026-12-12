package com.tabbie.waiter.salon

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class SalonViewModel @Inject constructor(private val repositorio: RepositorioDeSalon) :
    ViewModel() {
    val estado: StateFlow<EstadoSalon> get() = repositorio.estado

    private val pestanaElegida = MutableStateFlow(Pestana.PENDIENTES)

    /** La pestaña de "Órdenes", en memoria: abre en "Pendientes" (DP-142). */
    val pestana: StateFlow<Pestana> = pestanaElegida.asStateFlow()

    fun elegirPestana(pestana: Pestana) {
        pestanaElegida.value = pestana
    }

    fun volverACargar() = repositorio.volverACargar()
}
