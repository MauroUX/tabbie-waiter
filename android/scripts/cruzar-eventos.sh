#!/usr/bin/env bash
# Cruza el registro de diagnóstico de la app con las repeticiones de la medición (WS-c2 y WS-c3; DP-113) y escribe la
# tabla en la salida. No habla con nada: solo lee dos archivos. Lo usa medir-eventos.sh.
#
# Uso: bash android/scripts/cruzar-eventos.sh <repeticiones.tsv> <registro-app.txt> [repeticiones por criterio, 20]
#
# repeticiones.tsv, una línea por repetición, separada por tabuladores:
#   criterio (WS-c2 o WS-c3) · número · id del pedido o de la solicitud · hora en que la mandó el simulador (ISO, UTC)
#   y los relojes, en milisegundos, antes y después de la repetición (4 + 4 columnas):
#   diferencia del emulador con la máquina · margen · diferencia del contenedor con la máquina · margen
#
# La demora es (hora de la app − hora del simulador) − (diferencia del emulador − diferencia del contenedor). Se calcula
# con los relojes de antes y con los de después, y cuenta la peor. El margen de la comparación se suma en contra.
#
# Sale con 0 solo si cada criterio tiene todas sus repeticiones y todas cumplen: demora + margen ≤ 2000 ms, origen en el
# evento y relojes estables. Ninguna se descarta ni se promedia.
set -uo pipefail

[ $# -ge 2 ] && [ -f "$1" ] && [ -f "$2" ] || { sed -n '5p' "$0" | cut -c3- >&2; exit 2; }

TZ=UTC gawk -F'\t' -v tope=2000 -v por_criterio="${3:-20}" '
  # ISO-8601 en UTC, con la fracción que traiga, a milisegundos.
  function milis(iso,   p, f) {
    if (!match(iso, /^([0-9]{4})-([0-9]{2})-([0-9]{2})T([0-9]{2}):([0-9]{2}):([0-9]{2})(\.[0-9]+)?Z$/, p)) return -1
    f = (p[7] == "") ? 0 : substr(p[7] "000", 2, 3) + 0
    return mktime(p[1] " " p[2] " " p[3] " " p[4] " " p[5] " " p[6]) * 1000 + f
  }
  function abs(x) { return x < 0 ? -x : x }
  function max(a, b) { return a > b ? a : b }

  { sub(/\r$/, "") }

  # Primero, el registro de la app: la primera vez que cada pedido o solicitud entró al estado.
  FILENAME == ARGV[1] {
    if (match($0, /^([^ ]+) pedido confirmado origen=([a-z]+) pedido=([^ ]+)/, r)) clave = "WS-c2 " r[3]
    else if (match($0, /^([^ ]+) solicitud agregada origen=([a-z]+) solicitud=([^ ]+)/, r)) clave = "WS-c3 " r[3]
    else next
    if (!(clave in hora)) { hora[clave] = r[1]; origen[clave] = r[2] }
    next
  }

  $0 != "" {
    total[$1]++
    motivo = ""
    clave = $1 " " $3
    if (total[$1] == 1) {
      printf "%s### %s\n\n", (encabezados++ ? "\n" : ""), $1
      print "| # | ID | Simulador | App | Origen | Relojes (ms) | Demora (ms) | Margen (ms) | Demora + margen | Resultado |"
      print "|---|---|---|---|---|---|---|---|---|---|"
    }
    antes = $5 - $7; margen_antes = $6 + $8
    despues = $9 - $11; margen_despues = $10 + $12
    if (NF != 12) motivo = motivo "; faltan datos de los relojes"
    if (abs(antes - despues) > margen_antes + margen_despues + 50) motivo = motivo "; el reloj saltó"
    margen = max(margen_antes, margen_despues)
    if (!(clave in hora)) {
      printf "| %s | %s | %s | — | — | %d | — | %d | — | NO: no llegó a la app%s |\n", $2, $3, $4, antes, margen, motivo
      malas[$1]++
      next
    }
    enviado = milis($4); llegado = milis(hora[clave])
    demora = llegado - enviado - antes
    if (llegado - enviado - despues > demora) demora = llegado - enviado - despues
    if (enviado < 0 || llegado < 0) motivo = motivo "; hora ilegible"
    if (demora + margen > tope) motivo = motivo "; pasa de " tope " ms"
    if (demora + margen < 0) motivo = motivo "; llegó antes de salir: los relojes no sirven"
    if (origen[clave] != "evento") motivo = motivo "; no llegó por evento"
    sub(/^; /, "", motivo)
    if (motivo != "") malas[$1]++
    peor[$1] = max(peor[$1], demora + margen)
    printf "| %s | %s | %s | %s | %s | %d | %d | %d | %d | %s |\n", $2, $3, $4, hora[clave], origen[clave],
      antes, demora, margen, demora + margen, (motivo == "" ? "Sí" : "NO: " motivo)
  }

  END {
    print ""
    for (i = 2; i <= 3; i++) {
      c = "WS-c" i
      bien = total[c] - malas[c]
      falla = (total[c] + 0 != por_criterio + 0 || malas[c] > 0)
      if (falla) alguna = 1
      printf "- **%s:** %d de %d cumplen; peor demora con su margen, %d ms. %s\n", c, bien, por_criterio, peor[c] + 0, (falla ? "**NO CUMPLE.**" : "Cumple.")
    }
    exit alguna ? 1 : 0
  }
' "$2" "$1"
