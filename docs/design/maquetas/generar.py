"""Genera las maquetas de "Órdenes" y "Pagos" (sistema-de-diseno.md, secciones 7.2 y 7.3).

Todas las pantallas salen de un único salón de ejemplo (SALON) y de la lista de
estados (ESTADOS): así un monto o un nombre no se desfasan entre una imagen y
otra. Escribe un HTML por estado en maquetas/ordenes/ y maquetas/pagos/, con el
ID en el nombre. Los HTML generados se commitean y no se editan a mano: se
cambia este archivo y se vuelve a generar.

Las clases son las de recursos/maquetas.css, que toma todo de tokens.css.

Uso, desde cualquier carpeta y solo con la biblioteca estándar:
    python docs/design/maquetas/generar.py            # escribe los HTML
    python docs/design/maquetas/generar.py --indice   # imprime las filas del índice de docs/design/README.md
Después: exportar.py para los PNG y revisar-colores.py para el control.
"""

import copy
import sys
from decimal import Decimal
from html import escape
from pathlib import Path

AQUI = Path(__file__).resolve().parent

# ---------------------------------------------------------------------------
# Formatos (sección 6.1)
# ---------------------------------------------------------------------------

def pesos(valor):
    """$ 1.300,00: espacio de no separación, punto de miles, coma decimal y dos decimales."""
    v = Decimal(valor).quantize(Decimal("0.01"))
    entero, dec = f"{v:.2f}".split(".")
    entero = f"{int(entero):,}".replace(",", ".")
    return f"$&nbsp;{entero},{dec}"


def saldada(mesa):
    return Decimal(mesa["pagado"]) >= Decimal(mesa["total"]) - Decimal("0.01")


def sin_consumo(mesa):
    """DS-27: una mesa con total $ 0,00 no está "Saldada": no consumió nada."""
    return Decimal(mesa["total"]) == 0


def comensales_texto(nombres):
    n = len(nombres)
    return f"{n} comensal" if n == 1 else f"{n} comensales"


NIVELES = {
    0: ("ico-schedule", "en tiempo"),
    1: ("ico-hourglass-bottom", "primer umbral superado"),
    2: ("ico-warning", "segundo umbral superado"),
    3: ("ico-error", "tercer umbral superado"),
}


def demora_accesible(tiempo, nivel):
    partes = [int(p) for p in tiempo.split(":")]
    h, m, s = ([0] + partes)[-3:]
    texto = []
    if h:
        texto.append(f"{h} hora" + ("s" if h > 1 else ""))
    if m:
        texto.append(f"{m} minuto" + ("s" if m > 1 else ""))
    if s:
        texto.append(f"{s} segundo" + ("s" if s > 1 else ""))
    return f"Demora de {' '.join(texto)}, {NIVELES[nivel][1]}"


# ---------------------------------------------------------------------------
# El salón de ejemplo: restaurante 1, siete mesas ocupadas (plan de 1·P6)
# ---------------------------------------------------------------------------
# Un pedido es (cantidad, plato, [opciones]). "pend" son los confirmados sin
# mandar ("Pendientes") e "ing" los mandados ("Ingresadas"), por categoría.

SALON = {
    1: dict(comensales=["Gonzalo", "Inés"], ocupada="15 min", total="3000", pagado="0",
            nivel=0, tiempo="04:12", ayuda=False,
            pend=[("Bebidas", [(2, "Limonada", [])]),
                  ("Entradas", [(1, "Provoleta", ["Con chimichurri"])])],
            ing=[],
            solicitudes=[dict(comensal="Gonzalo", monto="1500", medio="POS", propina="150")]),
    2: dict(comensales=["Carla"], ocupada="50 min", total="4000", pagado="3000",
            nivel=2, tiempo="24:10", ayuda=False,
            pend=[("Postres", [(1, "Flan casero", ["Con dulce de leche"])])],
            ing=[("Principales", [(1, "Milanesa napolitana", ["Con papas fritas"])])],
            solicitudes=[dict(comensal="Carla", monto="1000", medio="Efectivo", propina=None)]),
    3: dict(comensales=["Diego", "Elena", "Facundo"], ocupada="1 h 05 min", total="8400", pagado="3000",
            nivel=1, tiempo="18:30", ayuda=False,
            pend=[],
            ing=[("Entradas", [(3, "Empanada de carne", ["Cortada a cuchillo"])]),
                 ("Principales", [(2, "Bife de chorizo", ["A punto", "Con puré"]),
                                  (1, "Ñoquis de papa", ["Salsa mixta"])])],
            solicitudes=[]),
    4: dict(comensales=["Ana", "Beto"], ocupada="25 min", total="5000", pagado="2000",
            nivel=1, tiempo="12:05", ayuda=True,
            pend=[("Principales", [(1, "Milanesa napolitana", ["Con papas fritas", "Sin jamón"]),
                                   (1, "Ravioles de ricota", ["Salsa fileto"]),
                                   (1, "Pollo al verdeo", [])])],
            ing=[("Entradas", [(2, "Bastones de muzzarella", [])])],
            solicitudes=[dict(comensal="Ana", monto="1500", medio="Efectivo", propina=None)]),
    5: dict(comensales=["Mara", "Nico", "Olga", "Pablo"], ocupada="40 min", total="7200", pagado="0",
            nivel=2, tiempo="21:40", ayuda=False,
            pend=[("Bebidas", [(1, "Agua con gas", [])])],
            ing=[("Entradas", [(2, "Rabas", [])]),
                 ("Principales", [(2, "Risotto de hongos", [])])],
            solicitudes=[]),
    6: dict(comensales=["Tomás"], ocupada="menos de 1 min", total="0", pagado="0",
            nivel=None, tiempo=None, ayuda=False, pend=[], ing=[], solicitudes=[]),
    7: dict(comensales=["Raúl", "Sofía"], ocupada="1 h 20 min", total="9800", pagado="0",
            nivel=3, tiempo="1:05:12", ayuda=False,
            pend=[("Postres", [(2, "Tiramisú", [])])],
            ing=[("Principales", [(1, "Trucha grillada", ["Con vegetales"]),
                                  (1, "Sorrentinos de jamón y queso", ["Salsa rosa"])])],
            solicitudes=[]),
}


def salon(**cambios):
    """Una copia del salón con los cambios de un estado: {numero: {campo: valor}} o None para quitar la mesa."""
    s = copy.deepcopy(SALON)
    for numero, cambio in cambios.items():
        n = int(numero.lstrip("m"))
        if cambio is None:
            del s[n]
        else:
            s[n].update(cambio)
    return s


def insignia(s):
    return sum(1 for m in s.values() for sol in m["solicitudes"] if sol.get("estado") != "oculta")


# ---------------------------------------------------------------------------
# Piezas (secciones 4 y 5)
# ---------------------------------------------------------------------------

def barra(activa, numero):
    def item(clave, icono, rotulo, insig=None):
        clase = "item activo" if clave == activa else "item"
        extra = ""
        if insig:
            desc = "1 solicitud de cobro" if insig == 1 else f"{insig} solicitudes de cobro"
            extra = f'<span class="insignia" aria-label="{desc}">{insig if insig < 100 else "99+"}</span>'
        return f'<span class="{clase}"><span class="pildora-icono"><span class="ico {icono}"></span>{extra}</span>{rotulo}</span>'
    return (
        '<nav class="barra">'
        '<img class="logo logo-40" src="../recursos/logo.png" alt="">'
        + item("ordenes", "ico-receipt-long", "Órdenes")
        + item("pagos", "ico-payments", "Pagos", numero)
        + "</nav>"
    )


def pestanas(activa):
    def p(clave, rotulo):
        clase = "pestana activa" if clave == activa else "pestana"
        return f'<span class="{clase}" role="tab"><span class="rotulo">{rotulo}</span></span>'
    return f'<div class="pestanas" role="tablist">{p("pend", "Pendientes")}{p("ing", "Ingresadas")}</div>'


def atencion(s, pantalla):
    """DS-25: una píldora por mesa en el segundo o el tercer nivel, y por mesa que pide ayuda, por número de mesa.
    Tocarla lleva a la tarjeta de esa mesa en "Órdenes"."""
    chips = []
    for numero in sorted(s):
        mesa = s[numero]
        nivel = None if (mesa["nivel"] is None or saldada(mesa)) else mesa["nivel"]
        if nivel in (2, 3):
            icono = NIVELES[nivel][0]
            desc = f"Mesa {numero}, {NIVELES[nivel][1]}" + (", pide ayuda" if mesa["ayuda"] else "")
            ayuda = '<span class="ico ico-support-agent"></span>' if mesa["ayuda"] else ""
            chips.append(f'<span class="chip-atencion demora-{nivel}" role="button" aria-label="{desc}">'
                         f'<span class="ico {icono}"></span>Mesa {numero}{ayuda}</span>')
        elif mesa["ayuda"]:
            chips.append(f'<span class="chip-atencion ayuda" role="button" aria-label="Mesa {numero}, pide ayuda">'
                         f'<span class="ico ico-support-agent"></span>Mesa {numero}</span>')
    if not chips:
        chips = ['<span class="nada">Ninguna mesa con demora ni pedido de ayuda</span>'] if pantalla == "pagos" else []
    return f'<div class="atencion" role="group" aria-label="Mesas que necesitan atención">{"".join(chips)}</div>'


def franja_superior(pantalla, pestana, s):
    """DS-19: la franja blanca de arriba: las pestañas en "Órdenes" y la franja de atención (DS-25) cuando hay datos."""
    partes = [pestanas(pestana)] if pantalla == "ordenes" else []
    if s is not None:
        partes.append(atencion(s, pantalla))
    if not partes:
        return ""
    return f'<div class="franja-superior">{"".join(partes)}</div>'


def sin_conexion():
    return '<div class="sin-conexion" role="status"><span class="ico ico-cloud-off"></span>Sin conexión. Lo que ves puede no estar al día.</div>'


def grupos_html(grupos):
    salida = []
    for categoria, pedidos in grupos:
        filas = []
        for cant, plato, opciones in pedidos:
            ops = f'<span class="opciones">{" · ".join(escape(o) for o in opciones)}</span>' if opciones else ""
            filas.append(f'<div class="pedido"><div class="linea tab">{cant} × {escape(plato)}</div>{ops}</div>')
        salida.append(f'<div class="grupo"><span class="categoria">{categoria}</span>{"".join(filas)}</div>')
    return "".join(salida)


AVISOS = {"error": "ico-error", "exito": "ico-check", "info": "ico-info"}


def aviso_tarjeta(tipo, texto):
    return f'<div class="aviso aviso-{tipo}" role="status"><span class="ico {AVISOS[tipo]}"></span><span class="texto">{texto}</span></div>'


def boton(variante, rotulo, estado="normal", ancho=True, icono=None):
    clases = ["btn", f"btn-{variante}"]
    if ancho:
        clases.append("btn-ancho")
    if estado == "deshabilitado":
        clases.append("deshabilitado")
        return f'<span class="{" ".join(clases)}" role="button" aria-disabled="true">{rotulo}</span>'
    if estado == "curso":
        return f'<span class="{" ".join(clases)}" role="button" aria-disabled="true"><span class="indicador"></span>{rotulo}</span>'
    ico = f'<span class="ico {icono}"></span>' if icono else ""
    return f'<span class="{" ".join(clases)}" role="button">{ico}{rotulo}</span>'


def tarjeta_ordenes(numero, mesa, pestana, alterna=False):
    """Tarjeta de mesa en "Órdenes" (sección 5.1). mesa puede traer 'mensaje' y 'boton'."""
    sin_crono = mesa["nivel"] is None or saldada(mesa)
    nivel = 0 if sin_crono else mesa["nivel"]
    clase_cab = f"cabecera nivel-{nivel}" + (" alterna" if alterna else "")
    pildora = ""
    if not sin_crono:
        icono = NIVELES[nivel][0]
        pildora = (f'<span class="pildora" aria-label="{demora_accesible(mesa["tiempo"], nivel)}">'
                   f'<span class="ico {icono}"></span>{mesa["tiempo"]}</span>')
    nombres = ", ".join(mesa["comensales"])
    cab = (f'<div class="{clase_cab}">'
           f'<div class="fila1"><span class="t-mesa">Mesa {numero}</span>{pildora}</div>'
           f'<span class="meta"><span class="ico ico-group"></span><span>{comensales_texto(mesa["comensales"])} · {nombres}</span></span>'
           f'<span class="meta"><span class="ico ico-schedule"></span><span>Ocupada hace {mesa["ocupada"]}</span></span>'
           "</div>")
    if sin_consumo(mesa):
        montos = '<div class="montos sin-consumo">Sin consumo</div>'
    else:
        montos = f'<div class="montos">Pagado <b>{pesos(mesa["pagado"])}</b> de <b>{pesos(mesa["total"])}</b></div>'
    ayuda = ('<div class="ayuda"><span class="pide-ayuda" aria-label="Pedido de ayuda">'
             '<span class="ico ico-support-agent"></span>Pide ayuda</span></div>') if mesa["ayuda"] else ""
    grupos = mesa["pend"] if pestana == "pend" else mesa["ing"]
    lista = grupos_html(grupos) if grupos else '<span class="vacio-tarjeta">Sin pedidos</span>'
    pedidos = f'<div class="zona"><div class="zona-titulo">Pedidos</div>{lista}</div>'
    pie = []
    if mesa.get("mensaje"):
        pie.append(aviso_tarjeta(*mesa["mensaje"]))
    if pestana == "pend" and grupos:
        estado = mesa.get("boton", "normal")
        if estado == "mandando":
            pie.append(boton("primario", "Mandando…", "curso"))
        elif estado == "actualizando":
            pie.append(boton("primario", "Actualizando…", "curso"))
        else:
            pie.append(boton("primario", "Mandar a cocina"))
    pie = f'<div class="pie">{"".join(pie)}</div>' if pie else ""
    return f'<article class="tarjeta" data-mesa="{numero}">{cab}<div class="cuerpo">{montos}{ayuda}{pedidos}{pie}</div></article>'


def solicitud_html(sol):
    """Tarjeta de solicitud de cobro (sección 5.5)."""
    estado = sol.get("estado", "normal")
    if sol["comensal"]:
        comensal = f'<span class="comensal">{escape(sol["comensal"])}</span>'
    else:
        comensal = '<span class="comensal"><span class="ico ico-person-off"></span><span>Comensal sin identificar</span></span>'
    if estado == "eliminando":
        eliminar = boton("destructivo-texto", "Eliminando…", "curso", ancho=False)
    elif estado in ("confirmando", "actualizando"):
        # RNF-6: mientras se confirma, o se actualiza después de un fallo, nada de la solicitud se toca.
        eliminar = boton("destructivo-texto", "Eliminar", "deshabilitado", ancho=False)
    else:
        eliminar = boton("destructivo-texto", "Eliminar", ancho=False, icono="ico-delete")
    partes = [
        f'<div class="fila fila1">{comensal}{eliminar}</div>',
        f'<div class="fila"><span class="monto-solicitud">{pesos(sol["monto"])}</span><span class="etiqueta">{sol["medio"]}</span></div>',
    ]
    if sol.get("propina"):
        partes.append(f'<span class="nota">Propina {pesos(sol["propina"])}</span>')
    if not sol["comensal"]:
        partes.append('<div class="explicacion"><span class="ico ico-info"></span><span>No se puede confirmar sin comensal. '
                      'Registra el monto como cobro manual y después elimina esta solicitud.</span></div>')
        partes.append(boton("primario", "Confirmar pago", "deshabilitado"))
    elif estado == "eliminando":
        partes.append(boton("primario", "Confirmar pago", "deshabilitado"))
    elif sol.get("mensaje"):
        partes.append(aviso_tarjeta(*sol["mensaje"]))
        partes.append(boton("primario", "Confirmar pago"))
    elif estado == "confirmando":
        partes.append(boton("primario", "Confirmando…", "curso"))
    elif estado == "actualizando":
        partes.append(boton("primario", "Actualizando…", "curso"))
    else:
        partes.append(boton("primario", "Confirmar pago"))
    return f'<div class="solicitud">{"".join(partes)}</div>'


def tarjeta_pagos(numero, mesa):
    """Tarjeta de mesa en "Pagos" (sección 5.4), lote 1: sin cobros ni "Atendido"."""
    cab = (f'<div class="cabecera nivel-0"><div class="fila1"><span class="t-mesa">Mesa {numero}</span>'
           f'<span class="t-chico">{comensales_texto(mesa["comensales"])}</span></div></div>')
    sols = [s for s in mesa["solicitudes"] if s.get("estado") != "oculta"]
    cuerpo = ('<div class="zona">' + "".join(solicitud_html(s) for s in sols) + "</div>") if sols \
        else '<span class="vacio-tarjeta">Sin solicitudes de cobro</span>'
    total, pagado = Decimal(mesa["total"]), Decimal(mesa["pagado"])
    porcentaje = 100 if total == 0 else min(100, round(pagado * 100 / total))
    if mesa.get("cierre") == "cerrando":
        cerrar = boton("destructivo-borde", "Cerrando…", "curso")
    else:
        cerrar = boton("destructivo-borde", "Cerrar mesa")
    aviso = aviso_tarjeta(*mesa["mensaje"]) if mesa.get("mensaje") else ""
    if sin_consumo(mesa):
        # DS-27: sin consumo no hay nada que cobrar: ni barra ni "Saldada".
        estado_pie = '<span class="sin-consumo">Sin consumo</span>'
    else:
        if saldada(mesa):
            saldo = '<span class="saldo c-exito"><span class="ico ico-check"></span>Saldada</span>'
        else:
            saldo = f'<span class="saldo c-pendiente">Pendiente {pesos(total - pagado)}</span>'
        estado_pie = (f'<span class="linea">Pagado <b>{pesos(pagado)}</b> de <b>{pesos(total)}</b></span>'
                      f'<div class="progreso" role="progressbar" aria-valuenow="{porcentaje}"><span style="width: {porcentaje}%"></span></div>'
                      f"{saldo}")
    pie = f'<div class="pie-pagos">{estado_pie}{aviso}{cerrar}</div>'
    return f'<article class="tarjeta" data-mesa="{numero}">{cab}<div class="cuerpo">{cuerpo}</div>{pie}</article>'


ESTADOS_PANTALLA = {
    ("ordenes", "carga"): '<div class="estado" role="status"><span class="indicador indicador-estado"></span><span class="linea">Cargando mesas…</span></div>',
    ("ordenes", "error"): ('<div class="estado estado-error"><span class="ico ico-estado ico-error"></span>'
                           '<span class="titulo">No se pudieron cargar las mesas</span>'
                           '<span class="linea">La app vuelve a consultar sola en unos segundos.</span>'
                           '<span class="btn btn-secundario" role="button">Volver a cargar</span></div>'),
    ("ordenes", "vacio"): ('<div class="estado estado-vacio"><span class="ico ico-estado ico-receipt-long"></span>'
                           '<span class="titulo">No hay mesas ocupadas</span>'
                           '<span class="linea">Cuando un comensal ocupe una mesa, aparece acá.</span></div>'),
    ("ordenes", "ingresadas-vacia"): ('<div class="estado estado-vacio"><span class="ico ico-estado ico-receipt-long"></span>'
                                      '<span class="titulo">No hay pedidos en cocina</span>'
                                      '<span class="linea">Los pedidos que mandes a cocina aparecen acá.</span></div>'),
    ("pagos", "carga"): '<div class="estado" role="status"><span class="indicador indicador-estado"></span><span class="linea">Cargando pagos…</span></div>',
    ("pagos", "error"): ('<div class="estado estado-error"><span class="ico ico-estado ico-error"></span>'
                         '<span class="titulo">No se pudieron cargar los pagos</span>'
                         '<span class="linea">La app vuelve a consultar sola en unos segundos.</span>'
                         '<span class="btn btn-secundario" role="button">Volver a cargar</span></div>'),
    ("pagos", "vacio"): ('<div class="estado estado-vacio"><span class="ico ico-estado ico-payments"></span>'
                         '<span class="titulo">No hay mesas ocupadas</span>'
                         '<span class="linea">Cuando un comensal ocupe una mesa, aparece acá.</span></div>'),
}


# ---------------------------------------------------------------------------
# Diálogos de "Pagos" (sección 6.3)
# ---------------------------------------------------------------------------

def dialogo_confirmar(numero, sol, en_curso=False):
    propina = pesos(sol["propina"]) if sol.get("propina") else pesos("0")
    con_propina = pesos(Decimal(sol["monto"]) + Decimal(sol.get("propina") or "0"))
    if en_curso:
        acciones = boton("secundario", "Volver", "deshabilitado", ancho=False) + boton("primario", "Confirmando…", "curso", ancho=False)
    else:
        acciones = boton("secundario", "Volver", ancho=False) + boton("primario", "Confirmar pago", ancho=False)
    return ('<div class="dialogo" role="dialog" aria-modal="true">'
            f'<h2 class="t-titulo">¿Confirmar el pago de la mesa {numero}?</h2>'
            '<div class="pares">'
            f'<div class="par"><span class="rotulo">Comensal</span><span class="valor">{escape(sol["comensal"])}</span></div>'
            f'<div class="par"><span class="rotulo">Monto</span><span class="valor">{pesos(sol["monto"])}</span></div>'
            f'<div class="par"><span class="rotulo">Propina</span><span class="valor">{propina}</span></div>'
            f'<div class="par"><span class="rotulo">Total con propina</span><span class="valor">{con_propina}</span></div>'
            f'<div class="par"><span class="rotulo">Tipo de pago</span><span class="valor">{sol["medio"]}</span></div>'
            "</div>"
            f'<div class="acciones">{acciones}</div></div>')


def dialogo_cierre(numero, mesa, en_curso=False):
    total, pagado = Decimal(mesa["total"]), Decimal(mesa["pagado"])
    pendiente = max(Decimal("0"), total - pagado)
    volver = boton("secundario", "Volver", "deshabilitado" if en_curso else "normal", ancho=False)
    sols = [s for s in mesa["solicitudes"] if s.get("estado") != "oculta"]
    if len(sols) == 1:
        quien = escape(sols[0]["comensal"]) if sols[0]["comensal"] else "sin comensal"
        texto = (f'La solicitud de cobro de {quien} por {pesos(sols[0]["monto"])} sigue sin confirmar. '
                 "Al cerrar la mesa, se descarta.")
    elif sols:
        suma = pesos(sum(Decimal(s["monto"]) for s in sols))
        texto = f"{len(sols)} solicitudes de cobro, por {suma}, siguen sin confirmar. Al cerrar la mesa, se descartan."
    pendientes = aviso_tarjeta("info", texto) if sols else ""
    if saldada(mesa):
        titulo = f"¿Cerrar la mesa {numero}?"
        mensaje = ('<span class="ico ico-info"></span><span>La mesa no tiene consumo.</span>' if sin_consumo(mesa)
                   else '<span class="ico ico-check"></span><span>La mesa pagó el total.</span>')
        cuerpo = (f'<div class="mensaje-cierre">{mensaje}</div>'
                  '<div class="pares">'
                  f'<div class="par"><span class="rotulo">Total</span><span class="valor">{pesos(total)}</span></div>'
                  f'<div class="par"><span class="rotulo">Pagado</span><span class="valor">{pesos(pagado)}</span></div>'
                  f'<div class="par"><span class="rotulo">Pendiente</span><span class="valor">{pesos(pendiente)}</span></div>'
                  + ('<span class="par-nota">Diferencia por redondeo.</span>' if pendiente > 0 else "")
                  + "</div>")
        accion = boton("primario", "Cerrando…", "curso", ancho=False) if en_curso else boton("primario", "Cerrar mesa", ancho=False)
    else:
        titulo = f"¿Cerrar la mesa {numero} con saldo pendiente?"
        cuerpo = (f'<div class="bloque-saldo" aria-label="Quedan {pesos(pendiente).replace("&nbsp;", " ")} sin cobrar">'
                  '<span class="ico ico-warning"></span>'
                  f'<div><div class="rotulo">Quedan sin cobrar</div><div class="monto">{pesos(pendiente)}</div></div></div>'
                  '<div class="pares">'
                  f'<div class="par"><span class="rotulo">Total</span><span class="valor">{pesos(total)}</span></div>'
                  f'<div class="par"><span class="rotulo">Pagado</span><span class="valor">{pesos(pagado)}</span></div>'
                  "</div>")
        accion = boton("destructivo-lleno", "Cerrando…", "curso", ancho=False) if en_curso else boton("destructivo-lleno", "Cerrar con saldo", ancho=False)
    return ('<div class="dialogo" role="dialog" aria-modal="true">'
            f'<h2 class="t-titulo">{titulo}</h2>{cuerpo}{pendientes}'
            f'<div class="acciones">{volver}{accion}</div></div>')


# ---------------------------------------------------------------------------
# Los estados de las tablas 7.2 y 7.3
# ---------------------------------------------------------------------------
# Cada estado: id, pantalla, nombre, qué se ve, criterios, ticket y cómo se dibuja.

M4_ING_ENVIADO = SALON[4]["ing"] + SALON[4]["pend"]
GONZALO = SALON[1]["solicitudes"][0]


def e(ident, nombre, que, criterios, ticket, **dibujo):
    pantalla = "ordenes" if ident.startswith("O") else "pagos"
    return dict(id=ident, pantalla=pantalla, nombre=nombre, que=que, criterios=criterios, ticket=ticket, **dibujo)


ESTADOS = [
    # ---------------- "Órdenes" (7.2) ----------------
    e("O-01", "Carga", "La barra lateral con «Órdenes» activa, las pestañas y el indicador de carga.",
      "DoD de Frontend, HU-01.h3", "TK-09, TK-11", pestana="pend", estado="carga", insignia=0),
    e("O-02", "Error", "El estado de error con «Volver a cargar».",
      "DoD de Frontend", "TK-09", pestana="pend", estado="error", insignia=0),
    e("O-03", "Vacío", "«No hay mesas ocupadas».",
      "DoD de Frontend", "TK-09", pestana="pend", estado="vacio", insignia=0),
    e("O-04", "«Pendientes» con seis mesas",
      "Las mesas 1, 2 y 4 arriba y 5, 6 y 7 abajo, en 3 columnas y sin desplazamiento horizontal: la segunda fila asoma con su cabecera y sigue con desplazamiento vertical. Pedidos por categoría, «Mandar a cocina» en cada tarjeta con pedidos, la franja de atención con las mesas 2, 4, 5 y 7 (DS-25) y la insignia 3 sobre «Pagos».",
      "HU-02.c1, HU-02.c2, HU-02.c3, HU-02.h7, HU-01.c1, HU-01.h6, DoD de TK-09", "TK-09, TK-11", pestana="pend", salon={}),
    e("O-05", "«Ingresadas»",
      "Solo los pedidos mandados de las mesas 2, 3, 4, 5 y 7, sin «Mandar a cocina». La mesa 3 tiene todo en «Ingresadas» y el cronómetro sigue corriendo.",
      "HU-02.c3, HU-02.h2, HU-02.h3", "TK-09, TK-10", pestana="ing", salon={}),
    e("O-06", "Mesa sin pedidos",
      "«Pendientes» desplazada hasta abajo: la mesa 6, recién ocupada, con «Sin pedidos», «Sin consumo» (DS-27) y sin cronómetro. La mesa 3, con todo en «Ingresadas», no está.",
      "HU-02.h1, HU-02.h2", "TK-09", pestana="pend", salon={}, desplazar="fin"),
    e("O-07", "«Ingresadas» vacía", "«No hay pedidos en cocina», al empezar el turno.",
      "HU-02.h2, DoD de Frontend", "TK-09", pestana="ing", estado="ingresadas-vacia", insignia=0),
    e("O-08", "Tarjeta completa",
      "La mesa 4: «Mesa 4», «2 comensales · Ana, Beto», «Pagado $ 2.000,00 de $ 5.000,00» (DS-24), «Ocupada hace 25 min» y «Pide ayuda», sin ningún email. Es el mismo momento que O-04.",
      "HU-02.c4, HU-02.h5", "TK-10", pestana="pend", salon={}),
    e("O-09", "Los cuatro niveles de demora",
      "Mesa 1 en el nivel 0, mesa 4 en el 1 y mesa 5 en el 2. La mesa 7, en el tercer nivel, aparece dos veces: en la fase Rojo 700 y en la fase Rojo 800 (DS-14, DS-21). No son dos mesas: es la misma mesa en los dos momentos del parpadeo. Cada tarjeta muestra un solo pedido, para que la segunda fila entre en la imagen.",
      "HU-02.c5", "TK-10", pestana="pend", niveles=True),
    e("O-10", "Mesa saldada",
      "«Ingresadas» después de que la mesa 3 queda saldada: la cabecera en el nivel 0, sin píldora, y «Ocupada hace 1 h 05 min».",
      "HU-02.h4", "TK-10", pestana="ing", salon={"m3": {"pagado": "8400"}}),
    e("O-11", "Sin conexión", "El aviso sin conexión arriba, y las tarjetas debajo.",
      "HU-02.h6", "TK-09", pestana="pend", salon={}, sin_conexion=True),
    e("O-12", "«Mandar a cocina» terminado",
      "La mesa 4 sale de «Pendientes» porque ya no tiene pedidos para mandar (HU-02.h2), y el aviso al pie dice «Pedidos de la mesa 4 mandados a cocina.» (DS-20). La mesa 5 sigue en «Pendientes».",
      "HU-04.c1", "TK-12", pestana="pend", salon={"m4": {"pend": [], "ing": M4_ING_ENVIADO}},
      aviso="Pedidos de la mesa 4 mandados a cocina."),
    e("O-12b", "«Mandar a cocina» terminado, en «Ingresadas»",
      "Segunda imagen de O-12 (DS-23): «Ingresadas» con los cuatro pedidos de la mesa 4: los tres que mandó y el que ya estaba.",
      "HU-04.c1", "TK-12", pestana="ing", salon={"m4": {"pend": [], "ing": M4_ING_ENVIADO}}),
    e("O-13", "«Mandar a cocina» en curso", "La mesa 4 con «Mandando…», sin poder tocarlo.",
      "HU-04.h5", "TK-12", pestana="pend", desplazar="4", salon={"m4": {"boton": "mandando"}}),
    e("O-14", "Envío fallido", "La mesa 4 con el aviso de error y el botón en «Actualizando…».",
      "HU-04.h1", "TK-12", pestana="pend", desplazar="4",
      salon={"m4": {"boton": "actualizando", "mensaje": ("error", "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar.")}}),
    e("O-15", "Envío a medias",
      "La mesa 4 mandó sus tres pedidos: dos pasaron a «Ingresadas», y el que falló sigue en la lista con «1 pedido no se mandó a cocina.».",
      "HU-04.h2", "TK-12", pestana="pend", desplazar="4",
      salon={"m4": {"pend": [("Principales", [(1, "Ravioles de ricota", ["Salsa fileto"])])],
                    "mensaje": ("error", "1 pedido no se mandó a cocina.")}}),
    e("O-16", "Pedido que llegó durante el envío",
      "La mesa 4 con el aviso de información y el pedido nuevo en la lista; los tres que el mozo veía pasaron a «Ingresadas».",
      "HU-04.h4", "TK-12", pestana="pend", desplazar="4",
      salon={"m4": {"pend": [("Bebidas", [(1, "Agua sin gas", [])])],
                    "mensaje": ("info", "Llegó un pedido nuevo durante el envío y quedó en Pendientes.")}}),

    # ---------------- "Pagos" (7.3) ----------------
    e("P-01", "Carga", "La barra lateral con «Pagos» activa y el indicador de carga.",
      "DoD de Frontend", "TK-14", estado="carga", insignia=0),
    e("P-02", "Error", "El estado de error con «Volver a cargar».",
      "DoD de Frontend", "TK-14", estado="error", insignia=0),
    e("P-03", "Vacío", "«No hay mesas ocupadas».",
      "DoD de Frontend", "TK-14", estado="vacio", insignia=0),
    e("P-04", "Con datos",
      "Una tarjeta por mesa activa, en 3 columnas. Las mesas 3, 5, 6 y 7 sin solicitudes, con «Sin solicitudes de cobro». Las solicitudes de Gonzalo, Carla y Ana con el nombre, el monto, el medio de pago, «Confirmar pago» y «Eliminar». La franja de atención con las mesas 2, 4, 5 y 7 (DS-25), la insignia 3 sobre «Pagos», y el pie de cada mesa con lo pagado y lo pendiente, o «Sin consumo» en la mesa 6 (DS-27), y «Cerrar mesa».",
      "HU-06.c1, HU-06.c2, HU-06.h1, HU-06.h4, HU-06.h6, HU-08.c1", "TK-14, TK-16", salon={}),
    e("P-05", "Sin comensal identificado",
      "La mesa 3 con una solicitud de «Comensal sin identificar», «Confirmar pago» deshabilitado y la explicación de RF-25 a la vista, sin «Registrar cobro», que en el lote 1 no existe (DS-6, DS-26). La insignia sube a 4.",
      "HU-06.h7, HU-07.h5", "TK-14, TK-15",
      salon={"m3": {"solicitudes": [dict(comensal=None, monto="500", medio="Efectivo", propina=None)]}}),
    e("P-06", "Eliminando", "La solicitud de Carla, en la mesa 2, con «Eliminando…» y la insignia en 3.",
      "HU-07.c3", "TK-15",
      salon={"m2": {"solicitudes": [dict(SALON[2]["solicitudes"][0], estado="eliminando")]}}),
    e("P-06b", "Eliminando, después",
      "Segunda imagen de P-06 (DS-23): la mesa 2 sin la solicitud, con «Sin solicitudes de cobro», la insignia en 2 y el aviso «Solicitud de Carla eliminada en la mesa 2.» (DS-29).",
      "HU-07.c3", "TK-15", salon={"m2": {"solicitudes": []}}, aviso="Solicitud de Carla eliminada en la mesa 2."),
    e("P-07", "Diálogo «Confirmar pago»",
      "El diálogo de la solicitud de Gonzalo, con la mesa en el título: Comensal, Monto, Propina, Total con propina y Tipo de pago (DS-31), con «Volver» y «Confirmar pago».",
      "HU-07.c1, HU-07.h4", "TK-15", salon={}, dialogo=("confirmar", 1, False)),
    e("P-08", "Confirmando",
      "El diálogo con «Confirmando…» y «Volver» deshabilitado; detrás, la solicitud con «Confirmar pago» en curso y «Eliminar» deshabilitado.",
      "HU-07.c2, RNF-6", "TK-15",
      salon={"m1": {"solicitudes": [dict(GONZALO, estado="confirmando")]}}, dialogo=("confirmar", 1, True)),
    e("P-08b", "Confirmando, después de un fallo",
      "Segunda imagen de P-08 (DS-23): «/pay» falló o no respondió, y el diálogo ya se cerró. La solicitud de Gonzalo sigue con «Confirmar pago» en curso, ahora «Actualizando…», y «Eliminar» deshabilitado, hasta que la app termina de actualizar las solicitudes. Recién ahí se ve P-10 o P-11 (RNF-6).",
      "HU-07.h1, RNF-6", "TK-15", salon={"m1": {"solicitudes": [dict(GONZALO, estado="actualizando")]}}),
    e("P-09", "Pago confirmado",
      "La solicitud de Gonzalo ya no está, lo pagado de la mesa 1 subió en $ 1.500,00 (sin la propina), la insignia baja a 2 y el aviso al pie dice «Pago de Gonzalo confirmado en la mesa 1.» (DS-29).",
      "HU-07.c2", "TK-15", salon={"m1": {"solicitudes": [], "pagado": "1500"}}, aviso="Pago de Gonzalo confirmado en la mesa 1."),
    e("P-10", "Confirmar o eliminar falló",
      "La solicitud de Gonzalo como quedó después de actualizar: sigue ahí, con el aviso de error dentro, que dice el resultado y queda hasta la próxima acción sobre esa tarjeta, y «Confirmar pago» otra vez disponible (DS-29).",
      "HU-07.h1", "TK-15",
      salon={"m1": {"solicitudes": [dict(GONZALO, mensaje=("error", "No se pudo confirmar el pago, y la solicitud sigue pendiente. Puedes volver a intentar."))]}}),
    e("P-11", "La solicitud ya no está",
      "La otra tablet la confirmó primero: la mesa 1 sin la solicitud, con lo pagado en $ 1.500,00, y el aviso «La solicitud de Gonzalo en la mesa 1 ya no está. No se confirmó ningún pago.».",
      "HU-07.h2", "TK-15", salon={"m1": {"solicitudes": [], "pagado": "1500"}},
      aviso="La solicitud de Gonzalo en la mesa 1 ya no está. No se confirmó ningún pago."),
    e("P-12", "Sin conexión", "El aviso sin conexión arriba, y las tarjetas debajo.",
      "HU-06.h5", "TK-14", salon={}, sin_conexion=True),
    e("P-13", "Diálogo de cierre, pagó el total",
      "«¿Cerrar la mesa 3?» con la mesa 3 saldada: «La mesa pagó el total.», Total, Pagado y Pendiente, con «Volver» y «Cerrar mesa».",
      "HU-08.c2, HU-08.h1, HU-08.h6", "TK-16", salon={"m3": {"pagado": "8400"}}, dialogo=("cierre", 3, False)),
    e("P-13b", "Diálogo de cierre, diferencia por redondeo",
      "Segunda imagen de P-13 (DS-23): la mesa 3 con $ 8.399,99 pagados. «La mesa pagó el total.», sin advertencia, con «Pendiente $ 0,01» y «Diferencia por redondeo.».",
      "HU-08.c2, HU-08.h6, HU-08.h7", "TK-16", salon={"m3": {"pagado": "8399.99"}}, dialogo=("cierre", 3, False)),
    e("P-14", "Diálogo de cierre con saldo",
      "«¿Cerrar la mesa 2 con saldo pendiente?»: el bloque «Quedan sin cobrar» con $ 1.000,00, Total y Pagado, y el aviso de que la solicitud de Carla por $ 1.000,00 sigue sin confirmar y se descarta al cerrar (DS-31), con «Volver» y «Cerrar con saldo».",
      "HU-08.c3, HU-08.h1, HU-08.h6", "TK-16", salon={}, dialogo=("cierre", 2, False)),
    e("P-15", "Cerrando",
      "El diálogo con «Cerrando…» y «Volver» deshabilitado; detrás, «Cerrar mesa» de la mesa 2 en curso. No se puede volver a tocar.",
      "HU-08.h2", "TK-16", salon={"m2": {"cierre": "cerrando"}}, dialogo=("cierre", 2, True)),
    e("P-16", "Cierre fallido",
      "La mesa 2 después de actualizar: sigue abierta, con el aviso de error en su pie, que dice el resultado y queda hasta la próxima acción sobre esa tarjeta, y «Cerrar mesa» disponible (DS-29).",
      "HU-08.h3", "TK-16", desplazar="2",
      salon={"m2": {"mensaje": ("error", "No se pudo cerrar la mesa, y sigue abierta. Puedes volver a intentar.")}}),
    e("P-17", "Mesa ya cerrada en otra tablet",
      "El aviso «La mesa 2 ya estaba cerrada.», y la mesa 2 fuera de la grilla, con su solicitud.",
      "HU-08.h4", "TK-16", salon={"m2": None}, aviso="La mesa 2 ya estaba cerrada."),
    e("P-18", "Mesa cerrada",
      "La grilla sin la mesa 2, la insignia en 2 (la solicitud de Carla se fue con la mesa) y el aviso «Mesa 2 cerrada.».",
      "HU-08.c4, HU-08.h5", "TK-16", salon={"m2": None}, aviso="Mesa 2 cerrada."),
]


# ---------------------------------------------------------------------------
# Página
# ---------------------------------------------------------------------------

TITULOS = {"ordenes": "Órdenes", "pagos": "Pagos"}
SECCION = {"ordenes": "7.2", "pagos": "7.3"}


def salon_de(est):
    if est.get("niveles"):
        # O-09: cada tarjeta muestra un solo pedido y sin "Pide ayuda", para que
        # las cabeceras de la segunda fila entren en los 600 dp.
        return salon(m1={"pend": SALON[1]["pend"][1:]},
                     m4={"pend": [("Principales", SALON[4]["pend"][0][1][2:])], "ayuda": False})
    return salon(**est["salon"])


def grilla(est):
    if est.get("niveles"):
        # O-09: un nivel por tarjeta; la mesa 7 dos veces, una por fase (DS-21).
        s = salon_de(est)
        tarjetas = [tarjeta_ordenes(1, s[1], "pend"), tarjeta_ordenes(4, s[4], "pend"),
                    tarjeta_ordenes(5, s[5], "pend"), tarjeta_ordenes(7, s[7], "pend"),
                    tarjeta_ordenes(7, s[7], "pend", alterna=True)]
        return tarjetas, insignia(s)
    s = salon(**est["salon"])
    tarjetas = []
    for numero in sorted(s):
        mesa = s[numero]
        if est["pantalla"] == "ordenes":
            pestana = est["pestana"]
            grupos = mesa["pend"] if pestana == "pend" else mesa["ing"]
            # HU-02.h2: en "Pendientes", la mesa sin ningún pedido aparece con "Sin pedidos";
            # la que solo tiene "Ingresadas" no aparece. En "Ingresadas", solo las que tienen pedidos ahí.
            if pestana == "pend" and not grupos and mesa["ing"]:
                continue
            if pestana == "ing" and not grupos:
                continue
            tarjetas.append(tarjeta_ordenes(numero, mesa, pestana))
        else:
            tarjetas.append(tarjeta_pagos(numero, mesa))
    return tarjetas, insignia(s)


def pagina(est):
    p = est["pantalla"]
    partes = []
    if est.get("sin_conexion"):
        partes.append(sin_conexion())
    numero = est.get("insignia")
    capa = ""
    if "estado" in est:
        franja = franja_superior(p, est.get("pestana"), None)
        if franja:
            partes.append(franja)
        partes.append(ESTADOS_PANTALLA[(p, est["estado"])])
    else:
        partes.append(franja_superior(p, est.get("pestana"), salon_de(est)))
        tarjetas, cuenta = grilla(est)
        if numero is None:
            numero = cuenta
        desplazar = f' data-desplazar="{est["desplazar"]}"' if est.get("desplazar") else ""
        partes.append(f'<div class="desplazable"{desplazar}><div class="grilla">{"".join(tarjetas)}</div></div>')
        if est.get("dialogo"):
            tipo, mesa_n, en_curso = est["dialogo"]
            s = salon(**est["salon"])
            if tipo == "confirmar":
                dialogo = dialogo_confirmar(mesa_n, GONZALO, en_curso)
            else:
                dialogo = dialogo_cierre(mesa_n, s[mesa_n], en_curso)
            capa = f'<div class="capa-dialogo">{dialogo}</div>'
    if est.get("aviso"):
        # DS-29: el aviso al pie es una franja al pie del contenido, y la grilla se achica por arriba.
        partes.append(f'<div class="aviso-pie" role="status">{est["aviso"]}</div>')
    script = ""
    if est.get("desplazar"):
        # La grilla desplazada, como después de deslizar el dedo: hasta el final, o hasta
        # que el pie de una mesa queda a la vista, a 16 dp del borde de abajo.
        script = ('<script>\n  // La grilla desplazada, como después de deslizar el dedo.\n'
                  '  document.fonts.ready.then(function () {\n'
                  '    var d = document.querySelector("[data-desplazar]");\n'
                  '    var mesa = d.querySelector(\'[data-mesa="\' + d.dataset.desplazar + \'"]\');\n'
                  '    d.scrollTop = mesa ? mesa.offsetTop + mesa.offsetHeight + 16 - d.clientHeight : d.scrollHeight;\n'
                  '  });\n</script>\n')
    que = escape(est["que"], quote=False)
    return (
        "<!DOCTYPE html>\n<html lang=\"es\">\n<head>\n<meta charset=\"utf-8\">\n"
        f"<title>{est['id']} · {TITULOS[p]} · {est['nombre']}</title>\n"
        f"<!-- Maqueta {est['id']} de la sección {SECCION[p]} de docs/design/sistema-de-diseno.md: {que} ({est['criterios']}). "
        "La escribe generar.py: no se edita a mano. -->\n"
        "<link rel=\"stylesheet\" href=\"../recursos/maquetas.css\">\n</head>\n<body class=\"lienzo\">\n"
        f"<div class=\"app\">\n{barra(p, numero)}\n<main class=\"contenido\">\n" + "\n".join(partes) + "\n</main>\n</div>\n"
        + (capa + "\n" if capa else "") + script + "</body>\n</html>\n"
    )


def indice():
    principales = {"O-04": "ordenes.png", "P-04": "pagos.png"}
    for est in ESTADOS:
        p = est["pantalla"]
        png = principales.get(est["id"], f"{p}/{est['id']}.png")
        html = f"maquetas/{p}/{est['id']}.html"
        print(f"| {est['id']} | {est['nombre']} | [{png}]({png}) | [{est['id']}.html]({html}) | {est['criterios']} | {est['ticket']} |")


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    if "--indice" in sys.argv:
        indice()
        return
    for carpeta in ("ordenes", "pagos"):
        (AQUI / carpeta).mkdir(exist_ok=True)
        for viejo in (AQUI / carpeta).glob("*.html"):
            viejo.unlink()
    for est in ESTADOS:
        ruta = AQUI / est["pantalla"] / f"{est['id']}.html"
        ruta.write_text(pagina(est), encoding="utf-8", newline="\n")
        print(f"{ruta.relative_to(AQUI)}")


if __name__ == "__main__":
    main()
