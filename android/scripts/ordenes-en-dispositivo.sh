#!/usr/bin/env bash
# "Órdenes" en el emulador, contra la réplica con Firebase (perfil local.env): HU-02.h1, HU-02.h6 (sin red y
# sin respuesta), HU-02.h7 y HU-02.h8, con com.tabbie.waiter.ordenes.OrdenesDispositivoTest (DP-145, DP-149).
#
# ATENCIÓN: hace `docker compose down -v` con el perfil local, una vez por método. Borra la base de la réplica y
# la vuelve a cargar. Un método por vez y con la base recién cargada, porque cada uno supone qué mesas están
# ocupadas: HU-02.h7 pide que en el restaurante 1 solo esté ocupada la mesa 1, y HU-02.h1 pide la mesa 6 libre.
#
# Qué hace, para cada método de la clase:
#   1. recrea la base y comprueba que la réplica corre;
#   2. borra los datos de la app, para que no quede una sesión iniciada;
#   3. prepara los datos del método con el simulador (los ids que necesita salen de su registro, `--registro`);
#   4. corre el método con pruebas-en-dispositivo.sh (que instala con Gradle y pasa la cuenta a `am instrument`
#      sin mostrarla) y, mientras corre, hace de "la máquina" del protocolo de la prueba (design D12):
#        - la prueba crea /data/local/tmp/tabbie-ordenes.<paso>.listo;
#        - el script lo ve con `adb shell test -f`, hace lo suyo (mueve el simulador, pausa la réplica) y crea
#          tabbie-ordenes.<paso>.hecho; en h6-sin-respuesta toma la hora del dispositivo (ms) justo antes de
#          pausar la réplica y, después, la escribe en .pausada (con mv, para que la prueba no lea a medias);
#          espera .volver y hace lo mismo con la hora de reanudar en .reanudada. Si no puede tomar la hora, no
#          crea el archivo y la prueba falla diciendo que la máquina no anotó la hora;
#   5. guarda la evidencia en docs/evidencias/tk-09/: la salida del método, los tiempos que midió la prueba
#      (etiqueta TabbiePrueba: el aviso y la vuelta) y el registro de diagnóstico (etiqueta TabbieDiag). Nunca
#      Logcat entero, y toda la evidencia pasa por el filtro de emails y JWT.
# Al empezar y al terminar borra /data/local/tmp/tabbie-ordenes.*, y la réplica queda siempre reanudada.
#
# Uso, desde cualquier carpeta:
#   bash android/scripts/ordenes-en-dispositivo.sh            # los cinco métodos
#   bash android/scripts/ordenes-en-dispositivo.sh h1 h8      # solo esos pasos: h7, h1, h8, h6-sin-red, h6-sin-respuesta
#
# Sale con 0 si pasan todos los métodos pedidos, con 1 si alguno falla, y con 2 si faltó algo para correrlos o no
# se pudo preparar. No lee los archivos de entorno: solo se los pasa a docker compose.
set -uo pipefail
export MSYS_NO_PATHCONV=1

PERFIL=replica/entornos/local.env
APP=com.tabbie.waiter
CLASE=com.tabbie.waiter.ordenes.OrdenesDispositivoTest
BASE=/data/local/tmp/tabbie-ordenes
REPLICA=tabbie-waiter-replica-1
RESTAURANTE_2=22222222-2222-4222-8222-222222222222
EVIDENCIAS=docs/evidencias/tk-09
REGISTROS=simulator/registros
TOPE_POR_METODO=420 # s: lo más que se espera a un método, con su preparación y su instalación.

cd "$(dirname "$0")/../.." || exit 2
# shellcheck source=cuenta-de-prueba.sh
. android/scripts/cuenta-de-prueba.sh

PASOS_TODOS=(h7 h1 h8 h6-sin-red h6-sin-respuesta)
pasos=("$@")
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
    h7) echo HU_02_h7_elMozoDelRestaurante1NoVeLasMesasOcupadasDelRestaurante2 ;;
    h1) echo HU_02_h1_laMesa6QueOcupaESC1ApareceEnPendientesConSinPedidosEn30sOMenos ;;
    h8) echo HU_02_h8_laProvoletaCanceladaDejaDeVerseYElTotalBajaA1500En30sOMenos ;;
    h6-sin-red) echo HU_02_h6_sinRed_apareceElAvisoYAlVolverLaMesaSeActualizaEn5sOMenos ;;
    h6-sin-respuesta) echo HU_02_h6_sinRespuesta_apareceElAvisoYAlVolverSeVaEn5sOMenos ;;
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
mkdir -p "$REGISTROS" "$EVIDENCIAS"

en_el_dispositivo() { adb shell "$@" </dev/null; }

borrar_archivos_del_protocolo() { en_el_dispositivo "rm -f $BASE.*" >/dev/null 2>&1; }

crear_archivo() { en_el_dispositivo "touch $BASE.$1.$2" >/dev/null 2>&1; }

# hora_del_dispositivo: la hora del dispositivo en ms, o nada (y falla) si no se pudo tomar.
hora_del_dispositivo() {
  local hora
  hora=$(adb shell date +%s%3N </dev/null 2>/dev/null | tr -d '\r\n')
  case "$hora" in
    '' | *[!0-9]*) return 1 ;;
  esac
  printf '%s' "$hora"
}

# anotar_hora <archivo> <hora>: escribe la hora en un temporal y lo mueve en el mismo `adb shell`, así la prueba
# nunca ve el archivo a medias.
anotar_hora() {
  adb shell "echo $2 > $1.tmp && mv $1.tmp $1" </dev/null >/dev/null 2>&1
}

reanudar_la_replica() { docker unpause "$REPLICA" >/dev/null 2>&1; }

limpiar() {
  reanudar_la_replica
  en_el_dispositivo "cmd connectivity airplane-mode disable" >/dev/null 2>&1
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

preparar_datos() {
  local paso=$1 r="/registros/tk09-$1"
  rm -f "$REGISTROS/tk09-$paso"*.jsonl
  guest=""
  pedido=""
  case "$paso" in
    h7)
      # Las mesas 3 y 4 del restaurante 2 (ESC-8, DP-135) y la mesa 1 del restaurante 1 con una Provoleta.
      preparar "ESC-8 en la mesa 3 del restaurante 2: Empanadas de carne" \
        simulador esc-2 --restaurante "$RESTAURANTE_2" --mesa 3 --productos 9 --registro "$r-a.jsonl" &&
        preparar "ESC-8 en la mesa 4 del restaurante 2: Empanadas de carne" \
          simulador esc-2 --restaurante "$RESTAURANTE_2" --mesa 4 --productos 9 --registro "$r-b.jsonl" &&
        preparar "ESC-2 en la mesa 1: Provoleta" \
          simulador esc-2 --mesa 1 --productos 1 --registro "$r-c.jsonl"
      ;;
    h1 | h6-sin-respuesta)
      preparar "ESC-2 en la mesa 1: Provoleta" \
        simulador esc-2 --mesa 1 --productos 1 --registro "$r.jsonl"
      ;;
    h6-sin-red)
      preparar "ESC-2 en la mesa 1: Provoleta" \
        simulador esc-2 --mesa 1 --productos 1 --registro "$r.jsonl" || return 1
      guest=$(del_registro "$REGISTROS/tk09-$paso.jsonl" guestId)
      [ -n "$guest" ] || {
        echo "FALLA: el registro del simulador no trae el guestId." >&2
        return 1
      }
      ;;
    h8)
      # Un comensal con dos pedidos, de a uno: Provoleta ($ 4.500) y Agua mineral ($ 1.500).
      preparar "ESC-2 en la mesa 2: Provoleta" \
        simulador esc-2 --mesa 2 --productos 1 --registro "$r-provoleta.jsonl" || return 1
      guest=$(del_registro "$REGISTROS/tk09-$paso-provoleta.jsonl" guestId)
      pedido=$(del_registro "$REGISTROS/tk09-$paso-provoleta.jsonl" orderId)
      if [ -z "$guest" ] || [ -z "$pedido" ]; then
        echo "FALLA: el registro del simulador no trae el guestId o el pedido de la Provoleta." >&2
        return 1
      fi
      preparar "ESC-2 en la mesa 2, con el mismo comensal: Agua mineral" \
        simulador esc-2 --mesa 2 --invitado "$guest" --productos 6 --registro "$r-agua.jsonl"
      ;;
  esac
}

# --- 4. La máquina, durante el método ----------------------------------------------------------

# lo_de_la_maquina <paso> <pid de la prueba>: lo que la prueba le pide a la máquina. Si falla, no crea el archivo
# de respuesta, y la prueba falla diciendo que la máquina no avisó.
lo_de_la_maquina() {
  local paso=$1 pid=$2 r="/registros/tk09-$1"
  case "$paso" in
    h7) return 0 ;;
    h1)
      esperar_archivo "$BASE.h1.listo" "$pid" || return 1
      echo "· La prueba pidió ocupar la mesa 6: ESC-1"
      simulador esc-1 --mesa 6 --registro "$r-esc1.jsonl" >"$registro" 2>&1 || {
        tail -n 20 "$registro" >&2
        return 1
      }
      crear_archivo h1 hecho
      ;;
    h8)
      esperar_archivo "$BASE.h8.listo" "$pid" || return 1
      echo "· La prueba pidió cancelar la Provoleta: ESC-7"
      simulador esc-7 --mesa 2 --invitado "$guest" --pedido "$pedido" --registro "$r-esc7.jsonl" \
        >"$registro" 2>&1 || {
        tail -n 20 "$registro" >&2
        return 1
      }
      crear_archivo h8 hecho
      ;;
    h6-sin-red)
      esperar_archivo "$BASE.h6-sin-red.listo" "$pid" || return 1
      echo "· La prueba cortó la red: ESC-2 confirma una Cerveza artesanal en la mesa 1"
      simulador esc-2 --mesa 1 --invitado "$guest" --productos 7 --registro "$r-esc2.jsonl" \
        >"$registro" 2>&1 || {
        tail -n 20 "$registro" >&2
        return 1
      }
      crear_archivo h6-sin-red hecho
      ;;
    h6-sin-respuesta)
      esperar_archivo "$BASE.h6-sin-respuesta.listo" "$pid" || return 1
      echo "· La prueba está lista: pausa la réplica"
      local antes_de_pausar antes_de_reanudar
      antes_de_pausar=$(hora_del_dispositivo) || return 1
      docker pause "$REPLICA" >/dev/null 2>&1 || return 1
      anotar_hora "$BASE.h6-sin-respuesta.pausada" "$antes_de_pausar" || return 1
      # Con o sin ".volver" (la prueba lo crea siempre al terminar), la réplica no queda pausada.
      if esperar_archivo "$BASE.h6-sin-respuesta.volver" "$pid"; then
        echo "· La prueba pidió volver: reanuda la réplica"
      fi
      antes_de_reanudar=$(hora_del_dispositivo) || {
        reanudar_la_replica
        return 1
      }
      reanudar_la_replica
      anotar_hora "$BASE.h6-sin-respuesta.reanudada" "$antes_de_reanudar" || return 1
      ;;
  esac
}

# --- 5. Un método -------------------------------------------------------------------------------

resultados=()

correr_un_metodo() {
  local paso=$1 metodo
  metodo=$(metodo_de "$paso")
  local evidencia="$EVIDENCIAS/$paso.txt"
  echo
  echo "=== $paso · $metodo"

  reanudar_la_replica
  borrar_archivos_del_protocolo
  preparar "Recrea la base y levanta la réplica con $PERFIL" recrear_la_base || return 2
  preparar "Borra los datos de la app" borrar_datos_de_la_app || return 2
  adb shell input keyevent KEYCODE_WAKEUP </dev/null
  adb shell wm dismiss-keyguard </dev/null
  preparar_datos "$paso" || return 2
  adb logcat -c </dev/null >/dev/null 2>&1

  local inicio
  inicio=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  echo "· Corre el método"
  bash android/scripts/pruebas-en-dispositivo.sh local "$CLASE#$metodo" >"$salida" 2>&1 </dev/null &
  local pid=$!
  lo_de_la_maquina "$paso" "$pid"
  local maquina=$?
  # La máquina que falló no deja esperando a la prueba: se le corta el tope y se muestra lo que haya.
  wait "$pid"
  local resultado=$?
  reanudar_la_replica
  borrar_archivos_del_protocolo

  cat "$salida"
  [ "$maquina" -eq 0 ] || echo "FALLA: la máquina no pudo hacer lo que la prueba le pidió ($paso)." >&2
  [ "$maquina" -eq 0 ] || resultado=1

  # La evidencia: la salida de este método (ya sin la contraseña), los tiempos medidos y el registro de
  # diagnóstico. Todo pasa por el filtro de emails y JWT.
  {
    echo "método: $CLASE#$metodo"
    echo "inicio: $inicio"
    echo "fin: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo "resultado: $([ "$resultado" -eq 0 ] && echo pasó || echo falló)"
    echo
    echo "--- salida de la prueba"
    cat "$salida"
    echo
    echo "--- registro de diagnóstico (etiqueta TabbieDiag)"
    adb logcat -d -v raw -s TabbieDiag:I </dev/null 2>/dev/null | tr -d '\r'
    echo
    echo "--- tiempos medidos (etiqueta TabbiePrueba)"
    adb logcat -d -v raw -s TabbiePrueba:I </dev/null 2>/dev/null | tr -d '\r' |
      grep -v '^--------- beginning of'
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
