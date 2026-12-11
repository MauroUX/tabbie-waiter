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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.red.Conexion
import com.tabbie.waiter.comun.ui.componentes.AvisoSinConexion

/** Conecta la pantalla con su ViewModel. */
@Composable
fun SalonConectado(viewModel: SalonViewModel = hiltViewModel()) {
    val estado = viewModel.estado.collectAsStateWithLifecycle()
    val conexion = viewModel.conexion.collectAsStateWithLifecycle()
    PantallaSalon(
        estado = estado.value,
        alVolverACargar = viewModel::volverACargar,
        sinConexion = conexion.value == Conexion.SIN_CONEXION
    )
}

@Composable
fun PantallaSalon(estado: EstadoSalon, alVolverACargar: () -> Unit, sinConexion: Boolean = false) {
    Column(modifier = Modifier.fillMaxSize()) {
        // El aviso del Monitor de conexión, sobre cualquier estado (DP-121).
        if (sinConexion) AvisoSinConexion(Modifier.testTag("aviso-sin-conexion"))
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            when (estado) {
                EstadoSalon.Cargando -> Text(stringResource(R.string.salon_cargando))
                is EstadoSalon.ConMesas -> ListaDeMesas(estado.mesas)
                EstadoSalon.SinMesas -> Text(stringResource(R.string.salon_vacio))
                EstadoSalon.Error -> Mensaje(stringResource(R.string.salon_error), alVolverACargar)
            }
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
