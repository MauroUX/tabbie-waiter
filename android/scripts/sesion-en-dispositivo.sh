#!/usr/bin/env bash
# El inicio de sesión en el emulador, contra la réplica con Firebase (perfil local.env): HU-01.c1, c2, h1, h2, h3,
# h5 y h6, RNF-10 con el teclado abierto (I-07) e I-03 con la réplica pausada, con
# com.tabbie.waiter.sesion.SesionDispositivoTest (DP-175, DP-179, DP-181, DP-184).
#
# ATENCIÓN: hace `docker compose down -v` con el perfil local, una vez por corrida. Borra la base de la réplica y
# la vuelve a cargar con ESC-1 en la mesa 1 del restaurante 1 y ESC-8 en las mesas 3 y 4 del restaurante 2
# (DP-135): el salón que miran HU-01.c1 y HU-01.h6.
#
# Los pasos, cada uno con los datos de la app borrados (pm clear) antes de entrar por la pantalla:
#   c1-h3   HU-01.c1 · force-stop · HU-01.h3 (la sesión guardada vuelve al reabrir)
#   h6      HU-01.h6 (el mozo del restaurante 1 ve solo sus mesas) · force-stop · HU-01.h6 al reabrir
#   h1-h2   HU-01.h1 (contraseña incorrecta) y HU-01.h2 (modo avión; siempre se apaga al terminar)
#   c2-h5   HU-01.c2 (la cuenta que no es de mozo) · force-stop · las comprobaciones de run-as de design D4 (el
#           archivo files/datastore/sesion.cifrada no existe o tiene 0 bytes, y ningún archivo de shared_prefs/
#           tiene la sesión de Firebase, sin mostrar contenido) · HU-01.h5. Exige CONTRASENA_USUARIO_R1.
#   teclado RNF-10 con el teclado abierto (I-07). Pone show_ime_with_hard_keyboard en 1 y lo restaura.
#   i03     Solo con --capturas: I-03 (Entrando…) con la réplica pausada. El script hace de "la máquina" del
#           protocolo de /data/local/tmp/tabbie-sesion.i03.{listo,hecho,volver}: pausa la réplica y la reanuda
#           siempre.
#
# La evidencia queda en docs/evidencias/tk-11/<paso>.txt: la salida de cada método, las líneas de TabbieDiag
# (`adb logcat -d -v raw -s TabbieDiag:I`, nunca Logcat entero) y el resultado de las comprobaciones de run-as, todo
# con el filtro de emails y JWT.
#
# Uso, desde cualquier carpeta:
#   bash android/scripts/sesion-en-dispositivo.sh                       # todos los pasos
#   bash android/scripts/sesion-en-dispositivo.sh c1-h3 h6              # solo esos pasos
#   bash android/scripts/sesion-en-dispositivo.sh --capturas 1280       # además, las capturas de I-01 a I-07
#   bash android/scripts/sesion-en-dispositivo.sh --capturas 1920       # a 1920×1200 (wm size y wm density, y se restauran)
# Las capturas quedan en docs/evidencias/tk-11/capturas/I-0N-<ancho>.png.
#
# Sale con 0 si pasan todos los pasos pedidos, con 1 si alguno falla, y con 2 si faltó algo para correrlos o no se
# pudo preparar. No lee los archivos de entorno: solo se los pasa a docker compose. Nunca muestra una contraseña.
set -uo pipefail
export MSYS_NO_PATHCONV=1
unset COMPOSE_PROJECT_NAME

PERFIL=replica/entornos/local.env
APP=com.tabbie.waiter
CLASE=com.tabbie.waiter.sesion.SesionDispositivoTest
BASE=/data/local/tmp/tabbie-sesion
REPLICA=tabbie-waiter-replica-1
RESTAURANTE_2=22222222-2222-4222-8222-222222222222
ARCHIVO_DE_SESION=files/datastore/sesion.cifrada
EVIDENCIAS=docs/evidencias/tk-11
REGISTROS=simulator/registros
TOPE_POR_METODO=420 # s: lo más que se espera a un método, con su instalación.

cd "$(dirname "$0")/../.." || exit 2
# shellcheck source=cuenta-de-prueba.sh
. android/scripts/cuenta-de-prueba.sh

PASOS_TODOS=(c1-h3 h6 h1-h2 c2-h5 teclado)
ancho=""
pedidos=()
while [ $# -gt 0 ]; do
  case "$1" in
    --capturas)
      shift
      ancho=${1:-}
      ;;
    --capturas=*) ancho=${1#--capturas=} ;;
    *) pedidos+=("$1") ;;
  esac
  [ $# -eq 0 ] || shift
done
case "$ancho" in
  '' | 1280 | 1920) ;;
  *)
    echo "--capturas pide 1280 o 1920." >&2
    exit 2
    ;;
esac

pasos=("${pedidos[@]}")
if [ ${#pasos[@]} -eq 0 ]; then
  pasos=("${PASOS_TODOS[@]}")
  [ -z "$ancho" ] || pasos+=(i03)
fi
for paso in "${pasos[@]}"; do
  case " ${PASOS_TODOS[*]} i03 " in
    *" $paso "*) ;;
    *)
      echo "Paso desconocido: $paso. Los pasos son: ${PASOS_TODOS[*]} i03" >&2
      exit 2
      ;;
  esac
  if [ "$paso" = i03 ] && [ -z "$ancho" ]; then
    echo "El paso i03 es solo de las capturas: pedilo con --capturas 1280 o --capturas 1920." >&2
    exit 2
  fi
done

pide() {
  case " ${pasos[*]} " in
    *" $1 "*) return 0 ;;
    *) return 1 ;;
  esac
}

metodos_de() {
  case "$1" in
    c1-h3) echo HU_01_c1_elMozoEntraPorLaPantallaYVeOrdenes HU_01_h3_alReabrirSeVeOrdenesSinElInicioDeSesion ;;
    h6) echo HU_01_h6_elMozoDelRestaurante1VeSoloSusMesas HU_01_h6_alReabrirSigueViendoSoloSusMesas ;;
    h1-h2) echo HU_01_h1_conUnaContrasenaIncorrectaSigueEnElInicioDeSesion HU_01_h2_sinRedAvisaQueNoHayConexion ;;
    c2-h5) echo HU_01_c2_laCuentaQueNoEsDeMozoVeElMensajeYNuncaLaOperacion HU_01_h5_alReabrirDespuesDelRechazoSeVeElInicioDeSesion ;;
    teclado) echo RNF_10_conElTecladoAbiertoSeVenElCampoYEntrar ;;
    i03) echo I_03_entrandoConLaReplicaPausada ;;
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
if pide c2-h5 && [ -z "$(contrasena_de_usuario)" ]; then
  falta "CONTRASENA_USUARIO_R1 no está cargada: es la contraseña de la cuenta que no es de mozo (DP-181)."
fi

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
acumulado=$(mktemp)
mkdir -p "$REGISTROS" "$EVIDENCIAS"

en_el_dispositivo() { adb shell "$@" </dev/null; }

borrar_archivos_del_protocolo() { en_el_dispositivo "rm -f $BASE*" >/dev/null 2>&1; }

crear_archivo() { en_el_dispositivo "touch $BASE.$1.$2" >/dev/null 2>&1; }

reanudar_la_replica() { docker unpause "$REPLICA" >/dev/null 2>&1; }

ime_guardado=""
ime_cambiado=0
pantalla_cambiada=0

restaurar_el_teclado() {
  [ "$ime_cambiado" -eq 1 ] || return 0
  if [ "$ime_guardado" = null ] || [ -z "$ime_guardado" ]; then
    en_el_dispositivo "settings delete secure show_ime_with_hard_keyboard" >/dev/null 2>&1
  else
    en_el_dispositivo "settings put secure show_ime_with_hard_keyboard $ime_guardado" >/dev/null 2>&1
  fi
  ime_cambiado=0
}

restaurar_la_pantalla() {
  [ "$pantalla_cambiada" -eq 1 ] || return 0
  en_el_dispositivo "wm size reset" >/dev/null 2>&1
  en_el_dispositivo "wm density reset" >/dev/null 2>&1
  pantalla_cambiada=0
}

limpiar() {
  reanudar_la_replica
  en_el_dispositivo "cmd connectivity airplane-mode disable" >/dev/null 2>&1
  restaurar_el_teclado
  restaurar_la_pantalla
  borrar_archivos_del_protocolo
  rm -f "$registro" "$salida" "$acumulado"
}
trap limpiar EXIT

# preparar <qué hace> <comando…>: la salida se muestra solo si falla.
preparar() {
  echo "· $1"
  shift
  if ! "$@" >"$registro" 2>&1 </dev/null; then
    tail -n 20 "$registro" >&2
    echo "FALLA: no se pudo preparar. No corrió." >&2
    return 1
  fi
}

borrar_datos_de_la_app() {
  # Si no está instalada no hay nada que borrar: la instala pruebas-en-dispositivo.sh.
  adb shell pm list packages "$APP" | tr -d '\r' | grep -qx "package:$APP" || return 0
  adb shell pm clear "$APP" | grep -q Success
}

detener_la_app() { adb shell am force-stop "$APP" </dev/null; }

recrear_la_base() {
  dc down -v && dc up -d --build --wait && dc --profile simulador build simulador &&
    docker ps --format '{{.Names}}' | grep -qx "$REPLICA"
}

# El salón de HU-01.c1 y HU-01.h6: ESC-1 en la mesa 1 del restaurante 1 y ESC-8 en las mesas 3 y 4 del 2.
cargar_el_salon() {
  rm -f "$REGISTROS"/tk11-*.jsonl
  preparar "ESC-1 en la mesa 1 del restaurante 1" \
    simulador esc-1 --mesa 1 --registro /registros/tk11-esc1.jsonl &&
    preparar "ESC-8 en la mesa 3 del restaurante 2: Empanadas de carne" \
      simulador esc-2 --restaurante "$RESTAURANTE_2" --mesa 3 --productos 9 --registro /registros/tk11-esc8-a.jsonl &&
    preparar "ESC-8 en la mesa 4 del restaurante 2: Empanadas de carne" \
      simulador esc-2 --restaurante "$RESTAURANTE_2" --mesa 4 --productos 9 --registro /registros/tk11-esc8-b.jsonl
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

filtrar() {
  sed -E 's/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+/<email>/g; s/eyJ[A-Za-z0-9._-]+/<jwt>/g'
}

# correr_metodo <método>: corre un método con pruebas-en-dispositivo.sh (que instala con Gradle y pasa las cuentas
# a `am instrument` sin mostrarlas) y deja su salida, ya sin contraseñas, en la evidencia del paso.
correr_metodo() {
  local metodo=$1
  echo "· Corre $metodo"
  bash android/scripts/pruebas-en-dispositivo.sh local "$CLASE#$metodo" >"$salida" 2>&1 </dev/null
  local resultado=$?
  cat "$salida"
  {
    echo "--- método: $CLASE#$metodo"
    echo "resultado: $([ "$resultado" -eq 0 ] && echo pasó || echo falló)"
    cat "$salida"
    # Después de cada método, no al final del paso: varios métodos limpian Logcat al empezar, y lo del método
    # anterior se perdería.
    echo "--- registro de diagnóstico (etiqueta TabbieDiag)"
    adb logcat -d -v raw -s TabbieDiag:I </dev/null 2>/dev/null | tr -d '\r' | grep -v '^--------- beginning of'
    echo
  } | filtrar >>"$acumulado"
  return "$resultado"
}

# --- 3. Las comprobaciones de run-as (design D4) -------------------------------------------------

# Sin imprimir contenido: solo si el archivo cifrado está vacío o no existe, y si algún archivo de shared_prefs/
# tiene la sesión de Firebase. Escribe el resultado en la evidencia.
comprobar_sin_rastros() {
  echo "· Comprueba con run-as que el rechazo no dejó rastros"
  local resultado=0 tamano ocultos
  if ! adb shell "run-as $APP true" </dev/null >/dev/null 2>&1; then
    echo "FALLA: run-as no funciona: la variante local de depuración tiene que estar instalada." >&2
    echo "--- run-as: no disponible" >>"$acumulado"
    return 1
  fi
  tamano=$(adb shell "run-as $APP sh -c 'if [ -e $ARCHIVO_DE_SESION ]; then stat -c %s $ARCHIVO_DE_SESION; else echo ausente; fi'" \
    </dev/null 2>/dev/null | tr -d '\r\n')
  echo "--- comprobaciones de run-as (sin contenido)" >>"$acumulado"
  case "$tamano" in
    ausente)
      echo "$ARCHIVO_DE_SESION: no existe · OK" >>"$acumulado"
      ;;
    0)
      echo "$ARCHIVO_DE_SESION: 0 bytes · OK" >>"$acumulado"
      ;;
    *[!0-9]* | '')
      echo "$ARCHIVO_DE_SESION: no se pudo leer el tamaño · FALLA" >>"$acumulado"
      resultado=1
      ;;
    *)
      echo "$ARCHIVO_DE_SESION: $tamano bytes · FALLA" >>"$acumulado"
      resultado=1
      ;;
  esac
  # grep -l solo lista nombres de archivo; la sesión de Firebase está en shared_prefs/ si el usuario sigue guardado.
  ocultos=$(adb shell "run-as $APP sh -c 'grep -l com.google.firebase.auth.FIREBASE_USER shared_prefs/* 2>/dev/null; true'" \
    </dev/null 2>/dev/null | tr -d '\r' | sed '/^$/d')
  if [ -z "$ocultos" ]; then
    echo "shared_prefs/: ningún archivo tiene la sesión de Firebase · OK" >>"$acumulado"
  else
    echo "shared_prefs/: la sesión de Firebase está en $(printf '%s' "$ocultos" | wc -l | tr -d ' ') archivo(s) · FALLA" >>"$acumulado"
    resultado=1
  fi
  tail -n 3 "$acumulado"
  [ "$resultado" -eq 0 ] || echo "FALLA: el rechazo dejó rastros en la tablet." >&2
  return "$resultado"
}

# --- 4. Las capturas ----------------------------------------------------------------------------

bajar_capturas() {
  [ -n "$ancho" ] || return 0
  local n ruta
  mkdir -p "$EVIDENCIAS/capturas"
  for n in I-01 I-02 I-03 I-04 I-05 I-06 I-07; do
    ruta=/data/local/tmp/tabbie-sesion-captura-$n.png
    if adb shell "test -f $ruta" </dev/null >/dev/null 2>&1; then
      adb exec-out cat "$ruta" </dev/null >"$EVIDENCIAS/capturas/$n-$ancho.png"
      adb shell "rm -f $ruta" </dev/null >/dev/null 2>&1
      echo "· Captura: $EVIDENCIAS/capturas/$n-$ancho.png"
    fi
  done
}

# --- 5. Un paso ---------------------------------------------------------------------------------

resultados=()

# i03: la prueba avisa con un archivo, el script pausa la réplica y la prueba toca "Entrar".
correr_i03() {
  local metodo
  metodo=$(metodos_de i03)
  echo "· Corre $metodo"
  bash android/scripts/pruebas-en-dispositivo.sh local "$CLASE#$metodo" >"$salida" 2>&1 </dev/null &
  local pid=$!
  local maquina=0
  if esperar_archivo "$BASE.i03.listo" "$pid"; then
    echo "· La prueba está lista: pausa la réplica"
    if docker pause "$REPLICA" >/dev/null 2>&1; then
      crear_archivo i03 hecho
      if esperar_archivo "$BASE.i03.volver" "$pid"; then
        echo "· La prueba pidió volver: reanuda la réplica"
      fi
    else
      maquina=1
    fi
  else
    maquina=1
  fi
  reanudar_la_replica
  wait "$pid"
  local resultado=$?
  reanudar_la_replica
  cat "$salida"
  [ "$maquina" -eq 0 ] || echo "FALLA: la máquina no pudo hacer lo que la prueba le pidió (i03)." >&2
  [ "$maquina" -eq 0 ] || resultado=1
  {
    echo "--- método: $CLASE#$metodo"
    echo "resultado: $([ "$resultado" -eq 0 ] && echo pasó || echo falló)"
    cat "$salida"
    echo "--- registro de diagnóstico (etiqueta TabbieDiag)"
    adb logcat -d -v raw -s TabbieDiag:I </dev/null 2>/dev/null | tr -d '\r' | grep -v '^--------- beginning of'
    echo
  } | filtrar >>"$acumulado"
  return "$resultado"
}

correr_un_paso() {
  local paso=$1 metodo resultado=0
  local evidencia="$EVIDENCIAS/$paso.txt"
  echo
  echo "=== $paso"
  : >"$acumulado"
  reanudar_la_replica
  borrar_archivos_del_protocolo
  adb shell input keyevent KEYCODE_WAKEUP </dev/null
  adb shell wm dismiss-keyguard </dev/null
  adb logcat -c </dev/null >/dev/null 2>&1

  local inicio
  inicio=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  case "$paso" in
    c1-h3)
      preparar "Borra los datos de la app" borrar_datos_de_la_app || return 2
      correr_metodo "$(metodos_de c1-h3 | cut -d' ' -f1)" || resultado=1
      if [ "$resultado" -eq 0 ]; then
        detener_la_app
        correr_metodo "$(metodos_de c1-h3 | cut -d' ' -f2)" || resultado=1
      fi
      ;;
    h6)
      preparar "Borra los datos de la app" borrar_datos_de_la_app || return 2
      correr_metodo "$(metodos_de h6 | cut -d' ' -f1)" || resultado=1
      if [ "$resultado" -eq 0 ]; then
        detener_la_app
        correr_metodo "$(metodos_de h6 | cut -d' ' -f2)" || resultado=1
      fi
      ;;
    h1-h2)
      preparar "Borra los datos de la app" borrar_datos_de_la_app || return 2
      correr_metodo "$(metodos_de h1-h2 | cut -d' ' -f1)" || resultado=1
      correr_metodo "$(metodos_de h1-h2 | cut -d' ' -f2)" || resultado=1
      # Siempre, pase lo que pase: el emulador no queda sin red.
      en_el_dispositivo "cmd connectivity airplane-mode disable" >/dev/null 2>&1
      ;;
    c2-h5)
      preparar "Borra los datos de la app" borrar_datos_de_la_app || return 2
      correr_metodo "$(metodos_de c2-h5 | cut -d' ' -f1)" || resultado=1
      if [ "$resultado" -eq 0 ]; then
        detener_la_app
        comprobar_sin_rastros || resultado=1
      fi
      if [ "$resultado" -eq 0 ]; then
        correr_metodo "$(metodos_de c2-h5 | cut -d' ' -f2)" || resultado=1
      fi
      ;;
    teclado)
      ime_guardado=$(adb shell settings get secure show_ime_with_hard_keyboard </dev/null | tr -d '\r\n')
      ime_cambiado=1
      en_el_dispositivo "settings put secure show_ime_with_hard_keyboard 1" >/dev/null 2>&1
      preparar "Borra los datos de la app" borrar_datos_de_la_app || {
        restaurar_el_teclado
        return 2
      }
      correr_metodo "$(metodos_de teclado)" || resultado=1
      restaurar_el_teclado
      ;;
    i03)
      preparar "Borra los datos de la app" borrar_datos_de_la_app || return 2
      correr_i03 || resultado=1
      ;;
  esac

  bajar_capturas
  {
    echo "paso: $paso"
    echo "inicio: $inicio"
    echo "fin: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo "resultado: $([ "$resultado" -eq 0 ] && echo pasó || echo falló)"
    echo
    cat "$acumulado"
  } 2>&1 | filtrar >"$evidencia"
  echo "Evidencia: $evidencia"
  return "$resultado"
}

# --- 6. La corrida -----------------------------------------------------------------------------

borrar_archivos_del_protocolo
if [ "$ancho" = 1920 ]; then
  pantalla_cambiada=1
  en_el_dispositivo "wm size 1920x1200" >/dev/null 2>&1
  en_el_dispositivo "wm density 240" >/dev/null 2>&1
fi
[ -z "$ancho" ] || export CAPTURAS=$ancho

preparar "Recrea la base y levanta la réplica con $PERFIL" recrear_la_base || exit 2
cargar_el_salon || exit 2

hubo_fallas=0
hubo_error=0
for paso in "${pasos[@]}"; do
  correr_un_paso "$paso"
  codigo=$?
  case "$codigo" in
    0) resultados+=("PASÓ      $paso") ;;
    2)
      resultados+=("NO CORRIÓ $paso")
      hubo_error=1
      ;;
    *)
      resultados+=("FALLÓ     $paso")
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
