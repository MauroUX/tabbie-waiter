package com.tabbie.waiter.comun.red

import com.tabbie.waiter.BuildConfig
import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.eventos.Eventos
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/** El cliente HTTP único y la API de la réplica. */
@Module
@InstallIn(SingletonComponent::class)
object ModuloRed {
    /** El cliente base: el único de la app. */
    @Provides
    @Singleton
    fun cliente(sesion: SesionEnMemoria): OkHttpClient = ClienteHttp.crear(sesion)

    @Provides
    @Singleton
    fun retrofit(cliente: OkHttpClient): Retrofit =
        ClienteHttp.crearRetrofit(BuildConfig.URL_BASE, cliente)

    @Provides
    @Singleton
    fun eventos(
        cliente: OkHttpClient,
        registro: RegistroDiagnostico,
        monitor: MonitorDeConexion
    ): Eventos = Eventos(cliente, BuildConfig.URL_BASE, registro, monitor)

    @Provides
    @Singleton
    fun api(retrofit: Retrofit): ApiTabbie = retrofit.create(ApiTabbie::class.java)

    @Provides
    @Singleton
    fun clienteDeAcciones(
        salon: RepositorioDeSalon,
        cobros: RepositorioDeCobros,
        registro: RegistroDiagnostico,
        sesionEnMemoria: SesionEnMemoria
    ): ClienteDeAcciones = ClienteDeAcciones(
        ActualizacionDeSalonYCobros(salon, cobros, sesionEnMemoria.sesion),
        registro
    )
}
