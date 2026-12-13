// Change tk-11-inicio-de-sesion (TK-11) · Punto de entrada de Hilt para las pruebas en el
// dispositivo (design D1, DP-175): la regla SinSesionGuardada descarta la sesión guardada antes de
// abrir la actividad, y SesionDispositivoTest lee la sesión en memoria (el JWT y el restaurante,
// para buscarlos en el archivo cifrado, y el estado después del rechazo). Está en app/src/debug/,
// así no llega al APK de las compilaciones que no son de depuración.
package com.tabbie.waiter.sesion

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AccesoALaSesionDePrueba {
    fun repositorioDeSesion(): RepositorioDeSesion

    fun sesionEnMemoria(): SesionEnMemoria
}
