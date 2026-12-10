#!/usr/bin/env bash
# El E2E del flujo principal, desde cero: com.tabbie.waiter.e2e.FlujoPrincipalE2ETest (DP-107).
#
# ATENCIÓN: hace `docker compose down -v` con el perfil local. Borra la base de la réplica y la vuelve a cargar.
#
# Qué hace:
#   1. comprueba lo que necesita, antes de tocar nada;
#   2. recrea la base, espera a que esté cargada y corre ESC-2 en las mesas 4 (tres pedidos) y 5 (uno);
#   3. borra los datos de la app, para que no quede una sesión iniciada;
#   4. corre el test con pruebas-en-dispositivo.sh y guarda la captura del final, también si falla.
#
# Uso, desde cualquier carpeta: bash android/scripts/e2e.sh
#
# Sale con 0 si el test pasa, con 1 si falla, y con 2 si faltó algo para correrlo o no se pudo preparar.
# No lee los archivos de entorno: solo se los pasa a docker compose.
set -uo pipefail
export MSYS_NO_PATHCONV=1

PERFIL=replica/entornos/local.env
APP=com.tabbie.waiter
CLASE=com.tabbie.waiter.e2e.FlujoPrincipalE2ETest
CAPTURA_EN_EL_DISPOSITIVO=/data/local/tmp/e2e-flujo-principal.png # La escribe el test.
CARPETA=android/app/build/e2e

cd "$(dirname "$0")/../.." || exit 2
# shellcheck source=cuenta-de-prueba.sh
. android/scripts/cuenta-de-prueba.sh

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

# --- 2. La base, desde cero, con los pedidos de ESC-2 ------------------------------------------

registro=$(mktemp)
trap 'rm -f "$registro"' EXIT

# preparar <qué hace> <comando…>: la salida se muestra solo si falla.
preparar() {
  echo "· $1"
  shift
  if ! "$@" >"$registro" 2>&1 </dev/null; then
    tail -n 20 "$registro" >&2
    echo "FALLA: no se pudo preparar el E2E. El test no corrió." >&2
    exit 2
  fi
}

dc() { docker compose --env-file "$PERFIL" "$@"; }
# esc_2 <mesa> <id del producto>: un comensal entra a la mesa y confirma un pedido de ese producto.
esc_2() { dc --profile simulador run --rm -T simulador esc-2 --mesa "$1" --productos "$2"; }

preparar "Borra la base" dc down -v
preparar "Levanta la réplica y espera a que la base esté cargada" dc up -d --build --wait
preparar "Construye el simulador" dc --profile simulador build simulador
# Un pedido por producto: es lo que el test busca en la pantalla para reconocer cada uno.
preparar "ESC-2 en la mesa 4: Milanesa napolitana" esc_2 4 4
preparar "ESC-2 en la mesa 4: Pasta con salsa" esc_2 4 5
preparar "ESC-2 en la mesa 4: Provoleta" esc_2 4 1
preparar "ESC-2 en la mesa 5: Agua mineral" esc_2 5 6

# --- 3. La app, sin datos ----------------------------------------------------------------------

borrar_datos_de_la_app() {
  # Si no está instalada no hay nada que borrar: la instala pruebas-en-dispositivo.sh.
  adb shell pm list packages "$APP" | tr -d '\r' | grep -qx "package:$APP" || return 0
  adb shell pm clear "$APP" | grep -q Success
}
preparar "Borra los datos de la app" borrar_datos_de_la_app
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell rm -f "$CAPTURA_EN_EL_DISPOSITIVO"

# --- 4. El test y su captura -------------------------------------------------------------------

echo "· Corre el test"
echo
bash android/scripts/pruebas-en-dispositivo.sh local "$CLASE"
resultado=$?

# La saca el test antes de que se cierre la app; si no llegó (la app se cayó o no se instaló), se saca ahora.
mkdir -p "$CARPETA"
captura=$CARPETA/flujo-principal-$(date +%Y%m%d-%H%M%S).png
adb shell ls "$CAPTURA_EN_EL_DISPOSITIVO" >/dev/null 2>&1 || adb shell screencap -p "$CAPTURA_EN_EL_DISPOSITIVO"
adb exec-out cat "$CAPTURA_EN_EL_DISPOSITIVO" >"$captura"
echo
if [ -s "$captura" ]; then
  echo "Captura del final: $captura"
else
  rm -f "$captura"
  echo "No se pudo guardar la captura del final." >&2
fi

exit "$resultado"
