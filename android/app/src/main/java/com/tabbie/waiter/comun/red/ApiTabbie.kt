package com.tabbie.waiter.comun.red

import com.tabbie.waiter.cobros.CuerpoDeConfirmacion
import kotlinx.serialization.json.JsonArray
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** Los endpoints de la réplica que usa la app: T01, T05, T06, T07 y T08. */
interface ApiTabbie {
    @POST("auth/login")
    suspend fun canjear(@Body cuerpo: CuerpoDeCanje): RespuestaDeCanje

    @Consulta
    @GET("restaurants/{id}/tables/active")
    suspend fun mesasActivas(@Path("id") restaurantId: String): List<MesaDeRed>

    /** T06: cada elemento se lee por separado, así uno ilegible no tira los demás. */
    @Consulta
    @GET("payments/in-person-requests")
    suspend fun solicitudes(): JsonArray

    @Consulta
    @GET("table-sessions/{id}/payments")
    suspend fun cobros(@Path("id") sesionDeMesaId: Int): List<CobroDeRed>

    /** T08: sin cuerpo y sin leer la respuesta, así sus campos sensibles no se declaran (O4). */
    @PUT("orders/{id}/send-to-kitchen")
    suspend fun mandarACocina(@Path("id") pedidoId: Int)

    /** T12: la respuesta no se lee (O4). */
    @POST("table-sessions/{id}/pay")
    suspend fun confirmarPago(@Path("id") sesionDeMesaId: Int, @Body cuerpo: CuerpoDeConfirmacion)

    /** T13: la respuesta no se lee. */
    @DELETE("payments/in-person-requests/{requestId}")
    suspend fun eliminarSolicitud(@Path("requestId") requestId: String)
}
