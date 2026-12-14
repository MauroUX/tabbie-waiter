// Change tk-12-mandar-a-cocina (TK-12) · Punto de entrada de Hilt para las pruebas en el
// dispositivo (design D8, DP-172, como DP-143): MandarACocinaDispositivoTest arma y suelta el punto de espera
// de la app que corre, sin archivos que la app tenga que leer. Está en app/src/debug/.
package com.tabbie.waiter.comun.acciones

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AccesoAlPuntoDeEspera {
    fun esperaArmable(): EsperaArmable
}
