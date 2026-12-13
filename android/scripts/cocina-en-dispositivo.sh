#!/usr/bin/env bash
# "Mandar a cocina" en el emulador, contra la réplica con Firebase (perfil local.env): HU-04.h2 con ESC-7, HU-04.h5
# con dos toques y las capturas de O-12 a O-16, con com.tabbie.waiter.ordenes.MandarACocinaDispositivoTest (change
# tk-12-mandar-a-cocina, design D9 y D10, DP-172 a DP-174).
#
# ATENCIÓN: hace `docker compose down -v` con el perfil local, una vez por método. Borra la base de la réplica y
# la vuelve a cargar. Un método por vez y con la base recién cargada: todos usan la mesa 4 del restaurante 1.
#
# Qué hace, para cada método pedido:
#   1. recrea la base y comprueba que la réplica corre;
#   2. borra los datos de la app, para que no quede una sesión iniciada;
#   3. prepara los pedidos de la mesa 4 con ESC-2, con un solo comensal (los ids salen del registro del
#      simulador, `--registro`);
#   4. corre el método con pruebas-en-dispositivo.sh (que instala con Gradle y pasa la cuenta a `am instrument`
#      sin mostrarla) y, mientras corre, hace de "la máquina" del protocolo de la prueba:
#        - la prueba crea /data/local/tmp/tabbie-cocina.<paso>.listo con la acción frenada en el punto de espera
#          de la variante de depuración (DP-172); la máquina hace lo suyo y crea tabbie-cocina.<paso>.hecho:
#            h2:  ESC-7 cancela la Pasta con salsa como comensal; .hecho lleva el id de ese pedido;
#            o14: pausa la réplica; después espera .volver, la reanuda y crea .reanudada;
#            o16: ESC-2 confirma un Agua mineral del mismo comensal;
#        - la prueba crea tabbie-cocina.captura.<nombre> mientras espera algo en pantalla; la máquina saca la
#          captura a docs/evidencias/tk-12/capturas/<nombre>-<1280|1920>.png y crea tabbie-cocina.capturada.<nombre>;
#   5. guarda la evidencia en docs/evidencias/tk-12/<paso>[-1920].txt: la salida del método y el registro de
#      diagnóstico (etiqueta TabbieDiag). Nunca Logcat entero, y toda la evidencia pasa por el filtro de emails y JWT.
# Al empezar y al terminar borra /data/local/tmp/tabbie-cocina.*, y la réplica queda siempre reanudada.
#
# Uso, desde cualquier carpeta:
#   bash android/scripts/cocina-en-dispositivo.sh                 # los cinco métodos, a 1280×800
#   bash android/scripts/cocina-en-dispositivo.sh h2 h5           # solo esos pasos: h2, h5, o13, o14, o16
#   bash android/scripts/cocina-en-dispositivo.sh --1920 o13      # a 1920×1200 (wm size y wm density 240); al
#                                                                 # terminar, los vuelve a su valor
#
# Sale con 0 si pasan todos los métodos pedidos, con 1 si alguno falla, y con 2 si faltó algo para correrlos o no
# se pudo preparar. No lee los archivos de entorno: solo se los pasa a docker compose.
set -uo pipefail
export MSYS_NO_PATHCONV=1

PERFIL=replica/entornos/local.env
APP=com.tabbie.waiter
CLASE=com.tabbie.waiter.ordenes.MandarACocinaDispositivoTest
BASE=/data/local/tmp/tabbie-cocina
REPLICA=tabbie-waiter-replica-1
EVIDENCIAS=docs/evidencias/tk-12
CAPTURAS=$EVIDENCIAS/capturas
REGISTROS=simulator/registros
TOPE_POR_METODO=420 # s: lo más que se espera a un método, con su preparación y su instalación.
MESA=4

# Los productos de los datos iniciales, por id (los mismos que usa e2e.sh).
PROVOLETA=1
MILANESA=4
PASTA=5
AGUA=6

cd "$(dirname "$0")/../.." || exit 2
# shellcheck source=cuenta-de-prueba.sh
. android/scripts/cuenta-de-prueba.sh

tamano=1280
pasos=()
for argumento in "$@"; do
  case "$argumento" in
    --1920) tamano=1920 ;;
    *) pasos+=("$argumento") ;;
  esac
done

PASOS_TODOS=(h2 h5 o13 o14 o16)
[ ${#pasos[@]} -gt 0 ] || pasos=("${PASOS_TODOS[@]}")
for paso in "${pasos[@]}"; do
  case " ${PASOS_TODOS[*]} " in
    *" $paso "*) ;;
    *)
      echo "Paso desconocido: $paso. Los pasos son: ${PASOS_TODOS[*]}" >&2
      exit 2
      ;;
  esac
done

metodo_de() {
  case "$1" in
    h2) echo HU_04_h2_ESC7CancelaUnPedidoTrasLaRevisionPreviaYLaReplicaLoRechaza ;;
    h5) echo HU_04_h5_dosToquesSeguidosMandanUnPutPorPedido ;;
    o13) echo capturaO13_elEnvioEnCursoDiceMandandoYNoSePuedeTocar ;;
    o14) echo capturaO14_elEnvioSinRespuestaAvisaYQuedaActualizando ;;
    o16) echo capturaO16_elPedidoQueLlegaDuranteElEnvioQuedaConSuAviso ;;
  esac
}

# --- 1. Lo que necesita ------------------------------------------------------------------------

falta=0
falta() {
  echo "FALTA: $1" >&2
  falta=1
}

docker info >/dev/null 2>&1 || falta "Docker no responde. Abrí Docker Desktop y esperá a que arranque."
[ -f "$PERFIL" ] || falta "$PERFIL no existe. Copialo de $PERFIL.example y completalo."
[ -f android/app/google-services.json ] ||
  falta "android/app/google-services.json no existe: sin la configuración de Firebase no se puede iniciar sesión (DP-89)."
[ -n "$(contrasena_de_prueba)" ] ||
  falta "CONTRASENA_MOZO1_R1 no está cargada: es la contraseña de la cuenta de prueba, como variable de entorno (DP-93)."

if ! command -v adb >/dev/null 2>&1; then
  falta "adb no está en el PATH."
else
  emuladores=$(adb devices 2>/dev/null | tr -d '\r' | awk '$1 ~ /^emulator-/ && $2 == "device" { print $1 }')
  cuantos=$(printf '%s' "$emuladores" | grep -c .)
  if [ "$cuantos" -ne 1 ]; then
    falta "tiene que haber un emulador levantado y hay $cuantos. Para levantarlo: \"\$LOCALAPPDATA/Android/Sdk/emulator/emulator\" -avd tablet-8-1280x800 -no-snapshot-save"
  else
    export ANDROID_SERIAL=$emuladores
    [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] ||
      falta "el emulador todavía no terminó de arrancar."
  fi
fi

[ "$falta" -eq 0 ] || exit 2

# --- 2. Ayudas ---------------------------------------------------------------------------------

dc() { docker compose --env-file "$PERFIL" "$@"; }

# simulador <argumentos del escenario…>: una corrida del simulador contra la réplica que ya está levantada.
simulador() { dc --profile simulador run --rm --build --no-deps -T simulador "$@"; }

registro=$(mktemp)
salida=$(mktemp)
mkdir -p "$REGISTROS" "$EVIDENCIAS" "$CAPTURAS"

en_el_dispositivo() { adb shell "$@" </dev/null; }

borrar_archivos_del_protocolo() { en_el_dispositivo "rm -f $BASE.*" >/dev/null 2>&1; }

crear_archivo() { en_el_dispositivo "touch $BASE.$1.$2" >/dev/null 2>&1; }

# escribir_archivo <ruta> <texto>: escribe en un temporal y lo mueve en el mismo `adb shell`, así la prueba nunca ve
# el archivo a medias.
escribir_archivo() {
  adb shell "echo $2 > $1.tmp && mv $1.tmp $1" </dev/null >/dev/null 2>&1
}

reanudar_la_replica() { docker unpause "$REPLICA" >/dev/null 2>&1; }

poner_el_tamano() {
  if [ "$tamano" = 1920 ]; then
    en_el_dispositivo "wm size 1920x1200" >/dev/null 2>&1
    en_el_dispositivo "wm density 240" >/dev/null 2>&1
  fi
}

volver_al_tamano() {
  if [ "$tamano" = 1920 ]; then
    en_el_dispositivo "wm size reset" >/dev/null 2>&1
    en_el_dispositivo "wm density reset" >/dev/null 2>&1
  fi
}

limpiar() {
  reanudar_la_replica
  volver_al_tamano
  borrar_archivos_del_protocolo
  rm -f "$registro" "$salida"
}
trap limpiar EXIT

# preparar <qué hace> <comando…>: la salida se muestra solo si falla.
preparar() {
  echo "· $1"
  shift
  if ! "$@" >"$registro" 2>&1 </dev/null; then
    tail -n 20 "$registro" >&2
    echo "FALLA: no se pudo preparar el método. No corrió." >&2
    return 1
  fi
}

# del_registro <archivo> <campo>: el primer valor del campo en el registro del simulador (JSON Lines). Los ids
# salen de acá y nunca de la app.
del_registro() {
  case "$2" in
    guestId) grep -o '"guestId":"[^"]*"' "$1" | head -n 1 | cut -d'"' -f4 ;;
    orderId) grep -o '"orderId":[0-9][0-9]*' "$1" | head -n 1 | cut -d: -f2 ;;
  esac
}

borrar_datos_de_la_app() {
  # Si no está instalada no hay nada que borrar: la instala pruebas-en-dispositivo.sh.
  adb shell pm list packages "$APP" | tr -d '\r' | grep -qx "package:$APP" || return 0
  adb shell pm clear "$APP" | grep -q Success
}

recrear_la_base() {
  dc down -v && dc up -d --build --wait && dc --profile simulador build simulador &&
    docker ps --format '{{.Names}}' | grep -qx "$REPLICA"
}

# esperar_archivo <ruta> <pid>: espera a que la prueba cree el archivo, mientras la prueba siga corriendo.
esperar_archivo() {
  local ruta=$1 pid=$2 desde=$SECONDS
  until adb shell "test -f $ruta" </dev/null >/dev/null 2>&1; do
    kill -0 "$pid" 2>/dev/null || return 1
    [ $((SECONDS - desde)) -lt "$TOPE_POR_METODO" ] || return 1
    sleep 0.1
  done
}

# --- 3. Los datos de cada método ---------------------------------------------------------------

# Los ids que la máquina usa durante el método, de la preparación.
guest=""
pedido=""

# un_pedido <sufijo> <productos> [--invitado <guestId>]: ESC-2 en la mesa 4, con su registro.
un_pedido() {
  local sufijo=$1 productos=$2
  shift 2
  preparar "ESC-2 en la mesa $MESA: productos $productos" \
    simulador esc-2 --mesa "$MESA" "$@" --productos "$productos" --registro "/registros/tk12-$paso-$sufijo.jsonl"
}

preparar_datos() {
  local paso=$1
  rm -f "$REGISTROS/tk12-$paso"*.jsonl
  guest=""
  pedido=""
  case "$paso" in
    h2)
      # Tres pedidos de un comensal, de a uno: Milanesa napolitana, Pasta con salsa y Provoleta. ESC-7 cancela
      # la Pasta con salsa, que es el segundo.
      un_pedido milanesa "$MILANESA" || return 1
      guest=$(del_registro "$REGISTROS/tk12-$paso-milanesa.jsonl" guestId)
      [ -n "$guest" ] || {
        echo "FALLA: el registro del simulador no trae el guestId." >&2
        return 1
      }
      un_pedido pasta "$PASTA" --invitado "$guest" || return 1
      pedido=$(del_registro "$REGISTROS/tk12-$paso-pasta.jsonl" orderId)
      [ -n "$pedido" ] || {
        echo "FALLA: el registro del simulador no trae el pedido de la Pasta con salsa." >&2
        return 1
      }
      un_pedido provoleta "$PROVOLETA" --invitado "$guest"
      ;;
    h5)
      # Dos pedidos de un comensal: Milanesa napolitana y Provoleta.
      un_pedido milanesa "$MILANESA" || return 1
      guest=$(del_registro "$REGISTROS/tk12-$paso-milanesa.jsonl" guestId)
      [ -n "$guest" ] || {
        echo "FALLA: el registro del simulador no trae el guestId." >&2
        return 1
      }
      un_pedido provoleta "$PROVOLETA" --invitado "$guest"
      ;;
    o13 | o14)
      # Un pedido de tres ítems, como en las maquetas.
      un_pedido tres "$MILANESA,$PASTA,$PROVOLETA"
      ;;
    o16)
      # Un pedido de la Milanesa; durante el envío, el mismo comensal confirma un Agua mineral.
      un_pedido milanesa "$MILANESA" || return 1
      guest=$(del_registro "$REGISTROS/tk12-$paso-milanesa.jsonl" guestId)
      [ -n "$guest" ] || {
        echo "FALLA: el registro del simulador no trae el guestId." >&2
        return 1
      }
      ;;
  esac
}

# --- 4. La máquina, durante el método ----------------------------------------------------------

# Saca las capturas que pide la prueba, mientras la prueba corre: tabbie-cocina.captura.<nombre> →
# capturas/<nombre>-<tamaño>.png y tabbie-cocina.capturada.<nombre>.
capturas() {
  local pid=$1 pedidas nombre
  while kill -0 "$pid" 2>/dev/null; do
    pedidas=$(adb shell "ls $BASE.captura.* 2>/dev/null" </dev/null 2>/dev/null | tr -d '\r')
    for ruta in $pedidas; do
      nombre=${ruta#"$BASE.captura."}
      if adb exec-out screencap -p >"$CAPTURAS/$nombre-$tamano.png" </dev/null 2>/dev/null &&
        [ -s "$CAPTURAS/$nombre-$tamano.png" ]; then
        echo "· Captura: $CAPTURAS/$nombre-$tamano.png"
        en_el_dispositivo "rm -f $ruta && touch $BASE.capturada.$nombre" >/dev/null 2>&1
      fi
    done
    sleep 0.2
  done
}

# lo_de_la_maquina <paso> <pid de la prueba>: lo que la prueba le pide a la máquina. Si falla, no crea el archivo
# de respuesta, y la prueba falla diciendo que la máquina no avisó.
lo_de_la_maquina() {
  local paso=$1 pid=$2 r="/registros/tk12-$1"
  case "$paso" in
    h5 | o13) return 0 ;;
    h2)
      esperar_archivo "$BASE.h2.listo" "$pid" || return 1
      echo "· La acción está frenada después de la revisión previa: ESC-7 cancela la Pasta con salsa"
      simulador esc-7 --mesa "$MESA" --invitado "$guest" --pedido "$pedido" --registro "$r-esc7.jsonl" \
        >"$registro" 2>&1 </dev/null || {
        tail -n 20 "$registro" >&2
        return 1
      }
      escribir_archivo "$BASE.h2.hecho" "$pedido"
      ;;
    o14)
      esperar_archivo "$BASE.o14.listo" "$pid" || return 1
      echo "· La acción está frenada: pausa la réplica"
      docker pause "$REPLICA" >/dev/null 2>&1 || return 1
      crear_archivo o14 hecho
      # Con o sin ".volver", la réplica no queda pausada.
      if esperar_archivo "$BASE.o14.volver" "$pid"; then
        echo "· La prueba pidió volver: reanuda la réplica"
      fi
      reanudar_la_replica
      crear_archivo o14 reanudada
      ;;
    o16)
      esperar_archivo "$BASE.o16.listo" "$pid" || return 1
      echo "· La acción está frenada: ESC-2 confirma un Agua mineral del mismo comensal"
      simulador esc-2 --mesa "$MESA" --invitado "$guest" --productos "$AGUA" --registro "$r-agua.jsonl" \
        >"$registro" 2>&1 </dev/null || {
        tail -n 20 "$registro" >&2
        return 1
      }
      crear_archivo o16 hecho
      ;;
  esac
}

# --- 5. Un método -------------------------------------------------------------------------------

resultados=()

correr_un_metodo() {
  local paso=$1 metodo
  metodo=$(metodo_de "$paso")
  local sufijo=""
  [ "$tamano" = 1280 ] || sufijo="-$tamano"
  local evidencia="$EVIDENCIAS/$paso$sufijo.txt"
  echo
  echo "=== $paso · $metodo · ${tamano}"

  reanudar_la_replica
  borrar_archivos_del_protocolo
  preparar "Recrea la base y levanta la réplica con $PERFIL" recrear_la_base || return 2
  preparar "Borra los datos de la app" borrar_datos_de_la_app || return 2
  adb shell input keyevent KEYCODE_WAKEUP </dev/null
  adb shell wm dismiss-keyguard </dev/null
  poner_el_tamano
  preparar_datos "$paso" || return 2
  adb logcat -c </dev/null >/dev/null 2>&1

  local inicio
  inicio=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  echo "· Corre el método"
  bash android/scripts/pruebas-en-dispositivo.sh local "$CLASE#$metodo" >"$salida" 2>&1 </dev/null &
  local pid=$!
  capturas "$pid" &
  local capturador=$!
  lo_de_la_maquina "$paso" "$pid"
  local maquina=$?
  # La máquina que falló no deja esperando a la prueba: se le corta el tope y se muestra lo que haya.
  wait "$pid"
  local resultado=$?
  wait "$capturador" 2>/dev/null
  reanudar_la_replica
  borrar_archivos_del_protocolo

  cat "$salida"
  [ "$maquina" -eq 0 ] || echo "FALLA: la máquina no pudo hacer lo que la prueba le pidió ($paso)." >&2
  [ "$maquina" -eq 0 ] || resultado=1

  # La evidencia: la salida de este método (ya sin la contraseña) y el registro de diagnóstico. Todo pasa por el
  # filtro de emails y JWT.
  {
    echo "método: $CLASE#$metodo"
    echo "tamaño: $tamano"
    echo "inicio: $inicio"
    echo "fin: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo "resultado: $([ "$resultado" -eq 0 ] && echo pasó || echo falló)"
    [ -z "$pedido" ] || echo "pedido cancelado por ESC-7: $pedido"
    echo
    echo "--- salida de la prueba"
    cat "$salida"
    echo
    echo "--- registro de diagnóstico (etiqueta TabbieDiag)"
    adb logcat -d -v raw -s TabbieDiag:I </dev/null 2>/dev/null | tr -d '\r'
  } 2>&1 | sed -E 's/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+/<email>/g; s/eyJ[A-Za-z0-9._-]+/<jwt>/g' >"$evidencia"
  echo "Evidencia: $evidencia"
  return "$resultado"
}

hubo_fallas=0
hubo_error=0
for paso in "${pasos[@]}"; do
  correr_un_metodo "$paso"
  codigo=$?
  case "$codigo" in
    0) resultados+=("PASÓ    $paso") ;;
    2)
      resultados+=("NO CORRIÓ $paso")
      hubo_error=1
      ;;
    *)
      resultados+=("FALLÓ   $paso")
      hubo_fallas=1
      ;;
  esac
done

echo
echo "=== Resumen"
printf '%s\n' "${resultados[@]}"

[ "$hubo_error" -eq 0 ] || exit 2
[ "$hubo_fallas" -eq 0 ] || exit 1
exit 0
