package com.tabbie.waiter.salon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.resolver
import com.tabbie.waiter.comun.ui.componentes.AvisoAlPie
import com.tabbie.waiter.comun.ui.componentes.AvisoEnTarjeta
import com.tabbie.waiter.comun.ui.componentes.BloqueDeCategoria
import com.tabbie.waiter.comun.ui.componentes.Boton
import com.tabbie.waiter.comun.ui.componentes.EstadoDeCarga
import com.tabbie.waiter.comun.ui.componentes.EstadoDeError
import com.tabbie.waiter.comun.ui.componentes.EstadoVacio
import com.tabbie.waiter.comun.ui.componentes.FilaDePedido
import com.tabbie.waiter.comun.ui.componentes.FranjaDePestanas
import com.tabbie.waiter.comun.ui.componentes.Pestana as PestanaDeLaFranja
import com.tabbie.waiter.comun.ui.componentes.SeccionDePedidos
import com.tabbie.waiter.comun.ui.componentes.TarjetaDeMesa
import com.tabbie.waiter.comun.ui.tema.Medidas

private const val SEPARADOR_DE_OPCIONES = " · "

/** Conecta la pantalla con su ViewModel. */
@Composable
fun OrdenesConectada(
    viewModel: SalonViewModel = hiltViewModel(),
    cocina: MandarACocinaViewModel = hiltViewModel()
) {
    val estado = viewModel.estado.collectAsStateWithLifecycle()
    val pestana = viewModel.pestana.collectAsStateWithLifecycle()
    val envios = cocina.estados.collectAsStateWithLifecycle()
    val avisos = cocina.avisos.collectAsStateWithLifecycle()
    val avisoAlPie = cocina.avisoAlPie.collectAsStateWithLifecycle()
    PantallaOrdenes(
        estado = estado.value,
        pestana = pestana.value,
        alElegirPestana = viewModel::elegirPestana,
        alVolverACargar = viewModel::volverACargar,
        envios = envios.value,
        avisos = cocina.avisosVigentes(
            avisos.value,
            (estado.value as? EstadoSalon.ConMesas)?.mesas.orEmpty()
        ),
        avisoAlPie = avisoAlPie.value,
        alMandarACocina = cocina::mandar
    )
}

/** "Órdenes" (O-01 a O-07): las pestañas siempre a la vista y debajo, el estado del Salón. */
@Composable
fun PantallaOrdenes(
    estado: EstadoSalon,
    pestana: Pestana,
    alElegirPestana: (Pestana) -> Unit,
    alVolverACargar: () -> Unit,
    modifier: Modifier = Modifier,
    envios: Map<Int, EstadoDeAccion> = emptyMap(),
    avisos: Map<Int, Aviso.EnTarjeta> = emptyMap(),
    avisoAlPie: Aviso.AlPie? = null,
    alMandarACocina: (MesaActiva) -> Unit = {}
) {
    Column(modifier.fillMaxSize()) {
        FranjaDePestanas {
            PestanaDeLaFranja(
                texto = stringResource(R.string.pestana_pendientes),
                activa = pestana == Pestana.PENDIENTES,
                alTocar = { alElegirPestana(Pestana.PENDIENTES) },
                modifier = Modifier.testTag("pestana-pendientes")
            )
            PestanaDeLaFranja(
                texto = stringResource(R.string.pestana_ingresadas),
                activa = pestana == Pestana.INGRESADAS,
                alTocar = { alElegirPestana(Pestana.INGRESADAS) },
                modifier = Modifier.testTag("pestana-ingresadas")
            )
        }
        Box(Modifier.weight(1f).fillMaxSize()) {
            when (estado) {
                EstadoSalon.Cargando -> EstadoDeCarga(
                    texto = stringResource(R.string.salon_cargando),
                    modifier = Modifier.fillMaxSize()
                )

                EstadoSalon.Error -> EstadoDeError(
                    titulo = stringResource(R.string.salon_error_titulo),
                    linea = stringResource(R.string.salon_error_linea),
                    alVolverACargar = alVolverACargar,
                    modifier = Modifier.fillMaxSize()
                )

                EstadoSalon.SinMesas -> EstadoVacio(
                    icono = R.drawable.ic_receipt_long,
                    titulo = stringResource(R.string.salon_vacio_titulo),
                    linea = stringResource(R.string.salon_vacio_linea),
                    modifier = Modifier.fillMaxSize()
                )

                is EstadoSalon.ConMesas ->
                    MesasDeLaPestana(estado.mesas, pestana, envios, avisos, alMandarACocina)
            }
        }
        // Debajo de la grilla, que se achica por arriba: nada queda tapado (DS-29).
        if (avisoAlPie != null) {
            AvisoAlPie(
                texto = avisoAlPie.texto.resolver(),
                modifier = Modifier.testTag("aviso-al-pie")
            )
        }
    }
}

@Composable
private fun MesasDeLaPestana(
    mesas: List<MesaActiva>,
    pestana: Pestana,
    envios: Map<Int, EstadoDeAccion>,
    avisos: Map<Int, Aviso.EnTarjeta>,
    alMandarACocina: (MesaActiva) -> Unit
) {
    val tarjetas = remember(mesas, pestana) {
        mesas.mesasEn(pestana).map { it to it.gruposEn(pestana) }
    }
    if (tarjetas.isEmpty()) {
        val (titulo, linea) = when (pestana) {
            Pestana.PENDIENTES ->
                R.string.salon_pendientes_vacia_titulo to R.string.salon_pendientes_vacia_linea

            Pestana.INGRESADAS ->
                R.string.salon_ingresadas_vacia_titulo to R.string.salon_ingresadas_vacia_linea
        }
        EstadoVacio(
            icono = R.drawable.ic_receipt_long,
            titulo = stringResource(titulo),
            linea = stringResource(linea),
            modifier = Modifier.fillMaxSize()
        )
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(Medidas.anchoMinimoTarjeta),
        modifier = Modifier.fillMaxSize().testTag("grilla-mesas"),
        contentPadding = PaddingValues(Medidas.espacio4),
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio3),
        verticalArrangement = Arrangement.spacedBy(Medidas.espacio3)
    ) {
        items(tarjetas, key = { it.first.numero }) { (mesa, grupos) ->
            val hayConfirmados = mesa.pedidos.any { it.estado == EstadoDePedido.CONFIRMADO }
            val aviso = avisos[mesa.numero]
            TarjetaDeOrdenes(mesa, grupos) {
                if (pestana == Pestana.PENDIENTES && (hayConfirmados || aviso != null)) {
                    PieDeMandarACocina(
                        mesa = mesa,
                        hayConfirmados = hayConfirmados,
                        envio = envios[mesa.numero],
                        aviso = aviso,
                        alMandarACocina = alMandarACocina
                    )
                }
            }
        }
    }
}

/** La tarjeta de "Órdenes": "Mesa N" y sus pedidos por categoría, con [pie] debajo (TK-12). */
@Composable
fun TarjetaDeOrdenes(
    mesa: MesaActiva,
    grupos: List<GrupoDeCategoria>,
    modifier: Modifier = Modifier,
    pie: @Composable ColumnScope.() -> Unit = {}
) {
    TarjetaDeMesa(numero = mesa.numero, modifier = modifier.testTag("mesa-${mesa.numero}")) {
        SeccionDePedidos(sinPedidos = grupos.isEmpty()) {
            grupos.forEach { grupo ->
                BloqueDeCategoria(grupo.categoria ?: stringResource(R.string.tarjeta_otros)) {
                    grupo.filas.forEach { fila ->
                        val sinDetalle = fila.itemId == null
                        FilaDePedido(
                            cantidad = if (sinDetalle) null else fila.cantidad,
                            nombre = if (sinDetalle) {
                                stringResource(R.string.tarjeta_pedido_sin_detalle)
                            } else {
                                fila.producto
                                    ?: stringResource(R.string.tarjeta_producto_sin_nombre)
                            },
                            opciones = fila.opciones.joinToString(SEPARADOR_DE_OPCIONES)
                                .ifEmpty { null }
                        )
                    }
                }
            }
        }
        pie()
    }
}

/**
 * El pie de la tarjeta en "Pendientes" (O-04, O-13 a O-16): el aviso de la mesa arriba y "Mandar a
 * cocina" de lado a lado. En curso dice "Mandando…" y mientras actualiza, "Actualizando…".
 */
@Composable
private fun PieDeMandarACocina(
    mesa: MesaActiva,
    hayConfirmados: Boolean,
    envio: EstadoDeAccion?,
    aviso: Aviso.EnTarjeta?,
    alMandarACocina: (MesaActiva) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Medidas.espacio2)) {
        if (aviso != null) {
            AvisoEnTarjeta(
                tipo = aviso.tipo,
                texto = aviso.texto.resolver(),
                modifier = Modifier.testTag("aviso-mesa-${mesa.numero}")
            )
        }
        if (hayConfirmados) {
            Boton(
                texto = stringResource(R.string.cocina_mandar),
                alTocar = { alMandarACocina(mesa) },
                modifier = Modifier.fillMaxWidth().testTag("mandar-a-cocina-${mesa.numero}"),
                enCurso = when (envio) {
                    null -> null
                    EstadoDeAccion.EnCurso -> stringResource(R.string.cocina_mandando)
                    EstadoDeAccion.Actualizando -> stringResource(R.string.accion_actualizando)
                }
            )
        }
    }
}
