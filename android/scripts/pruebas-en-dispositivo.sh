#!/usr/bin/env bash
# Pruebas en el dispositivo (androidTest/) sin que la contraseña de la cuenta de prueba pase por Gradle (DP-101).
#
# Gradle guarda los argumentos de instrumentación en su historial de ejecución (android/.gradle/…), así que la
# contraseña no se le pasa: Gradle solo instala la app y las pruebas, y este script corre `am instrument` con
# los argumentos `emailMozo` y `contrasenaMozo` (DP-93). La contraseña sale de CONTRASENA_MOZO1_R1 y nunca se
# muestra; en Windows, si la terminal no la ve, se toma de las variables de usuario.
#
# Sin clase corre todas las pruebas, menos las del paquete com.tabbie.waiter.e2e: el E2E necesita sus propios datos
# y lo corre android/scripts/e2e.sh (DP-107). Tampoco corre com.tabbie.waiter.medicion, que deja la app abierta para
# android/scripts/medir-eventos.sh (DP-113), ni com.tabbie.waiter.ordenes, que necesita la máquina al lado y lo
# corre android/scripts/ordenes-en-dispositivo.sh (DP-149), ni com.tabbie.waiter.sesion, que necesita sus datos y
# lo corre android/scripts/sesion-en-dispositivo.sh (DP-181). Tampoco corre
# com.tabbie.waiter.pagos, que también necesita la máquina al lado y lo corre android/scripts/pagos-en-dispositivo.sh
# (DP-193).
#
# Uso, desde la raíz del repo o desde android/:
#   bash android/scripts/pruebas-en-dispositivo.sh <local|demo|tabbie> [clase de prueba] [-- <argumentos de Gradle>]
# Ejemplos:
#   bash android/scripts/pruebas-en-dispositivo.sh local
#   bash android/scripts/pruebas-en-dispositivo.sh local com.tabbie.waiter.WsC1DispositivoTest
#   bash android/scripts/pruebas-en-dispositivo.sh demo com.tabbie.waiter.SegC7DispositivoTest -- -PurlBase=http://10.0.2.2:3000/
#
# ANTES_DE_CORRER=<comando> corre ese comando después de instalar y antes de las pruebas.
#
# Sale con 0 solo si la corrida terminó, no falló ninguna prueba y al menos una pasó de verdad. Una prueba que
# `assumeTrue` saltea no cuenta como que pasó: se lista con su motivo, y si se saltean todas la corrida falla.
set -uo pipefail
export MSYS_NO_PATHCONV=1

uso() {
  echo "Uso: $0 <local|demo|tabbie> [clase de prueba] [-- <argumentos de Gradle>]" >&2
  exit 2
}

variante=${1:-}
case "$variante" in
  local|demo|tabbie) shift ;;
  *) uso ;;
esac

clase=""
if [ $# -gt 0 ] && [ "$1" != "--" ]; then
  clase=$1
  shift
fi
gradle_args=()
if [ $# -gt 0 ]; then
  [ "$1" = "--" ] || uso
  shift
  gradle_args=("$@")
fi

cd "$(dirname "$0")/.." || exit 2
# shellcheck source=cuenta-de-prueba.sh
. scripts/cuenta-de-prueba.sh

contrasena=$(contrasena_de_prueba)
if [ -z "$contrasena" ]; then
  echo "Falta CONTRASENA_MOZO1_R1: cargá la contraseña de la cuenta de prueba como variable de entorno." >&2
  exit 2
fi
email=${EMAIL_MOZO1_R1:-waiterapp.mozo1.r1@example.com}
# La cuenta que no es de mozo (HU-01.c2 y HU-01.h5, DP-181): opcional; sin ella, esas pruebas se saltean o las
# corre sesion-en-dispositivo.sh, que la exige.
contrasena_usuario=$(contrasena_de_usuario)
email_usuario=${EMAIL_USUARIO_R1:-waiterapp.usuario.r1@example.com}

# Entre comillas simples para el shell del dispositivo.
comillas() {
  printf "'%s'" "$(printf '%s' "$1" | sed "s/'/'\\\\''/g")"
}

V=$(printf '%s' "${variante:0:1}" | tr '[:lower:]' '[:upper:]')${variante:1}
./gradlew --console=plain -q "install${V}Debug" "install${V}DebugAndroidTest" "${gradle_args[@]}" || exit 1

# La instalación de Gradle puede reiniciar la conexión de adb: se espera a que el dispositivo vuelva y termine
# de arrancar antes de correr las pruebas, o am instrument falla sin llegar a ellas.
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do
  sleep 1
done

# ANTES_DE_CORRER (opcional): un comando que corre justo antes de `am instrument`, con la app y las pruebas ya
# instaladas. Lo usa tarjeta-en-dispositivo.sh (HU-02.c5) para dejar los datos de la mesa con la hora más cerca de
# la prueba que la instalación de Gradle.
if [ -n "${ANTES_DE_CORRER:-}" ]; then
  bash -c "$ANTES_DE_CORRER" </dev/null || {
    echo "FALLA: el comando de ANTES_DE_CORRER terminó con error. No corrió la prueba." >&2
    exit 1
  }
fi

argumentos="-e emailMozo $(comillas "$email") -e contrasenaMozo $(comillas "$contrasena")"
if [ -n "$contrasena_usuario" ]; then
  argumentos="$argumentos -e emailUsuario $(comillas "$email_usuario") -e contrasenaUsuario $(comillas "$contrasena_usuario")"
fi
# CAPTURAS=1280 (o 1920): las pruebas de la sesión sacan las capturas de I-01 a I-07 (DP-184).
if [ -n "${CAPTURAS:-}" ]; then
  argumentos="$argumentos -e capturas $(comillas "$CAPTURAS")"
fi
if [ -n "$clase" ]; then
  argumentos="$argumentos -e class $(comillas "$clase")"
else
  argumentos="$argumentos -e notPackage com.tabbie.waiter.e2e,com.tabbie.waiter.medicion,com.tabbie.waiter.ordenes,com.tabbie.waiter.pagos,com.tabbie.waiter.sesion"
fi
# -r: un código por prueba, para distinguir la que pasó de la que se salteó. El resumen "OK (N tests)" cuenta las dos.
salida=$(adb shell "am instrument -w -r $argumentos com.tabbie.waiter.test/androidx.test.runner.AndroidJUnitRunner" 2>&1)
# La salida no repite los argumentos, pero el error de una prueba puede traer lo que dice un campo de la pantalla.
salida=${salida//"$contrasena"/<contraseña>}
[ -z "$contrasena_usuario" ] || salida=${salida//"$contrasena_usuario"/<contraseña>}
unset contrasena contrasena_usuario argumentos

printf '%s\n' "$salida" | tr -d '\r' | sed -E 's/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+/<email>/g' | awk '
  # Los códigos de -r: 1 empieza, 0 pasó, -1 y -2 falló, -3 ignorada, -4 salteada por assumeTrue.
  function terminar_prueba(codigo,   nombre, motivo, lineas, n, i) {
    nombre = dato["class"] "#" dato["test"]
    sub(/^com\.tabbie\.waiter\./, "", nombre)
    n = split(dato["stack"], lineas, "\n")
    if (codigo == 0) {
      pasaron++
      print "PASÓ      " nombre
    } else if (codigo == -3 || codigo == -4) {
      salteadas++
      motivo = (n > 0) ? lineas[1] : "@Ignore"
      sub(/^[A-Za-z.]*AssumptionViolatedException: /, "", motivo)
      print "SALTEADA  " nombre " · " motivo
    } else if (codigo == -1 || codigo == -2) {
      fallaron++
      print "FALLÓ     " nombre
      for (i = 1; i <= n; i++)
        if (lineas[i] !~ /^[ \t]+at / || lineas[i] ~ /at com\.tabbie\.waiter\./) print "          " lineas[i]
    }
  }
  /^INSTRUMENTATION_STATUS: / {
    resto = substr($0, length("INSTRUMENTATION_STATUS: ") + 1)
    clave = substr(resto, 1, index(resto, "=") - 1)
    dato[clave] = substr(resto, index(resto, "=") + 1)
    next
  }
  /^INSTRUMENTATION_STATUS_CODE: / { terminar_prueba($2 + 0); split("", dato); clave = ""; next }
  /^INSTRUMENTATION_RESULT: (shortMsg|longMsg)=/ { caida = 1 }
  /^INSTRUMENTATION_CODE: -1$/ { termino = 1 }
  /^OK \([0-9]+ tests?\)/ { ok = 1 }
  clave == "stack" { dato["stack"] = dato["stack"] "\n" $0; next }
  clave == "" { fuera[++m] = $0 }
  END {
    sin_verde = (!termino || caida || (!ok && !fallaron))
    if (sin_verde) for (i = 1; i <= m; i++) if (fuera[i] != "") print "          " fuera[i]
    printf "\nPasaron %d · se saltearon %d · fallaron %d\n", pasaron, salteadas, fallaron
    if (sin_verde) { print "FALLA: la corrida no terminó bien."; exit 1 }
    if (fallaron) { print "FALLA: hay pruebas que no pasan."; exit 1 }
    if (!pasaron && salteadas) { print "FALLA: se saltearon todas las pruebas, así que no se comprobó nada."; exit 1 }
    if (!pasaron) { print "FALLA: no corrió ninguna prueba."; exit 1 }
  }
'
