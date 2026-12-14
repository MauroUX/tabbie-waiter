#!/usr/bin/env bash
# La tarjeta de "Órdenes" y el cronómetro en el emulador, contra la réplica con Firebase (perfil local.env):
# HU-02.c4, HU-02.c5 con HU-02.h3, HU-02.h4 y HU-02.h5, con com.tabbie.waiter.ordenes.TarjetaDispositivoTest
# (change tk-10-tarjeta-y-cronometro, design D10, DP-204). Saca las capturas de O-05, O-08, O-09 y O-10.
#
# ATENCIÓN: hace `docker compose down -v` con el perfil local, una vez por método. Borra la base de la réplica y
# la vuelve a cargar. Un método por vez y con la base recién cargada: todos usan la mesa 1 del restaurante 1, cuyos
# umbrales en los datos iniciales son 60, 120 y 180 s.
#
# Qué hace, para cada método pedido:
#   1. recrea la base y comprueba que la réplica corre;
#   2. borra los datos de la app, para que no quede una sesión iniciada;
#   3. prepara la mesa 1 con el simulador (los ids y las horas salen de su registro, `--registro`, y el total, de
#      lo que imprime `cobro-otra-tablet`; nunca de la app):
#        c4:   ESC-1 con 2 comensales, ESC-2, ESC-4 (la ayuda) y cobro-otra-tablet --dejar-pagado 2000, con el
#              mismo comensal en los tres escenarios, así la mesa sigue en 2 comensales;
#        c5h3: ESC-1 con 2 comensales. ESC-2 corre después, justo antes de `am instrument` (ANTES_DE_CORRER de
#              pruebas-en-dispositivo.sh), para que la prueba vea el nivel 0 (los primeros 60 s);
#        h4:   ESC-1 con 2 comensales y ESC-2;
#        h5:   ESC-1 con 2 comensales;
#   4. deja en /data/local/tmp/tabbie-tarjeta.datos las líneas clave=valor que la prueba lee, escritas con mv para
#      que no las lea a medias:
#        c4:   total=<el total, de lo que imprime cobro-otra-tablet> y createdAt=<la hora en que el simulador
#              unió al primer comensal, que es cuando la réplica crea la sesión>;
#        c5h3: confirmedAt=<la hora en que el simulador confirmó el pedido de ESC-2>.
#      Las horas son las del registro del simulador, que corre en la misma VM que la réplica: la prueba las compara
#      con su reloj con 1 min (ocupación) y 2 s (píldora) de tolerancia;
#   5. corre el método con pruebas-en-dispositivo.sh (que instala con Gradle y pasa la cuenta a `am instrument`
#      sin mostrarla) y, mientras corre, hace de "la máquina" del protocolo de la prueba:
#        - captura: la prueba crea tabbie-tarjeta.captura.<nombre>.listo; la máquina saca la captura a
#          docs/evidencias/tk-10/capturas/<nombre>-<1280|1920>.png, borra el .listo y crea
#          tabbie-tarjeta.captura.<nombre>.hecho;
#        - h4: la prueba crea tabbie-tarjeta.h4.listo, con la píldora a la vista; la máquina toma la hora del
#          dispositivo (ms), corre cobro-otra-tablet --dejar-saldo 0 en la mesa 1 y crea tabbie-tarjeta.h4.hecho
#          con hora=<ms>;
#   6. guarda la evidencia en docs/evidencias/tk-10/<paso>[-1920].txt: la salida del método, el registro de
#      diagnóstico (etiqueta TabbieDiag) y los tiempos que midió la prueba (etiqueta TabbiePrueba). Nunca Logcat
#      entero, y toda la evidencia pasa por el filtro de emails y JWT. En h5 el registro de diagnóstico no se copia:
#      el script busca en él "@", "invitado." y los tokens de mentira, y anota cuántas líneas los tienen (DP-96).
# Al empezar y al terminar borra /data/local/tmp/tabbie-tarjeta.*, y la réplica queda siempre reanudada.
#
# Uso, desde cualquier carpeta:
#   bash android/scripts/tarjeta-en-dispositivo.sh                 # los cuatro métodos, a 1280×800
#   bash android/scripts/tarjeta-en-dispositivo.sh c4 h5           # solo esos pasos: c4, c5h3, h4, h5
#   bash android/scripts/tarjeta-en-dispositivo.sh --1920 c5h3     # a 1920×1200 (wm size y wm density 240); al
#                                                                  # terminar, los vuelve a su valor
# c5h3 dura unos 3 min 10 s: pasa por los cuatro niveles, a los 60, 120 y 180 s del confirmedAt.
#
# Sale con 0 si pasan todos los métodos pedidos, con 1 si alguno falla, y con 2 si faltó algo para correrlos o no
# se pudo preparar. No lee los archivos de entorno: solo se los pasa a docker compose.
set -uo pipefail
export MSYS_NO_PATHCONV=1

PERFIL=replica/entornos/local.env
APP=com.tabbie.waiter
CLASE=com.tabbie.waiter.ordenes.TarjetaDispositivoTest
BASE=/data/local/tmp/tabbie-tarjeta
DATOS=$BASE.datos
REPLICA=tabbie-waiter-replica-1
EVIDENCIAS=docs/evidencias/tk-10
CAPTURAS=$EVIDENCIAS/capturas
REGISTROS=simulator/registros
TOPE_POR_METODO=420 # s: lo más que se espera a un método, con su preparación y su instalación.
MESA=1

# Los productos de los datos iniciales, por id: la Provoleta ($ 4.500) es la de las maquetas.
PROVOLETA=1

cd "$(dirname "$0")/../.." || exit 2
# shellcheck source=cuenta-de-prueba.sh
. android/scripts/cuenta-de-prueba.sh
ESTE_SCRIPT="$(pwd)/android/scripts/tarjeta-en-dispositivo.sh"

tamano=1280
antes_de_correr=0
pasos=()
for argumento in "$@"; do
  case "$argumento" in
    --1920) tamano=1920 ;;
    # Uso interno: lo corre pruebas-en-dispositivo.sh (ANTES_DE_CORRER) justo antes de las pruebas.
    --antes-de-correr) antes_de_correr=1 ;;
    *) pasos+=("$argumento") ;;
  esac
done

PASOS_TODOS=(c4 c5h3 h4 h5)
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
    c4) echo HU_02_c4_laMesa1MuestraDosComensalesLoPagadoLaAyudaYLaOcupacion ;;
    c5h3) echo HU_02_c5_h3_enIngresadasLaMesa1PasaPorLosCuatroNivelesDesdeSuConfirmedAt ;;
    h4) echo HU_02_h4_alSaldarDesdeOtraTabletLaPildoraDesapareceEn30sYLaOcupacionSigue ;;
    h5) echo HU_02_h5_ningunEmailNiTokenEnOrdenesNiEnPagos ;;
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

# escribir_archivo <ruta> <printf con \n> [argumentos del printf…]: escribe en un temporal y lo mueve en el mismo
# `adb shell`, así la prueba nunca ve el archivo a medias.
escribir_archivo() {
  local ruta=$1 formato=$2
  shift 2
  adb shell "printf '$formato' $* > $ruta.tmp && mv $ruta.tmp $ruta" </dev/null >/dev/null 2>&1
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
  # En el modo interno (antes de correr) no se toca nada del turno: lo limpia el script que lo lanzó.
  [ "$antes_de_correr" -eq 0 ] || {
    rm -f "$registro" "$salida"
    return
  }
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

# del_registro <archivo> <campo>: el primer valor del campo en el registro del simulador (JSON Lines). Los ids y
# las horas salen de acá y nunca de la app.
#   guestId:    el primer comensal;
#   hora-union: la hora de la primera unión a la mesa, cuando la réplica crea la sesión;
#   hora-confirmacion: la hora de la primera confirmación de un pedido.
del_registro() {
  case "$2" in
    guestId) grep -o '"guestId":"[^"]*"' "$1" | head -n 1 | cut -d'"' -f4 ;;
    hora-union)
      grep -m 1 '"peticion":"POST /table-sessions/join' "$1" | grep -o '"hora":"[^"]*"' | cut -d'"' -f4
      ;;
    hora-confirmacion)
      grep -m 1 '"peticion":"PUT /orders/:id/confirm"' "$1" | grep -o '"hora":"[^"]*"' | cut -d'"' -f4
      ;;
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

guest=""

# registro_de <paso> <sufijo>: la ruta del registro del simulador, dentro del contenedor.
registro_de() { echo "/registros/tk10-$1-$2.jsonl"; }

# en_el_host <paso> <sufijo>: la misma ruta, en la carpeta montada.
en_el_host() { echo "$REGISTROS/tk10-$1-$2.jsonl"; }

# el_comensal <paso>: el primer comensal de ESC-1, del registro del simulador.
el_comensal() {
  guest=$(del_registro "$(en_el_host "$1" esc1)" guestId)
  [ -n "$guest" ] || {
    echo "FALLA: el registro del simulador no trae el guestId." >&2
    return 1
  }
}

# esc_1 <paso>: ocupa la mesa 1 con dos comensales y toma el primero.
esc_1() {
  preparar "ESC-1 en la mesa $MESA con 2 comensales" \
    simulador esc-1 --mesa "$MESA" --comensales 2 --registro "$(registro_de "$1" esc1)" || return 1
  el_comensal "$1"
}

# esc_2 <paso>: confirma una Provoleta del primer comensal, sin sumar otro a la mesa.
esc_2() {
  preparar "ESC-2 en la mesa $MESA: Provoleta" \
    simulador esc-2 --mesa "$MESA" --invitado "$guest" --productos "$PROVOLETA" \
    --registro "$(registro_de "$1" esc2)"
}

preparar_datos() {
  local paso=$1 total creada
  rm -f "$REGISTROS/tk10-$paso"*.jsonl
  guest=""
  case "$paso" in
    c4)
      esc_1 "$paso" && esc_2 "$paso" || return 1
      preparar "ESC-4 en la mesa $MESA: pide ayuda" \
        simulador esc-4 --mesa "$MESA" --invitado "$guest" --registro "$(registro_de "$paso" esc4)" ||
        return 1
      preparar "Un cobro desde otra tablet: deja pagados \$ 2.000 en la mesa $MESA" \
        simulador cobro-otra-tablet --mesa "$MESA" --dejar-pagado 2000 \
        --registro "$(registro_de "$paso" cobro)" || return 1
      total=$(grep -o '"total":"[0-9.]*"' "$registro" | head -n 1 | cut -d'"' -f4)
      creada=$(del_registro "$(en_el_host "$paso" esc1)" hora-union)
      if [ -z "$total" ] || [ -z "$creada" ]; then
        echo "FALLA: no hay total (\"$total\") o createdAt (\"$creada\") para dejar en $DATOS." >&2
        return 1
      fi
      escribir_archivo "$DATOS" 'total=%s\ncreatedAt=%s\n' "$total" "$creada" || return 1
      ;;
    c5h3)
      # ESC-2 corre después, justo antes de `am instrument` (antes_de_correr_c5h3).
      esc_1 "$paso"
      ;;
    h4)
      esc_1 "$paso" && esc_2 "$paso"
      ;;
    h5)
      esc_1 "$paso"
      ;;
  esac
}

# Modo interno de c5h3, que corre pruebas-en-dispositivo.sh después de instalar y antes de `am instrument`: ESC-2 y
# el confirmedAt en $DATOS. Así el nivel 0 (los primeros 60 s) alcanza para iniciar sesión y mandar a cocina.
antes_de_correr_c5h3() {
  local paso=c5h3 confirmada
  el_comensal "$paso" || return 1
  esc_2 "$paso" || return 1
  confirmada=$(del_registro "$(en_el_host "$paso" esc2)" hora-confirmacion)
  [ -n "$confirmada" ] || {
    echo "FALLA: el registro del simulador no trae la hora de confirmación del pedido." >&2
    return 1
  }
  escribir_archivo "$DATOS" 'confirmedAt=%s\n' "$confirmada"
}

if [ "$antes_de_correr" -eq 1 ]; then
  antes_de_correr_c5h3
  exit $?
fi

# --- 4. La máquina, durante el método ----------------------------------------------------------

# Saca las capturas que pide la prueba, mientras la prueba corre: tabbie-tarjeta.captura.<nombre>.listo →
# capturas/<nombre>-<tamaño>.png y tabbie-tarjeta.captura.<nombre>.hecho.
capturas() {
  local pid=$1 pedidas ruta nombre
  while kill -0 "$pid" 2>/dev/null; do
    pedidas=$(adb shell "ls $BASE.captura.*.listo 2>/dev/null" </dev/null 2>/dev/null | tr -d '\r')
    for ruta in $pedidas; do
      nombre=${ruta#"$BASE.captura."}
      nombre=${nombre%.listo}
      if adb exec-out screencap -p >"$CAPTURAS/$nombre-$tamano.png" </dev/null 2>/dev/null &&
        [ -s "$CAPTURAS/$nombre-$tamano.png" ]; then
        echo "· Captura: $CAPTURAS/$nombre-$tamano.png"
        en_el_dispositivo "rm -f $ruta && touch $BASE.captura.$nombre.hecho" >/dev/null 2>&1
      fi
    done
    sleep 0.2
  done
}

# lo_de_la_maquina <paso> <pid de la prueba>: lo que la prueba le pide a la máquina. Si falla, no crea el archivo
# de respuesta, y la prueba falla diciendo que la máquina no avisó.
lo_de_la_maquina() {
  local paso=$1 pid=$2 antes_del_cobro
  case "$paso" in
    c4 | c5h3 | h5) return 0 ;;
    h4)
      esperar_archivo "$BASE.h4.listo" "$pid" || return 1
      echo "· La píldora está a la vista: cobro-otra-tablet deja saldada la mesa $MESA"
      antes_del_cobro=$(hora_del_dispositivo) || return 1
      simulador cobro-otra-tablet --mesa "$MESA" --dejar-saldo 0 \
        --registro "$(registro_de "$paso" saldo)" >"$registro" 2>&1 </dev/null || {
        tail -n 20 "$registro" >&2
        return 1
      }
      escribir_archivo "$BASE.h4.hecho" 'hora=%s\n' "$antes_del_cobro"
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
  if [ "$paso" = c5h3 ]; then
    ANTES_DE_CORRER="bash '$ESTE_SCRIPT' --antes-de-correr c5h3" \
      bash android/scripts/pruebas-en-dispositivo.sh local "$CLASE#$metodo" >"$salida" 2>&1 </dev/null &
  else
    bash android/scripts/pruebas-en-dispositivo.sh local "$CLASE#$metodo" >"$salida" 2>&1 </dev/null &
  fi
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

  # HU-02.h5: el registro de diagnóstico de la corrida no se copia (DP-96): se busca lo que no puede tener y se
  # anota cuántas líneas lo tienen.
  local diagnostico lineas con_datos=""
  diagnostico=$(adb logcat -d -v raw -s TabbieDiag:I </dev/null 2>/dev/null | tr -d '\r' |
    grep -v '^--------- beginning of')
  lineas=$(printf '%s\n' "$diagnostico" | grep -c .)
  if [ "$paso" = h5 ]; then
    con_datos=$(printf '%s\n' "$diagnostico" | grep -c -e '@' -e 'invitado\.' -e 'FALSO-NO-ES-MERCADOPAGO')
    if [ "$lineas" -eq 0 ] || [ "$con_datos" -ne 0 ]; then
      echo "FALLA: el registro de diagnóstico tiene $lineas líneas, $con_datos con @, invitado. o tokens." >&2
      resultado=1
    fi
  fi

  # La evidencia: la salida de este método (ya sin la contraseña), el registro de diagnóstico (menos en h5) y los
  # tiempos medidos. Todo pasa por el filtro de emails y JWT.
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
    if [ "$paso" = h5 ]; then
      echo "--- registro de diagnóstico (etiqueta TabbieDiag): no se copia (DP-96)"
      echo "líneas: $lineas"
      echo "líneas con @, invitado. o tokens de mentira: $con_datos"
    else
      echo "--- registro de diagnóstico (etiqueta TabbieDiag)"
      printf '%s\n' "$diagnostico"
    fi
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
