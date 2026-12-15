#!/usr/bin/env bash
# "Confirmar pago" y "Eliminar" en el emulador, contra la réplica con Firebase (perfil local.env): HU-07.c1 con
# HU-07.h4, HU-07.c2, HU-07.c3, HU-07.h5, HU-07.h2 y HU-07.h1 con el rechazo de T12 (DP-138), con
# com.tabbie.waiter.pagos.ConfirmarOEliminarDispositivoTest (change tk-15-confirmar-o-eliminar, design D11, DP-214).
# Saca las capturas de P-05, P-06, P-06b, P-07, P-08, P-09, P-10, P-11 y la de HU-07.h2 con el diálogo abierto.
#
# ATENCIÓN: hace `docker compose down -v` con el perfil local, una vez por método. Borra la base de la réplica y
# la vuelve a cargar. Un método por vez y con la base recién cargada.
#
# Qué hace, para cada método pedido:
#   1. recrea la base y comprueba que la réplica corre;
#   2. borra los datos de la app, para que no quede una sesión iniciada;
#   3. prepara los datos con el simulador, en el restaurante 1 (los ids salen de lo que imprime el simulador y el
#      nombre del comensal, de su registro; nunca de la app). La Provoleta cuesta $ 4.500:
#        c1-h4:      ESC-1 y ESC-5 (--monto 1500 --propina 150 --metodo POS) en la mesa 1;
#        c2:         ESC-1, ESC-2 (una Provoleta) y ESC-5 (--monto 1500 --propina 150) en la mesa 1: el total
#                    alcanza para el monto sin propina;
#        c3:         ESC-5 (--monto 1500) y ESC-6 (--monto 1000) en la mesa 2;
#        h5:         ESC-6 (--monto 1000) en la mesa 3;
#        h2:         ESC-1, ESC-2 (una Provoleta) y ESC-5 (--monto 1500 --propina 150) en la mesa 1: el total
#                    ($ 4.500) es más del doble del monto sin propina, así un segundo T12 no lo frena el tope (DP-138);
#        h1-rechazo: ESC-5 (--monto 1500) en la mesa 1, sin pedidos: el total es 0 y T12 responde 400 sin escribir;
#   4. deja en /data/local/tmp/tabbie-confirmar.datos las líneas clave=valor que la prueba lee (solicitud, nombre,
#      amount, noTipAmount, method y sinComensal, según el método), escritas con mv para que no las lea a medias;
#   5. corre el método con pruebas-en-dispositivo.sh (que instala con Gradle y pasa la cuenta a `am instrument`
#      sin mostrarla) y, mientras corre, hace de "la máquina" del protocolo de la prueba:
#        - captura: la prueba crea tabbie-confirmar.captura.<nombre>.listo; la máquina saca la captura a
#          docs/evidencias/tk-15/capturas/<nombre>-<1280|1920>.png, borra el .listo y crea
#          tabbie-confirmar.captura.<nombre>.hecho;
#        - h2: con el diálogo abierto, la prueba crea tabbie-confirmar.h2.listo; la máquina corre
#          confirmar-otra-tablet --mesa 1 (el segundo mozo, DP-132) y, si terminó con 0, crea
#          tabbie-confirmar.h2.hecho con hora=<ms del dispositivo antes de confirmar>;
#   6. guarda la evidencia en docs/evidencias/tk-15/<paso>[-1920].txt: la salida del método, el registro de
#      diagnóstico (etiqueta TabbieDiag) y lo que anotó la prueba (etiqueta TabbiePrueba). Nunca Logcat entero, y
#      toda la evidencia pasa por el filtro de emails y JWT (DP-96).
# Al empezar y al terminar borra /data/local/tmp/tabbie-confirmar.*, y la réplica queda siempre reanudada.
#
# Uso, desde cualquier carpeta:
#   bash android/scripts/confirmar-en-dispositivo.sh                  # los seis métodos, a 1280×800
#   bash android/scripts/confirmar-en-dispositivo.sh c2 h2            # solo esos pasos: c1-h4, c2, c3, h5, h2, h1-rechazo
#   bash android/scripts/confirmar-en-dispositivo.sh --1920 c1-h4     # a 1920×1200 (wm size y wm density 240); al
#                                                                     # terminar, los vuelve a su valor
#
# Sale con 0 si pasan todos los métodos pedidos, con 1 si alguno falla, y con 2 si faltó algo para correrlos o no
# se pudo preparar. No lee los archivos de entorno: solo se los pasa a docker compose.
set -uo pipefail
export MSYS_NO_PATHCONV=1

PERFIL=replica/entornos/local.env
APP=com.tabbie.waiter
CLASE=com.tabbie.waiter.pagos.ConfirmarOEliminarDispositivoTest
BASE=/data/local/tmp/tabbie-confirmar
DATOS=$BASE.datos
REPLICA=tabbie-waiter-replica-1
EVIDENCIAS=docs/evidencias/tk-15
CAPTURAS=$EVIDENCIAS/capturas
REGISTROS=simulator/registros
TOPE_POR_METODO=420 # s: lo más que se espera a un método, con su preparación y su instalación.

# Los productos de los datos iniciales, por id: la Provoleta ($ 4.500) es la de las maquetas.
PROVOLETA=1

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

PASOS_TODOS=(c1-h4 c2 c3 h5 h2 h1-rechazo)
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
    c1-h4) echo HU_07_c1_h4_elDialogoMuestraLaSolicitudYVolverLoCierraSinMandarNada ;;
    c2) echo HU_07_c2_confirmarSacaLaSolicitudAvisaYSubeLoPagadoEnElMontoSinPropina ;;
    c3) echo HU_07_c3_eliminarLasDosSolicitudesBajaElIndicadorDeAUnoYAvisaCadaUna ;;
    h5) echo HU_07_h5_sinComensalConfirmarPagoEstaDeshabilitadoYNoSaleNada ;;
    h2) echo HU_07_h2_confirmadaEnOtraTabletNoSeConfirmaDosVecesYAvisaQueYaNoEsta ;;
    h1-rechazo) echo HU_07_h1_rechazo_elT12RechazadoDejaLaSolicitudConSuAvisoYLoPagadoIgual ;;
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

# escribir_archivo <ruta>: escribe lo que llega por stdin en un temporal y lo mueve en el mismo `adb shell`, así la
# prueba nunca ve el archivo a medias. Por stdin, porque el nombre del comensal lleva espacios.
escribir_archivo() {
  local ruta=$1
  adb shell "cat > $ruta.tmp && mv $ruta.tmp $ruta" >/dev/null 2>&1
}

# hora_del_dispositivo: la hora del dispositivo en ms, o nada (y falla) si no se pudo tomar.
hora_del_dispositivo() {
  local hora
  hora=$(adb shell date +%s%3N </dev/null 2>/dev/null | tr -d '\r\n')
  case "$hora" in
    '' | *[!0-9]*) return 1 ;;
  esac
  printf '%s' "$hora"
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

# de_la_salida <campo>: el campo de texto de la línea JSON que imprimió la última preparación (requestId, guestId).
de_la_salida() { grep -o "\"$1\":\"[^\"]*\"" "$registro" | tail -n 1 | cut -d'"' -f4; }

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

# registro_de <paso> <sufijo>: la ruta del registro del simulador, dentro del contenedor.
registro_de() { echo "/registros/tk15-$1-$2.jsonl"; }

guest=""
solicitud=""
nombre=""

# esc_1 <paso> <mesa>: ocupa la mesa con un comensal y lo toma.
esc_1() {
  preparar "ESC-1 en la mesa $2" simulador esc-1 --mesa "$2" --comensales 1 --registro "$(registro_de "$1" esc1)" ||
    return 1
  guest=$(de_la_salida guestId)
  [ -n "$guest" ] || {
    echo "FALLA: ESC-1 no imprimió el guestId." >&2
    return 1
  }
}

# esc_2 <paso> <mesa>: confirma una Provoleta del comensal de ESC-1.
esc_2() {
  preparar "ESC-2 en la mesa $2: Provoleta" simulador esc-2 --mesa "$2" --invitado "$guest" \
    --productos "$PROVOLETA" --registro "$(registro_de "$1" esc2)"
}

# cobro <paso> <esc-5|esc-6> <mesa> <opciones…>: pide un cobro y deja su requestId en $solicitud y el nombre del
# comensal en $nombre. El nombre es el que manda el simulador ("Invitado " y los primeros 8 caracteres del
# guestId), y sale de su salida, no de la app.
cobro() {
  local paso=$1 escenario=$2 mesa=$3 invitado
  shift 3
  preparar "${escenario^^} en la mesa $mesa: $*" simulador "$escenario" --mesa "$mesa" "$@" \
    --registro "$(registro_de "$paso" "$escenario")" || return 1
  solicitud=$(de_la_salida requestId)
  invitado=$(grep -o '"guestId":"[^"]*"' "$registro" | tail -n 1 | cut -d'"' -f4)
  if [ -z "$solicitud" ] || [ -z "$invitado" ]; then
    echo "FALLA: ${escenario^^} no imprimió el requestId o el guestId." >&2
    return 1
  fi
  nombre="Invitado ${invitado:0:8}"
}

preparar_datos() {
  local paso=$1 sin_comensal
  rm -f "$REGISTROS/tk15-$paso"*.jsonl
  guest=""
  solicitud=""
  nombre=""
  case "$paso" in
    c1-h4)
      esc_1 "$paso" 1 && cobro "$paso" esc-5 1 --monto 1500 --propina 150 --metodo POS || return 1
      printf 'solicitud=%s\nnombre=%s\namount=1650\nnoTipAmount=1500\nmethod=POS\n' "$solicitud" "$nombre" |
        escribir_archivo "$DATOS"
      ;;
    c2 | h2)
      esc_1 "$paso" 1 && esc_2 "$paso" 1 && cobro "$paso" esc-5 1 --monto 1500 --propina 150 || return 1
      printf 'solicitud=%s\nnombre=%s\nnoTipAmount=1500\n' "$solicitud" "$nombre" | escribir_archivo "$DATOS"
      ;;
    c3)
      cobro "$paso" esc-6 2 --monto 1000 || return 1
      sin_comensal=$solicitud
      cobro "$paso" esc-5 2 --monto 1500 || return 1
      printf 'solicitud=%s\nnombre=%s\nsinComensal=%s\n' "$solicitud" "$nombre" "$sin_comensal" |
        escribir_archivo "$DATOS"
      ;;
    h5)
      cobro "$paso" esc-6 3 --monto 1000 || return 1
      printf 'solicitud=%s\n' "$solicitud" | escribir_archivo "$DATOS"
      ;;
    h1-rechazo)
      cobro "$paso" esc-5 1 --monto 1500 || return 1
      printf 'solicitud=%s\nnombre=%s\n' "$solicitud" "$nombre" | escribir_archivo "$DATOS"
      ;;
  esac
}

# --- 4. La máquina, durante el método ----------------------------------------------------------

# Saca las capturas que pide la prueba, mientras la prueba corre: tabbie-confirmar.captura.<nombre>.listo →
# capturas/<nombre>-<tamaño>.png y tabbie-confirmar.captura.<nombre>.hecho.
capturas() {
  local pid=$1 pedidas ruta nombre_de_la_captura
  while kill -0 "$pid" 2>/dev/null; do
    pedidas=$(adb shell "ls $BASE.captura.*.listo 2>/dev/null" </dev/null 2>/dev/null | tr -d '\r')
    for ruta in $pedidas; do
      nombre_de_la_captura=${ruta#"$BASE.captura."}
      nombre_de_la_captura=${nombre_de_la_captura%.listo}
      if adb exec-out screencap -p >"$CAPTURAS/$nombre_de_la_captura-$tamano.png" </dev/null 2>/dev/null &&
        [ -s "$CAPTURAS/$nombre_de_la_captura-$tamano.png" ]; then
        echo "· Captura: $CAPTURAS/$nombre_de_la_captura-$tamano.png"
        en_el_dispositivo "rm -f $ruta && touch $BASE.captura.$nombre_de_la_captura.hecho" >/dev/null 2>&1
      fi
    done
    sleep 0.2
  done
}

# lo_de_la_maquina <paso> <pid de la prueba>: lo que la prueba le pide a la máquina. Si falla, no crea el archivo
# de respuesta, y la prueba falla por su tope.
lo_de_la_maquina() {
  local paso=$1 pid=$2 antes
  case "$paso" in
    h2)
      esperar_archivo "$BASE.h2.listo" "$pid" || return 1
      echo "· El diálogo está abierto: confirmar-otra-tablet confirma la solicitud de la mesa 1"
      antes=$(hora_del_dispositivo) || return 1
      simulador confirmar-otra-tablet --mesa 1 --registro "$(registro_de "$paso" otra-tablet)" \
        >"$registro" 2>&1 </dev/null || {
        tail -n 20 "$registro" >&2
        return 1
      }
      printf 'hora=%s\n' "$antes" | escribir_archivo "$BASE.h2.hecho"
      ;;
    *) return 0 ;;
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
  wait "$pid"
  local resultado=$?
  wait "$capturador" 2>/dev/null
  reanudar_la_replica
  borrar_archivos_del_protocolo

  cat "$salida"
  [ "$maquina" -eq 0 ] || echo "FALLA: la máquina no pudo hacer lo que la prueba le pidió ($paso)." >&2
  [ "$maquina" -eq 0 ] || resultado=1

  # La evidencia: la salida de este método (ya sin la contraseña), el registro de diagnóstico y lo que anotó la
  # prueba. Todo pasa por el filtro de emails y JWT (DP-96).
  {
    echo "método: $CLASE#$metodo"
    echo "tamaño: $tamano"
    echo "inicio: $inicio"
    echo "fin: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo "resultado: $([ "$resultado" -eq 0 ] && echo pasó || echo falló)"
    echo
    echo "--- salida de la prueba"
    cat "$salida"
    echo
    echo "--- registro de diagnóstico (etiqueta TabbieDiag)"
    adb logcat -d -v raw -s TabbieDiag:I </dev/null 2>/dev/null | tr -d '\r' | grep -v '^--------- beginning of'
    echo
    echo "--- lo que anotó la prueba (etiqueta TabbiePrueba)"
    adb logcat -d -v raw -s TabbiePrueba:I </dev/null 2>/dev/null | tr -d '\r' | grep -v '^--------- beginning of'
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
