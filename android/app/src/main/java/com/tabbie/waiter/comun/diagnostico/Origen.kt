package com.tabbie.waiter.comun.diagnostico

/** De dónde vino un cambio del estado. */
enum class Origen(val texto: String) {
    CONSULTA("consulta"),
    EVENTO("evento"),
    RECONEXION("reconexion"),
    ACCION("accion")
}
