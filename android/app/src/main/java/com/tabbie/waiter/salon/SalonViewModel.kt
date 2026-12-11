package com.tabbie.waiter.salon

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class SalonViewModel @Inject constructor(private val repositorio: RepositorioDeSalon) :
    ViewModel() {
    val estado: StateFlow<EstadoSalon> get() = repositorio.estado

    fun volverACargar() = repositorio.volverACargar()
}
