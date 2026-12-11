#!/usr/bin/env bash
# Prueba de cruzar-eventos.sh, con registros de ejemplo: uno que cumple y uno por cada motivo para no cumplir.
# Uso: bash android/scripts/cruzar-eventos-prueba.sh
set -uo pipefail
cd "$(dirname "$0")" || exit 2
t=$(mktemp -d)
trap 'rm -rf "$t"' EXIT
fallas=0

# caso <nombre> <código esperado> <texto esperado> <origen> <hora de la app> <relojes, 8 columnas> [id del pedido en la app]
caso() {
  printf 'WS-c2\t1\t45\t2026-12-10T12:00:00.000Z\t%s\n' "$(printf '%s' "$6" | tr ' ' '\t')" >"$t/reps.tsv"
  printf 'WS-c3\t1\tsol-1\t2026-12-10T12:01:00.500Z\t0\t10\t0\t10\t0\t10\t0\t10\n' >>"$t/reps.tsv"
  {
    echo "2026-12-10T11:59:00Z mesas actualizadas origen=consulta cantidad=1 sesiones=[11]"
    echo "$5 pedido confirmado origen=$4 pedido=${7:-45} mesa=1 sesion=11"
    # La misma solicitud dos veces: cuenta la primera.
    echo "2026-12-10T12:01:00.900123Z solicitud agregada origen=evento solicitud=sol-1 mesa=1 sesion=11"
    echo "2026-12-10T12:01:09Z solicitud agregada origen=consulta solicitud=sol-1 mesa=1 sesion=11"
  } >"$t/app.txt"
  salida=$(bash cruzar-eventos.sh "$t/reps.tsv" "$t/app.txt" "${8:-1}")
  codigo=$?
  if [ "$codigo" = "$2" ] && printf '%s' "$salida" | grep -qF -- "$3"; then
    echo "bien   $1"
  else
    echo "FALLA  $1 (código $codigo)"
    printf '%s\n' "$salida"
    fallas=1
  fi
}

S="0 10 0 10 0 10 0 10" # relojes iguales, con 20 ms de margen en total
caso "cumple" 0 "| 400 | 20 | 420 | Sí |" evento 2026-12-10T12:00:00.400Z "$S"
caso "el borde: 1980 + 20 cumple" 0 "| 1980 | 20 | 2000 | Sí |" evento 2026-12-10T12:00:01.980Z "$S"
caso "el borde: 1981 + 20 no cumple" 1 "pasa de 2000 ms" evento 2026-12-10T12:00:01.981Z "$S"
caso "llegó por la consulta" 1 "no llegó por evento" consulta 2026-12-10T12:00:00.400Z "$S"
caso "no llegó" 1 "no llegó a la app" evento 2026-12-10T12:00:00.400Z "$S" 450
caso "el emulador adelanta 3 s: se corrige" 0 "| 400 | 20 | 420 | Sí |" evento 2026-12-10T12:00:03.400Z "3000 10 0 10 3000 10 0 10"
caso "el contenedor adelanta 1 s: se corrige" 1 "| 2500 | 20 | 2520 | NO: pasa de 2000 ms" evento 2026-12-10T12:00:01.500Z "0 10 1000 10 0 10 1000 10"
caso "cuenta el peor de los dos relojes" 0 "| 430 | 20 | 450 | Sí |" evento 2026-12-10T12:00:00.400Z "0 10 0 10 -30 10 0 10"
caso "el reloj saltó" 1 "el reloj saltó" evento 2026-12-10T12:00:00.400Z "0 10 0 10 0 10 500 10"
caso "llegó antes de salir" 1 "los relojes no sirven" evento 2026-12-10T11:59:59.000Z "$S"
caso "faltan repeticiones" 1 "1 de 2 cumplen" evento 2026-12-10T12:00:00.400Z "$S" 45 2
exit "$fallas"
