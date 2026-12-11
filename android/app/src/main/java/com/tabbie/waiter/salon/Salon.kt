package com.tabbie.waiter.salon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.diagnostico.Origen
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ConsultaPeriodica
import com.tabbie.waiter.comun.red.MesaDeRed
import com.tabbie.waiter.comun.red.RespuestaDeConsulta
import com.tabbie.waiter.comun.red.consultaConTope
import com.tabbie.waiter.sesion.SesionEnMemoria
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EstadoDePedido { CONFIRMADO, EN_COCINA, CANCELADO }

data class Pedido(val id: Int, val estado: EstadoDePedido)

data class MesaActiva(
    val numero: Int,
    val sesionDeMesaId: Int,
    val pedidos: List<Pedido> = emptyList()
)

sealed interface ResultadoMesas {
    data class Mesas(val mesas: List<MesaActiva>) : ResultadoMesas

    data object SinConexion : ResultadoMesas

    data object Fallida : ResultadoMesas

    data object SinSesion : ResultadoMesas
}

/**
 * El estado del Salón (DP-109): T05 cada 5 s, y en el momento si llega un evento de pedido (DP-110).
 * Una sola instancia, usada desde un solo hilo; solo la red va a [contextoDelTope].
 */
@Singleton
class RepositorioDeSalon(
    private val api: ApiTabbie,
    private val sesionEnMemoria: SesionEnMemoria,
    private val registro: RegistroDiagnostico,
    private val contextoDelTope: CoroutineContext = Dispatchers.IO
) {
    @Inject
    constructor(
        api: ApiTabbie,
        sesionEnMemoria: SesionEnMemoria,
        registro: RegistroDiagnostico
    ) : this(api, sesionEnMemoria, registro, Dispatchers.IO)

    private val actual = MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)
    private val periodica = ConsultaPeriodica(CADA_CUANTO) { consultarMesas(it) }

    val estado: StateFlow<EstadoSalon> = actual.asStateFlow()

    /** No vuelve: se cancela. */
    suspend fun mantenerAlDia() = periodica.correr()

    fun alLlegar(evento: EventoDeTabbie) {
        when (evento) {
            is EventoDeTabbie.PedidoConfirmado -> {
                registro.anotar(
                    "evento de pedido recibido",
                    Origen.EVENTO.texto,
                    "pedido" to evento.pedidoId,
                    "mesa" to evento.mesa,
                    "sesion" to evento.sesionDeMesaId
                )
                periodica.avisar()
            }

            EventoDeTabbie.PedidoIlegible -> {
                registro.anotar("evento de pedido ilegible", Origen.EVENTO.texto)
                periodica.avisar()
            }

            else -> Unit
        }
    }

    /** Solo con un error o sin conexión: vuelve a Cargando y consulta en el momento. */
    fun volverACargar() {
        if (actual.value != EstadoSalon.Error && actual.value != EstadoSalon.SinConexion) return
        actual.value = EstadoSalon.Cargando
        periodica.adelantar()
    }

    fun vaciar() {
        actual.value = EstadoSalon.Cargando
    }

    /** Una consulta de T05 con el restaurantId de la sesión (PA-2); anota y actualiza el estado. */
    suspend fun consultarMesas(origen: Origen = Origen.CONSULTA): ResultadoMesas {
        val restaurantId = sesionEnMemoria.sesion.value?.restaurantId
            ?: return fallo(ResultadoMesas.SinSesion, origen, "motivo" to "sin-sesion")
        return when (
            val respuesta = consultaConTope(contextoDelTope) {
                api.mesasActivas(restaurantId)
            }
        ) {
            is RespuestaDeConsulta.Datos -> aplicar(respuesta.valor, origen)

            is RespuestaDeConsulta.Fallo -> fallo(
                if (respuesta.sinConexion) ResultadoMesas.SinConexion else ResultadoMesas.Fallida,
                origen,
                *respuesta.paraElRegistro()
            )
        }
    }

    private fun aplicar(respuesta: List<MesaDeRed>, origen: Origen): ResultadoMesas.Mesas {
        val mesas = respuesta.mapNotNull { mesa ->
            mesa.activeSession?.let { sesion ->
                MesaActiva(
                    numero = mesa.number,
                    sesionDeMesaId = sesion.id,
                    pedidos = sesion.orders.mapNotNull { pedido ->
                        estadoDe(pedido.status)?.let { Pedido(pedido.id, it) }
                    }
                )
            }
        }
        val antes = mesasActuales()
        if (antes != mesas) {
            registro.anotar(
                "mesas actualizadas",
                origen.texto,
                "cantidad" to mesas.size,
                "sesiones" to mesas.joinToString(separator = ",", prefix = "[", postfix = "]") {
                    it.sesionDeMesaId.toString()
                }
            )
            val conocidos = antes.orEmpty().flatMap { mesa -> mesa.pedidos.map { it.id } }.toSet()
            mesas.forEach { mesa ->
                mesa.pedidos
                    .filter { it.estado == EstadoDePedido.CONFIRMADO && it.id !in conocidos }
                    .forEach {
                        registro.anotar(
                            "pedido confirmado",
                            origen.texto,
                            "pedido" to it.id,
                            "mesa" to mesa.numero,
                            "sesion" to mesa.sesionDeMesaId
                        )
                    }
            }
        }
        actual.value = if (mesas.isEmpty()) EstadoSalon.SinMesas else EstadoSalon.ConMesas(mesas)
        return ResultadoMesas.Mesas(mesas)
    }

    /** Las mesas que ya se vieron, o null si todavía no hay datos. */
    private fun mesasActuales(): List<MesaActiva>? = when (val ahora = actual.value) {
        is EstadoSalon.ConMesas -> ahora.mesas
        EstadoSalon.SinMesas -> emptyList()
        else -> null
    }

    /** Un `status` que la app no conoce no entra: descarta el pedido, no la consulta. */
    private fun estadoDe(status: String): EstadoDePedido? = when (status) {
        "confirmed" -> EstadoDePedido.CONFIRMADO
        "in_kitchen" -> EstadoDePedido.EN_COCINA
        "canceled" -> EstadoDePedido.CANCELADO
        else -> null
    }

    /** Anota la falla; sin datos, el estado pasa a Error o SinConexion, y con datos conserva lo que había. */
    private fun fallo(
        resultado: ResultadoMesas,
        origen: Origen,
        vararg datos: Pair<String, Any>
    ): ResultadoMesas {
        registro.anotar("consulta de mesas fallida", origen.texto, *datos)
        if (mesasActuales() == null) {
            val sinConexion = resultado == ResultadoMesas.SinConexion
            actual.value = if (sinConexion) EstadoSalon.SinConexion else EstadoSalon.Error
        }
        return resultado
    }

    private companion object {
        val CADA_CUANTO = 5.seconds
    }
}

sealed interface EstadoSalon {
    data object Cargando : EstadoSalon

    data class ConMesas(val mesas: List<MesaActiva>) : EstadoSalon

    data object SinMesas : EstadoSalon

    data object Error : EstadoSalon

    data object SinConexion : EstadoSalon
}

@HiltViewModel
class SalonViewModel @Inject constructor(private val repositorio: RepositorioDeSalon) :
    ViewModel() {
    val estado: StateFlow<EstadoSalon> get() = repositorio.estado

    fun volverACargar() = repositorio.volverACargar()
}

/** Conecta la pantalla con su ViewModel. */
@Composable
fun SalonConectado(viewModel: SalonViewModel = hiltViewModel()) {
    val estado = viewModel.estado.collectAsStateWithLifecycle()
    PantallaSalon(estado = estado.value, alVolverACargar = viewModel::volverACargar)
}

@Composable
fun PantallaSalon(estado: EstadoSalon, alVolverACargar: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        when (estado) {
            EstadoSalon.Cargando -> Text(stringResource(R.string.salon_cargando))

            is EstadoSalon.ConMesas -> ListaDeMesas(estado.mesas)

            EstadoSalon.SinMesas -> Text(stringResource(R.string.salon_vacio))

            EstadoSalon.Error -> Mensaje(stringResource(R.string.salon_error), alVolverACargar)

            EstadoSalon.SinConexion ->
                Mensaje(stringResource(R.string.salon_sin_conexion), alVolverACargar)
        }
    }
}

@Composable
private fun ListaDeMesas(mesas: List<MesaActiva>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("lista-mesas"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(mesas, key = { it.numero }) { mesa ->
            Text(
                text = stringResource(R.string.salon_mesa, mesa.numero),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("mesa-${mesa.numero}")
            )
        }
    }
}

@Composable
private fun Mensaje(texto: String, alVolverACargar: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(texto)
        Button(onClick = alVolverACargar, modifier = Modifier.testTag("boton-volver-a-cargar")) {
            Text(stringResource(R.string.boton_volver_a_cargar))
        }
    }
}
