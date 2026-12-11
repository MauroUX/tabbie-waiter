#!/usr/bin/env bash
# La medición de WS-c2 y WS-c3 en el emulador: 20 pedidos (ESC-2) y 20 solicitudes de cobro (ESC-5) (DP-113).
#
# Necesita, ya levantados: la réplica con local.env y sus datos, y el emulador. No borra ni recrea nada.
#
# Qué hace:
#   1. comprueba lo que necesita y que los relojes del emulador y del contenedor no difieran más de 1 s de la máquina;
#   2. deja la app abierta y con la sesión iniciada, con MantenerAbiertaTest, que corre pruebas-en-dispositivo.sh: así la
#      contraseña sigue el camino de siempre (DP-101);
#   3. corre los escenarios de a uno. Antes de cada uno espera a que el reloj del contenedor se corrija y, después, una
#      pausa al azar de 2 a 9 s, para caer en distintos momentos de la consulta periódica. Compara los relojes antes y
#      después de cada uno;
#   4. guarda los registros y la tabla de cruzar-eventos.sh en docs/evidencias/tk-05/.
#
# Uso, desde cualquier carpeta: bash android/scripts/medir-eventos.sh [repeticiones, 20] [carpeta de salida]
#
# Sale con 0 si todas las repeticiones cumplen, con 1 si alguna no, y con 2 si no se pudo medir.
# No lee los archivos de entorno: solo se los pasa a docker compose.
set -uo pipefail
export MSYS_NO_PATHCONV=1

PERFIL=replica/entornos/local.env
REPLICA=tabbie-waiter-replica-1
CLASE=com.tabbie.waiter.medicion.MantenerAbiertaTest
FIN=/data/local/tmp/tabbie-medicion.fin # Cuando existe, MantenerAbiertaTest termina.
MESA=1
repeticiones=${1:-20}

cd "$(dirname "$0")/../.." || exit 2
salida=${2:-docs/evidencias/tk-05}
trabajo=$(mktemp -d)
prueba=""

terminar() {
  if [ -n "$prueba" ]; then
    adb shell touch "$FIN" >/dev/null 2>&1
    wait "$prueba" 2>/dev/null
    adb shell rm -f "$FIN" >/dev/null 2>&1
  fi
  rm -rf "$trabajo"
}
trap terminar EXIT

no_se_pudo() {
  echo "NO SE PUDO MEDIR: $1" >&2
  exit 2
}

dc() { docker compose --env-file "$PERFIL" --profile simulador "$@"; }
registro_de_la_app() { adb logcat -d -v raw -s TabbieDiag:I | tr -d '\r' | grep -v '^---------'; }

# --- Los relojes -------------------------------------------------------------------------------

ahora_us() { printf '%s' "${EPOCHREALTIME/[.,]/}"; }

# diferencia <comando que da la hora en nanosegundos>: "<diferencia con la máquina> <margen>", en milisegundos.
# La mejor de cinco: la que menos tardó. El margen es la mitad de lo que tardó.
diferencia() {
  local mejor="" i antes despues hora
  for i in 1 2 3 4 5; do
    antes=$(ahora_us)
    hora=$("$@" 2>/dev/null </dev/null | tr -cd '0-9')
    despues=$(ahora_us)
    [ ${#hora} -eq 19 ] || return 1
    mejor="$mejor$((despues - antes)) $((hora / 1000 - (antes + despues) / 2))"$'\n'
  done
  printf '%s' "$mejor" | sort -n | head -1 | gawk '{ printf "%.0f\t%.0f", $2 / 1000, $1 / 2000 + 0.5 }'
}

# "emulador · margen · contenedor · margen", separados por tabuladores.
relojes() {
  local emulador contenedor
  emulador=$(diferencia adb shell date +%s%N) || return 1
  contenedor=$(diferencia docker exec "$REPLICA" date +%s%N) || return 1
  printf '%s\t%s' "$emulador" "$contenedor"
}

# El reloj de Docker Desktop se adelanta y, cada unos 30 s, se corrige de golpe hacia atrás. Espera a esa corrección,
# para que no caiga en medio de una repetición. Si en 45 s no hay ninguna, sigue: el reloj está quieto. Esto no decide
# si una repetición vale: eso lo hace cruzar-eventos.sh, con los relojes de antes y de después.
esperar_correccion() {
  local anterior="" actual antes hora limite=$((SECONDS + 45))
  while [ "$SECONDS" -lt "$limite" ]; do
    antes=$(ahora_us)
    hora=$(docker exec "$REPLICA" date +%s%N 2>/dev/null </dev/null | tr -cd '0-9')
    [ ${#hora} -eq 19 ] || return 1
    actual=$(((hora / 1000 - (antes + $(ahora_us)) / 2) / 1000))
    [ -n "$anterior" ] && [ $((anterior - actual)) -gt 350 ] && return 0
    anterior=$actual
    sleep 0.3
  done
}

# --- 1. Lo que necesita ------------------------------------------------------------------------

docker exec "$REPLICA" true 2>/dev/null || no_se_pudo "la réplica no está levantada."
emuladores=$(adb devices 2>/dev/null | tr -d '\r' | awk '$1 ~ /^emulator-/ && $2 == "device" { print $1 }')
[ "$(printf '%s' "$emuladores" | grep -c .)" -eq 1 ] || no_se_pudo "tiene que haber un emulador levantado, y uno solo."
export ANDROID_SERIAL=$emuladores
dc build simulador >"$trabajo/build.txt" 2>&1 || no_se_pudo "no se pudo construir el simulador."

inicio=$(relojes) || no_se_pudo "no se pudo leer la hora del emulador o del contenedor."
IFS=$'\t' read -r emu margen_emu con margen_con <<<"$inicio"
echo "Relojes contra la máquina: emulador $emu ms (± $margen_emu), contenedor $con ms (± $margen_con)"
for d in "$emu" "$con"; do
  [ "${d#-}" -le 1000 ] || no_se_pudo "un reloj difiere más de 1 s. Reiniciá el emulador o Docker Desktop, y volvé a medir."
done

# --- 2. La app, abierta ------------------------------------------------------------------------

adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell rm -f "$FIN"
adb logcat -G 4M
adb logcat -c
echo "Abre la app e inicia sesión…"
bash android/scripts/pruebas-en-dispositivo.sh local "$CLASE" >"$trabajo/prueba.txt" 2>&1 &
prueba=$!
for _ in $(seq 1 300); do
  registro_de_la_app | grep -q ' conexion de eventos abierta ' && break
  kill -0 "$prueba" 2>/dev/null || { cat "$trabajo/prueba.txt" >&2; no_se_pudo "la app no llegó a abrir la conexión de eventos."; }
  sleep 1
done
registro_de_la_app | grep -q ' conexion de eventos abierta ' || no_se_pudo "la app no abrió la conexión de eventos en 5 minutos."

# --- 3. Las repeticiones -----------------------------------------------------------------------

marca=$(date +%Y%m%d-%H%M%S)
turno=turno-medicion-$marca.jsonl
: >"$trabajo/repeticiones.tsv"

# repetir <criterio> <número> <petición que se mide> <campo del id> <escenario y parámetros…>
repetir() {
  local criterio=$1 n=$2 peticion=$3 campo=$4 antes despues linea id hora
  shift 4
  esperar_correccion || no_se_pudo "no se pudo leer la hora del contenedor antes de $criterio #$n."
  sleep $((RANDOM % 8 + 2))
  antes=$(relojes) || no_se_pudo "no se pudo leer la hora antes de $criterio #$n."
  # --no-deps: sin eso, compose puede recrear la réplica, y se corta la conexión de eventos que se está midiendo.
  dc run --rm -T --no-deps simulador "$@" --mesa "$MESA" --registro "/registros/$turno" >"$trabajo/simulador.txt" 2>&1 </dev/null || {
    tail -5 "$trabajo/simulador.txt" >&2
    no_se_pudo "el simulador falló en $criterio #$n."
  }
  linea=$(grep -F "\"peticion\":\"$peticion\"" "simulator/registros/$turno" | tail -1)
  id=$(printf '%s' "$linea" | sed -E "s/.*\"$campo\":\"?([^\",]+).*/\1/")
  hora=$(printf '%s' "$linea" | sed -E 's/.*"hora":"([^"]+)".*/\1/')
  [ -n "$id" ] && [ -n "$hora" ] || no_se_pudo "el registro del turno no tiene $criterio #$n."
  # Hasta 10 s para que llegue: más que el tope, así una que tarda sale en la tabla con su demora.
  for _ in $(seq 1 20); do
    registro_de_la_app | grep -qE " (pedido|solicitud)=$id( |$)" && break
    sleep 0.5
  done
  despues=$(relojes) || no_se_pudo "no se pudo leer la hora después de $criterio #$n."
  printf '%s\t%s\t%s\t%s\t%s\t%s\n' "$criterio" "$n" "$id" "$hora" "$antes" "$despues" >>"$trabajo/repeticiones.tsv"
  echo "$criterio $n/$repeticiones · $id"
}

for n in $(seq 1 "$repeticiones"); do
  repetir WS-c2 "$n" "PUT /orders/:id/confirm" orderId esc-2
done
for n in $(seq 1 "$repeticiones"); do
  repetir WS-c3 "$n" "POST /payments/in-person-request" requestId esc-5 --monto $((1000 + n))
done

# --- 4. Los registros y la tabla ---------------------------------------------------------------

mkdir -p "$salida"
registro_de_la_app >"$salida/registro-app.txt"
cp "simulator/registros/$turno" "$salida/registro-simulador.jsonl"
cp "$trabajo/repeticiones.tsv" "$salida/repeticiones.tsv"
bash android/scripts/cruzar-eventos.sh "$salida/repeticiones.tsv" "$salida/registro-app.txt" "$repeticiones" >"$salida/medicion.md"
resultado=$?
echo
cat "$salida/medicion.md"

adb shell touch "$FIN"
wait "$prueba"
estado=$?
prueba=""
adb shell rm -f "$FIN"
[ "$estado" -eq 0 ] || { tail -15 "$trabajo/prueba.txt" >&2; no_se_pudo "la app no llegó abierta al final de la medición."; }
exit "$resultado"
