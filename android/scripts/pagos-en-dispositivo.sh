#!/usr/bin/env bash
# "Pagos" en el emulador, contra la réplica con Firebase (perfil local.env): HU-06.c1, c2 y h6 juntos, HU-06.h7,
# HU-06.h1 (5 repeticiones), HU-06.h3, HU-06.h4 por sus tres vías (cobro, cierre y vencimiento), HU-06.h5 (sin red) y
# los estados P-03 (vacío) y P-01 (carga), con com.tabbie.waiter.pagos.PagosDispositivoTest (DP-192, DP-193).
#
# ATENCIÓN: hace `docker compose down -v` con el perfil local, una vez por método. Borra la base de la réplica y la
# vuelve a cargar. En h4-vencimiento recrea solo la réplica con REDIS_EXPIRATION_TIME corto (por la variable del
# shell, sin tocar local.env) y, al terminar, la vuelve a recrear sin la variable.
#
# Qué hace, para cada método de la clase:
#   1. recrea la base y comprueba que la réplica corre;
#   2. borra los datos de la app, para que no quede una sesión iniciada;
#   3. prepara los datos del método con el simulador (los ids salen de su registro, `--registro`) y deja en
#      /data/local/tmp/tabbie-pagos.datos las líneas clave=valor que la prueba lee (solicitud, nombre, creada,
#      vencimiento), escritas con mv para que la prueba no las lea a medias;
#   4. corre el método con pruebas-en-dispositivo.sh (instala con Gradle y pasa la cuenta a `am instrument` sin
#      mostrarla) y, mientras corre, hace de "la máquina" del protocolo de la prueba:
#        - la prueba crea /data/local/tmp/tabbie-pagos.<paso>.listo; el script lo ve, hace lo suyo y crea
#          tabbie-pagos.<paso>.hecho con `hora=<ms del dispositivo, tomada justo antes de mandar>` y otras claves,
#          todo con mv;
#        - pasos: h1-1 a h1-5 (ESC-5 en la mesa 1, con los relojes comparados), h3 (eliminar-otra-tablet),
#          h4-cobro (cobro-otra-tablet que salda la mesa), h4-cierre (cerrar-otra-tablet), h5 (ESC-5 en la mesa 2
#          durante el modo avión; deja `solicitud=`) y carga (reanuda Redis);
#        - captura.<nombre>: saca la captura a 1280×800 y a 1920×1200 (wm size y wm density, con reset al final);
#   5. guarda la evidencia en docs/evidencias/tk-14/: la salida del método, los tiempos que midió la prueba (etiqueta
#      TabbiePrueba), el registro de diagnóstico (etiqueta TabbieDiag), las capturas en capturas/ y, en h1, la
#      tabla con la demora corregida por los relojes. Nunca Logcat entero, y todo pasa por el filtro de emails y JWT.
# Al empezar y al terminar borra /data/local/tmp/tabbie-pagos.*, y la réplica y Redis quedan siempre reanudados.
#
# HU-06.h1 (DP-113): antes y después de cada repetición se comparan los relojes del emulador, de la máquina y del
# contenedor; la hora de la petición sale del registro del simulador y la hora en que el ítem aparece en el árbol,
# de la prueba. demora + margen (con 50 ms del sondeo del árbol, en contra) tiene que dar ≤ 2000 ms en las 5.
#
# HU-06.h4 por vencimiento: la solicitud vence a los VENCIMIENTO_S segundos (60 por defecto). El design propone 20,
# pero la prueba lee sus datos antes de iniciar sesión, y entre crear la solicitud, instalar con Gradle e iniciar
# sesión pasan más de 20 s: la prueba no llegaría a verla. Se cambia con VENCIMIENTO_S=<s>.
#
# Uso, desde cualquier carpeta:
#   bash android/scripts/pagos-en-dispositivo.sh               # los diez métodos
#   bash android/scripts/pagos-en-dispositivo.sh h1 h5         # solo esos pasos
# Los pasos son: c1-c2-h6, h7, h1, h3, h4-cobro, h4-cierre, h4-vencimiento, h5, vacio, carga.
#
# Sale con 0 si pasan todos los métodos pedidos, con 1 si alguno falla, y con 2 si faltó algo para correrlos o no
# se pudo preparar. No lee los archivos de entorno: solo se los pasa a docker compose.
set -uo pipefail
export MSYS_NO_PATHCONV=1

PERFIL=replica/entornos/local.env
APP=com.tabbie.waiter
CLASE=com.tabbie.waiter.pagos.PagosDispositivoTest
BASE=/data/local/tmp/tabbie-pagos
REPLICA=tabbie-waiter-replica-1
REDIS=tabbie-waiter-redis-1
EVIDENCIAS=docs/evidencias/tk-14
REGISTROS=simulator/registros
TOPE_POR_METODO=600 # s: lo más que se espera a un método, con su preparación y su instalación.
VENCIMIENTO_S=${VENCIMIENTO_S:-60}
REPETICIONES_H1=5
SONDEO_DEL_ARBOL_MS=50
# Una variable del shell le ganaría al perfil: la de este script la pone solo donde corresponde.
unset REDIS_EXPIRATION_TIME

cd "$(dirname "$0")/../.." || exit 2
# shellcheck source=cuenta-de-prueba.sh
. android/scripts/cuenta-de-prueba.sh

PASOS_TODOS=(c1-c2-h6 h7 h1 h3 h4-cobro h4-cierre h4-vencimiento h5 vacio carga)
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
case "$VENCIMIENTO_S" in
  '' | *[!0-9]* | 0)
    echo "VENCIMIENTO_S tiene que ser un entero positivo." >&2
    exit 2
    ;;
esac

metodo_de() {
  case "$1" in
    c1-c2-h6) echo HU_06_c1_c2_h6_dosMesasLaSolicitudDe1500PorPosConSuNombreYNingunEmail ;;
    h7) echo HU_06_h7_laSolicitudDeEsc6DiceComensalSinIdentificar ;;
    h1) echo HU_06_h1_laSolicitudApareceEn2sOMenosYElIndicadorSube ;;
    h3) echo HU_06_h3_laSolicitudEliminadaEnOtraTabletDejaDeVerseEn30sOMenosYElIndicadorBaja ;;
    h4-cobro) echo HU_06_h4_cobro_laSolicitudDeLaMesaSaldadaDejaDeVerseEn30sOMenos ;;
    h4-cierre) echo HU_06_h4_cierre_laSolicitudDeLaMesaCerradaDejaDeVerseEn30sOMenos ;;
    h4-vencimiento) echo HU_06_h4_vencimiento_laSolicitudVencidaDejaDeVerseEn30sOMenos ;;
    h5) echo HU_06_h5_laSolicitudPedidaSinRedApareceEn5sOMenosAlVolver ;;
    vacio) echo pagosVacio_P03_sinMesasOcupadasDiceNoHayMesasOcupadas ;;
    carga) echo pagosCarga_P01_sinRespuestaDeT06QuedaEnCargaSinAviso ;;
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
command -v gawk >/dev/null 2>&1 || falta "gawk no está en el PATH (lo usa la tabla de HU-06.h1)."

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

# simulador <argumentos del escenario…>: una corrida del simulador contra la réplica que ya está levantada. Se
# construye una vez, al recrear la base, para que la máquina no pierda tiempo en cada corrida.
simulador() { dc --profile simulador run --rm --no-deps -T simulador "$@"; }

trabajo=$(mktemp -d)
registro="$trabajo/registro.txt"
salida="$trabajo/salida.txt"
mkdir -p "$REGISTROS" "$EVIDENCIAS/capturas"

en_el_dispositivo() { adb shell "$@" </dev/null; }

borrar_archivos_del_protocolo() { en_el_dispositivo "rm -f $BASE.*" >/dev/null 2>&1; }

crear_archivo() { en_el_dispositivo "touch $BASE.$1.$2" >/dev/null 2>&1; }

# escribir_en_el_dispositivo <ruta> <clave=valor…>: escribe las líneas en un temporal y lo mueve en el mismo
# `adb shell`, así la prueba nunca ve el archivo a medias. Los valores salen del simulador o del reloj: solo
# letras, números, espacios y . _ -
escribir_en_el_dispositivo() {
  local ruta=$1 lineas="" linea
  shift
  for linea in "$@"; do
    case "$linea" in
      *[!A-Za-z0-9\ ._=-]*) return 1 ;;
    esac
    lineas="$lineas '$linea'"
  done
  adb shell "printf '%s\\n' $lineas > $ruta.tmp && mv $ruta.tmp $ruta" </dev/null >/dev/null 2>&1
}

# avisar_hecho <paso> <clave=valor…>: crea $BASE.<paso>.hecho con esas líneas, de una vez.
avisar_hecho() {
  local paso=$1
  shift
  escribir_en_el_dispositivo "$BASE.$paso.hecho" "$@"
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
reanudar_redis() { docker unpause "$REDIS" >/dev/null 2>&1; }

# La réplica con el perfil tal cual, sin REDIS_EXPIRATION_TIME del shell.
replica_con_el_perfil() { dc up -d --no-deps --wait replica; }

# La réplica con el vencimiento corto de HU-06.h4: la variable del shell le gana a --env-file (DP-192).
replica_con_vencimiento_corto() {
  REDIS_EXPIRATION_TIME=$VENCIMIENTO_S docker compose --env-file "$PERFIL" up -d --no-deps --wait replica
}

replica_con_vencimiento=0
restaurar_la_replica() {
  [ "$replica_con_vencimiento" -eq 1 ] || return 0
  echo "· Vuelve a crear la réplica sin el vencimiento corto"
  replica_con_el_perfil >/dev/null 2>&1 && replica_con_vencimiento=0
}

limpiar() {
  reanudar_la_replica
  reanudar_redis
  en_el_dispositivo "cmd connectivity airplane-mode disable" >/dev/null 2>&1
  en_el_dispositivo "wm size reset; wm density reset" >/dev/null 2>&1
  borrar_archivos_del_protocolo
  restaurar_la_replica
  rm -rf "${trabajo:?}"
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
    requestId) grep -o '"requestId":"[^"]*"' "$1" | head -n 1 | cut -d'"' -f4 ;;
    hora) grep -F '"peticion":"POST /payments/in-person-request"' "$1" | head -n 1 |
      sed -E 's/.*"hora":"([^"]+)".*/\1/' ;;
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

borrar_registros_del_paso() {
  local previo
  for previo in "${REGISTROS:?}/${1:?}"*.jsonl; do
    [ -f "$previo" ] && rm -f "$previo"
  done
  return 0
}

# --- 3. Los datos de cada método ---------------------------------------------------------------

solicitud=""
guest=""
creada=""

# esc5 <mesa> <monto> <propina> <método> <archivo del registro>: una solicitud de cobro; deja sus ids en
# $solicitud y $guest.
esc5() {
  preparar "ESC-5 en la mesa $1: \$ $2 con \$ $3 de propina por $4" \
    simulador esc-5 --mesa "$1" --monto "$2" --propina "$3" --metodo "$4" --registro "/registros/$5" || return 1
  solicitud=$(del_registro "$REGISTROS/$5" requestId)
  guest=$(del_registro "$REGISTROS/$5" guestId)
  [ -n "$solicitud" ] && [ -n "$guest" ] || {
    echo "FALLA: el registro del simulador no trae el requestId o el guestId." >&2
    return 1
  }
}

mesas_1_y_2() {
  local r=$1
  preparar "ESC-1 en la mesa 1" simulador esc-1 --mesa 1 --registro "/registros/$r-mesa1.jsonl" &&
    preparar "ESC-1 en la mesa 2" simulador esc-1 --mesa 2 --registro "/registros/$r-mesa2.jsonl"
}

# Deja en $BASE.datos lo que la prueba lee: la solicitud, el nombre de su comensal y, si se pide, lo del vencimiento.
dejar_datos() {
  local lineas=("solicitud=$solicitud" "nombre=Invitado ${guest:0:8}")
  [ -z "$creada" ] || lineas+=("creada=$creada" "vencimiento=$VENCIMIENTO_S")
  escribir_en_el_dispositivo "$BASE.datos" "${lineas[@]}" || {
    echo "FALLA: no se pudo escribir $BASE.datos." >&2
    return 1
  }
}

preparar_datos() {
  local paso=$1 r="tk14-$1"
  borrar_registros_del_paso "$r"
  solicitud=""
  guest=""
  creada=""
  case "$paso" in
    c1-c2-h6)
      # Mesas 1 y 2; en la 1, un pedido, la solicitud de $ 1.500 + $ 150 por POS y un cobro de $ 500 de otra tablet.
      mesas_1_y_2 "$r" &&
        preparar "ESC-2 en la mesa 1: Provoleta" \
          simulador esc-2 --mesa 1 --productos 1 --registro "/registros/$r-esc2.jsonl" &&
        esc5 1 1500 150 POS "$r-esc5.jsonl" &&
        preparar "Cobro de otra tablet de \$ 500 en la mesa 1" \
          simulador cobro-otra-tablet --mesa 1 --monto 500 --registro "/registros/$r-cobro.jsonl" &&
        dejar_datos
      ;;
    h7)
      preparar "ESC-6 en la mesa 3: \$ 500 en efectivo, sin comensal identificado" \
        simulador esc-6 --mesa 3 --monto 500 --metodo Cash --registro "/registros/$r.jsonl" || return 1
      solicitud=$(del_registro "$REGISTROS/$r.jsonl" requestId)
      guest=$(del_registro "$REGISTROS/$r.jsonl" guestId)
      [ -n "$solicitud" ] || {
        echo "FALLA: el registro del simulador no trae el requestId." >&2
        return 1
      }
      dejar_datos
      ;;
    h1 | carga) mesas_1_y_2 "$r" ;;
    h5) mesas_1_y_2 "$r" && esc5 1 1500 150 POS "$r-esc5.jsonl" ;;
    h3)
      # Dos solicitudes: al eliminar la de la mesa 1, la insignia baja de 2 a 1.
      mesas_1_y_2 "$r" && esc5 2 1000 0 Cash "$r-esc5-mesa2.jsonl" && esc5 1 1500 150 POS "$r-esc5.jsonl" &&
        dejar_datos
      ;;
    h4-cobro)
      mesas_1_y_2 "$r" &&
        preparar "ESC-2 en la mesa 1: Provoleta" \
          simulador esc-2 --mesa 1 --productos 1 --registro "/registros/$r-esc2.jsonl" &&
        esc5 1 1500 150 POS "$r-esc5.jsonl" && dejar_datos
      ;;
    h4-cierre) mesas_1_y_2 "$r" && esc5 1 1500 150 POS "$r-esc5.jsonl" && dejar_datos ;;
    h4-vencimiento)
      replica_con_vencimiento=1
      preparar "Recrea solo la réplica con REDIS_EXPIRATION_TIME=$VENCIMIENTO_S" \
        replica_con_vencimiento_corto || return 1
      mesas_1_y_2 "$r" || return 1
      # La hora de la creación, del reloj del dispositivo, justo antes de mandar la solicitud.
      creada=$(hora_del_dispositivo) || {
        echo "FALLA: no se pudo tomar la hora del dispositivo." >&2
        return 1
      }
      esc5 1 1500 150 POS "$r-esc5.jsonl" && dejar_datos
      ;;
    vacio) ;;
  esac || return 1
  # P-01: con Redis en pausa T06 no responde y T05 sí. Se pausa antes de iniciar sesión, con las mesas ya ocupadas.
  if [ "$paso" = carga ]; then
    preparar "Pausa Redis hasta que la prueba termine de mirar" docker pause "$REDIS" || return 1
  fi
  # HU-06.h1: espera a la corrección del reloj de Docker Desktop antes de la primera repetición.
  if [ "$paso" = h1 ]; then
    esperar_correccion || echo "· No se pudo leer la hora del contenedor para esperar la corrección."
  fi
  return 0
}

# --- 4. Los relojes (DP-113) -------------------------------------------------------------------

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
# hasta 35 s: la prueba espera a la máquina 60 s. Si no hay ninguna, sigue: el reloj está quieto. Quién decide si una
# repetición vale es la tabla, con los relojes de antes y de después.
esperar_correccion() {
  local anterior="" actual antes hora limite=$((SECONDS + 35))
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

# --- 5. La máquina, durante el método ----------------------------------------------------------

h1_tsv="$trabajo/h1.tsv"

# capturar_pantalla <nombre>: a 1280×800 (el AVD) y a 1920×1200 (wm size y wm density 240, como DP-148), con reset al
# final. Después de cambiar el tamaño se espera a que la pantalla se redibuje.
capturar_pantalla() {
  local nombre=$1 carpeta="$EVIDENCIAS/capturas" a b
  a="$carpeta/$nombre-1280x800.png"
  b="$carpeta/$nombre-1920x1200.png"
  adb exec-out screencap -p >"$a" 2>/dev/null </dev/null
  adb shell wm size 1920x1200 </dev/null >/dev/null 2>&1
  adb shell wm density 240 </dev/null >/dev/null 2>&1
  sleep 3
  adb exec-out screencap -p >"$b" 2>/dev/null </dev/null
  adb shell wm size reset </dev/null >/dev/null 2>&1
  adb shell wm density reset </dev/null >/dev/null 2>&1
  sleep 3
  [ "$(wc -c <"$a")" -gt 1000 ] && [ "$(wc -c <"$b")" -gt 1000 ]
}

# paso_con_simulador <paso> <escenario y parámetros…>: toma la hora del dispositivo justo antes de mandar, corre el
# simulador y avisa con hora= (y, en h5, solicitud=).
paso_con_simulador() {
  local paso=$1 hora archivo="$REGISTROS/tk14-$1-maquina.jsonl" nueva
  shift
  rm -f "$archivo"
  hora=$(hora_del_dispositivo) || return 1
  simulador "$@" --registro "/registros/tk14-$paso-maquina.jsonl" >"$registro" 2>&1 || {
    tail -n 20 "$registro" >&2
    return 1
  }
  nueva=$(del_registro "$archivo" requestId)
  if [ "$paso" = h5 ] && [ -n "$nueva" ]; then
    avisar_hecho "$paso" "hora=$hora" "solicitud=$nueva"
  else
    avisar_hecho "$paso" "hora=$hora"
  fi
}

# repeticion_h1 <n>: ESC-5 en la mesa 1 con los relojes comparados antes y después.
repeticion_h1() {
  local n=$1 antes despues archivo="$REGISTROS/tk14-h1-$1.jsonl" id hora
  rm -f "$archivo"
  antes=$(relojes) || return 1
  simulador esc-5 --mesa 1 --monto 1500 --propina 150 --metodo POS --registro "/registros/tk14-h1-$n.jsonl" \
    >"$registro" 2>&1 || {
    tail -n 20 "$registro" >&2
    return 1
  }
  despues=$(relojes) || return 1
  id=$(del_registro "$archivo" requestId)
  hora=$(del_registro "$archivo" hora)
  [ -n "$id" ] && [ -n "$hora" ] || return 1
  printf '%s\t%s\t%s\t%s\t%s\n' "$n" "$id" "$hora" "$antes" "$despues" >>"$h1_tsv"
  # La corrección del reloj de la repetición que sigue va antes del aviso: la prueba pide la siguiente al instante.
  [ "$n" -ge "$REPETICIONES_H1" ] || esperar_correccion
  avisar_hecho "h1-$n" "hora=$(hora_del_dispositivo)"
}

# atender <nombre del archivo .listo, sin el prefijo>: lo que la prueba le pide a la máquina. Si falla, no crea el
# archivo de respuesta, y la prueba falla diciendo que la máquina no avisó.
atender() {
  local nombre=$1
  case "$nombre" in
    captura.*)
      echo "· La prueba pidió la captura ${nombre#captura.}"
      capturar_pantalla "${nombre#captura.}" && crear_archivo "$nombre" hecho
      ;;
    h1-*)
      echo "· La prueba pidió la repetición ${nombre#h1-} de HU-06.h1: ESC-5 en la mesa 1"
      repeticion_h1 "${nombre#h1-}"
      ;;
    h3)
      echo "· La prueba pidió eliminar la solicitud desde la otra tablet"
      paso_con_simulador h3 eliminar-otra-tablet --mesa 1 --solicitud "$solicitud"
      ;;
    h4-cobro)
      echo "· La prueba pidió el cobro de otra tablet que salda la mesa 1"
      paso_con_simulador h4-cobro cobro-otra-tablet --mesa 1 --dejar-saldo 0
      ;;
    h4-cierre)
      echo "· La prueba pidió cerrar la mesa 1 desde otra tablet"
      paso_con_simulador h4-cierre cerrar-otra-tablet --mesa 1
      ;;
    h5)
      echo "· La prueba cortó la red: ESC-5 pide un cobro en la mesa 2"
      paso_con_simulador h5 esc-5 --mesa 2 --monto 1000 --propina 100 --metodo Cash
      ;;
    carga)
      echo "· La prueba terminó de mirar P-01: reanuda Redis"
      reanudar_redis
      crear_archivo carga hecho
      ;;
    *) echo "· Pedido desconocido de la prueba: $nombre" >&2 ;;
  esac
}

# lo_de_la_maquina <pid de la prueba>: atiende cada pedido de la prueba, una vez, mientras la prueba corra.
lo_de_la_maquina() {
  local pid=$1 desde=$SECONDS atendidos=" " listos ruta nombre fallo=0
  while kill -0 "$pid" 2>/dev/null; do
    [ $((SECONDS - desde)) -lt "$TOPE_POR_METODO" ] || return 1
    listos=$(adb shell "ls $BASE.*.listo 2>/dev/null" </dev/null | tr -d '\r')
    for ruta in $listos; do
      nombre=${ruta#"$BASE."}
      nombre=${nombre%.listo}
      case "$atendidos" in *" $nombre "*) continue ;; esac
      atendidos="$atendidos$nombre "
      atender "$nombre" || {
        echo "FALLA: la máquina no pudo atender \"$nombre\"." >&2
        fallo=1
      }
    done
    sleep 0.2
  done
  return "$fallo"
}

# La tabla de HU-06.h1 (DP-113): la demora es (hora en que el ítem aparece − hora de la petición) − (diferencia del
# emulador − diferencia del contenedor), con los relojes de antes y de después, y cuenta la peor. El margen de la
# comparación y el del sondeo del árbol se suman en contra. Ninguna repetición se descarta ni se promedia.
tabla_h1() {
  local final="$trabajo/h1-final.tsv" n id resto visible
  : >"$final"
  while IFS=$'\t' read -r n id resto; do
    visible=$(adb logcat -d -v raw -s TabbiePrueba:I </dev/null 2>/dev/null | tr -d '\r' |
      grep -F "HU-06.h1 repeticion=$n " | sed -E 's/.*visible=([0-9]+).*/\1/' | head -n 1)
    case "$visible" in *[!0-9]*) visible="" ;; esac
    printf '%s\t%s\t%s\t%s\n' "$n" "$id" "$resto" "$visible" >>"$final"
  done <"$h1_tsv"
  TZ=UTC gawk -F'\t' -v tope=2000 -v sondeo="$SONDEO_DEL_ARBOL_MS" -v esperadas="$REPETICIONES_H1" '
    function milis(iso,   p, f) {
      if (!match(iso, /^([0-9]{4})-([0-9]{2})-([0-9]{2})T([0-9]{2}):([0-9]{2}):([0-9]{2})(\.[0-9]+)?Z$/, p)) return -1
      f = (p[7] == "") ? 0 : substr(p[7] "000", 2, 3) + 0
      return mktime(p[1] " " p[2] " " p[3] " " p[4] " " p[5] " " p[6]) * 1000 + f
    }
    function abs(x) { return x < 0 ? -x : x }
    function max(a, b) { return a > b ? a : b }
    BEGIN {
      print "| # | Solicitud | Petición (simulador) | Visible (dispositivo, ms) | Relojes (ms) | Demora (ms) | Margen (ms) | Demora + margen | Resultado |"
      print "|---|---|---|---|---|---|---|---|---|"
    }
    {
      total++
      motivo = ""
      antes = $4 - $6; margen_antes = $5 + $7
      despues = $8 - $10; margen_despues = $9 + $11
      if (NF != 12 || $12 == "") { motivo = "no se vio el ítem" }
      if (abs(antes - despues) > margen_antes + margen_despues + 50) motivo = motivo "; el reloj saltó"
      margen = max(margen_antes, margen_despues) + sondeo
      enviado = milis($3)
      if (enviado < 0) motivo = motivo "; hora ilegible"
      demora = $12 - enviado - antes
      if ($12 - enviado - despues > demora) demora = $12 - enviado - despues
      if ($12 != "" && demora + margen > tope) motivo = motivo "; pasa de " tope " ms"
      if ($12 != "" && demora + margen < 0) motivo = motivo "; apareció antes de salir: los relojes no sirven"
      sub(/^; /, "", motivo)
      if (motivo != "") malas++
      peor = max(peor, demora + margen)
      printf "| %s | %s | %s | %s | %d | %d | %d | %d | %s |\n", $1, $2, $3, $12, antes, demora, margen, demora + margen, (motivo == "" ? "Sí" : "NO: " motivo)
    }
    END {
      print ""
      falla = (total + 0 != esperadas + 0 || malas > 0)
      printf "- **HU-06.h1:** %d de %d cumplen; peor demora con su margen, %d ms. %s\n", total - malas, esperadas, peor + 0, (falla ? "**NO CUMPLE.**" : "Cumple.")
      exit falla ? 1 : 0
    }
  ' "$final"
}

# --- 6. Un método -------------------------------------------------------------------------------

resultados=()

correr_un_metodo() {
  local paso=$1 metodo
  metodo=$(metodo_de "$paso")
  local evidencia="$EVIDENCIAS/$paso.txt"
  echo
  echo "=== $paso · $metodo"

  reanudar_la_replica
  reanudar_redis
  borrar_archivos_del_protocolo
  : >"$h1_tsv"
  preparar "Recrea la base y levanta la réplica con $PERFIL" recrear_la_base || return 2
  preparar "Borra los datos de la app" borrar_datos_de_la_app || return 2
  adb shell input keyevent KEYCODE_WAKEUP </dev/null
  adb shell wm dismiss-keyguard </dev/null
  preparar_datos "$paso" || {
    reanudar_redis
    restaurar_la_replica
    return 2
  }
  adb logcat -c </dev/null >/dev/null 2>&1

  local inicio
  inicio=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  echo "· Corre el método"
  bash android/scripts/pruebas-en-dispositivo.sh local "$CLASE#$metodo" >"$salida" 2>&1 </dev/null &
  local pid=$!
  lo_de_la_maquina "$pid"
  local maquina=$?
  # La máquina que falló no deja esperando a la prueba: la prueba tiene sus topes, y se muestra lo que haya.
  wait "$pid"
  local resultado=$?
  reanudar_la_replica
  reanudar_redis
  en_el_dispositivo "cmd connectivity airplane-mode disable" >/dev/null 2>&1
  borrar_archivos_del_protocolo

  cat "$salida"
  [ "$maquina" -eq 0 ] || echo "FALLA: la máquina no pudo hacer lo que la prueba le pidió ($paso)." >&2
  [ "$maquina" -eq 0 ] || resultado=1

  # HU-06.h1: el veredicto de los 2 s lo da la tabla, con los relojes comparados.
  local tabla=""
  if [ "$paso" = h1 ]; then
    tabla=$(tabla_h1) || resultado=1
    printf '%s\n' "$tabla" | sed -E 's/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+/<email>/g' >"$EVIDENCIAS/h1-tiempos.md"
    printf '%s\n' "$tabla"
    echo "Tabla: $EVIDENCIAS/h1-tiempos.md"
  fi

  restaurar_la_replica

  # La evidencia: la salida de este método (ya sin la contraseña), los tiempos medidos y el registro de
  # diagnóstico. Todo pasa por el filtro de emails y JWT.
  {
    echo "método: $CLASE#$metodo"
    echo "inicio: $inicio"
    echo "fin: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo "resultado: $([ "$resultado" -eq 0 ] && echo pasó || echo falló)"
    [ "$paso" != h4-vencimiento ] || echo "vencimiento: ${VENCIMIENTO_S} s"
    echo
    echo "--- salida de la prueba"
    cat "$salida"
    [ -z "$tabla" ] || {
      echo
      echo "--- tabla de HU-06.h1"
      printf '%s\n' "$tabla"
    }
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
