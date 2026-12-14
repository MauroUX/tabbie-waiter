package com.tabbie.waiter.comun.almacenamiento

import android.content.Context
import androidx.datastore.dataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** El almacén de la sesión, uno solo por proceso. */
@Module
@InstallIn(SingletonComponent::class)
object ModuloAlmacenamiento {
    @Provides
    @Singleton
    fun almacenDeSesion(
        @ApplicationContext contexto: Context,
        cifrador: CifradorDelKeystore
    ): AlmacenDeSesion = AlmacenDeSesionEnDataStore(
        archivo = contexto.dataStoreFile(ARCHIVO_DE_SESION),
        cifrador = cifrador,
        alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    )
}
