package com.tabbie.waiter.salon

import com.tabbie.waiter.comun.ui.componentes.NivelDeDemora
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant

data class Demora(val segundos: Long, val nivel: NivelDeDemora)

private val MARGEN_DE_SALDO = BigDecimal("0.01")

private const val SEGUNDOS_POR_MINUTO = 60L
private const val SEGUNDOS_POR_HORA = 3600L

/**
 * El nivel de la cabecera (DP-198): "superó" es estrictamente mayor, cada umbral se evalúa por
 * separado y gana el más alto superado. Un umbral en 0 o negativo no cuenta.
 */
fun nivelDeDemora(segundos: Long, umbrales: Umbrales): NivelDeDemora {
    fun supera(umbral: Int) = umbral > 0 && segundos > umbral
    return when {
        supera(umbrales.rojoParpadeante) -> NivelDeDemora.ROJO_PARPADEANTE
        supera(umbrales.rojo) -> NivelDeDemora.ROJO
        supera(umbrales.amarillo) -> NivelDeDemora.AMARILLO
        else -> NivelDeDemora.EN_TIEMPO
    }
}

/** El `confirmedAt` más antiguo de los pedidos confirmados o en cocina (DP-197). */
fun MesaActiva.inicioDeDemora(): Instant? = pedidos
    .filter { it.estado == EstadoDePedido.CONFIRMADO || it.estado == EstadoDePedido.EN_COCINA }
    .mapNotNull { it.confirmadoEn }
    .minOrNull()

/** Saldada: lo pagado alcanza el total menos un centavo; sin total, no (DP-201). */
fun MesaActiva.estaSaldada(): Boolean {
    val deuda = total ?: return false
    return (pagado ?: BigDecimal.ZERO) >= deuda - MARGEN_DE_SALDO
}

/** La demora a [ahora]; nula si la mesa está saldada o no tiene inicio. */
fun MesaActiva.demora(ahora: Instant): Demora? {
    if (estaSaldada()) return null
    val inicio = inicioDeDemora() ?: return null
    val segundos = Duration.between(inicio, ahora).seconds
    if (segundos < 0) return Demora(0, NivelDeDemora.EN_TIEMPO)
    return Demora(segundos, nivelDeDemora(segundos, umbrales))
}

/** `mm:ss` hasta 59:59 y `h:mm:ss` desde una hora; negativo, "00:00". */
fun formatearCronometro(segundos: Long): String {
    val total = segundos.coerceAtLeast(0)
    val horas = total / SEGUNDOS_POR_HORA
    val minutos = total % SEGUNDOS_POR_HORA / SEGUNDOS_POR_MINUTO
    val resto = total % SEGUNDOS_POR_MINUTO
    return if (horas > 0) {
        "%d:%02d:%02d".format(horas, minutos, resto)
    } else {
        "%02d:%02d".format(minutos, resto)
    }
}

/** Minutos enteros de ocupación; un tiempo negativo cuenta como 0 (DP-199). */
fun minutosDeOcupacion(desde: Instant, ahora: Instant): Long =
    (Duration.between(desde, ahora).seconds / SEGUNDOS_POR_MINUTO).coerceAtLeast(0)

/** El segundo impar de la hora es la fase alterna del parpadeo (DP-200). */
fun esFaseAlterna(ahora: Instant): Boolean = Math.floorMod(ahora.epochSecond, 2L) == 1L
