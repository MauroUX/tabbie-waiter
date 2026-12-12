package com.tabbie.waiter.salon

import androidx.lifecycle.ViewModel
import com.tabbie.waiter.comun.red.Conexion
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class SalonViewModel @Inject constructor(private val repositorio: RepositorioDeSalon) :
    ViewModel() {
    val estado: StateFlow<EstadoSalon> get() = repositorio.estado

    val conexion: StateFlow<Conexion> get() = repositorio.conexion

    fun volverACargar() = repositorio.volverACargar()
}
