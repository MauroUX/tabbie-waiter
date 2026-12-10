#!/usr/bin/env bash
# Tests de .claude/hooks/color-con-nombre.sh.
#
# Le pasa al hook el JSON que manda Claude Code después de un Write o un Edit,
# con rutas de un proyecto de mentira. Un caso pasa si el código de salida y la
# salida de error son los esperados: 2 con el aviso, o 0 y en silencio.
#
# Uso: bash .claude/hooks/tests/color-con-nombre.test.sh
set -uo pipefail

HOOK="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/color-con-nombre.sh"
BASE=$(mktemp -d)
trap 'rm -rf "$BASE"' EXIT
total=0
fallos=0

P="$BASE/proyecto"
mkdir -p "$P/android"
APP="$P/android/app/src/main/java/com/tabbie/waiter"
PANTALLA="$APP/salon/Salon.kt"
TEMA="$APP/comun/ui/tema/Colores.kt"

# correr <herramienta> <archivo> <texto>
correr() {
  local campo=content
  [ "$1" = Edit ] && campo=new_string
  jq -n --arg t "$1" --arg f "$2" --arg c "$campo" --arg x "$3" \
    '{tool_name: $t, tool_input: {file_path: $f, ($c): $x}}' \
    | CLAUDE_PROJECT_DIR="$P" bash "$HOOK" >"$BASE/out" 2>"$BASE/err"
}

# caso <id> <descripción> <2|0> <herramienta> <archivo> <texto>
caso() {
  correr "$4" "$5" "$6"
  local rc=$? p=""
  [ "$rc" -eq "$3" ] || p+="; salió con $rc y no con $3"
  if [ "$3" -eq 2 ]; then
    grep -q "AVISO" "$BASE/err" || p+="; no avisa"
    grep -qi "color" "$BASE/err" || p+="; no nombra el color"
  else
    [ ! -s "$BASE/err" ] || p+="; escribió en stderr"
  fi
  total=$((total + 1))
  if [ -z "$p" ]; then
    printf 'OK     %-3s %s\n' "$1" "$2"
  else
    fallos=$((fallos + 1))
    printf 'FALLA  %-3s %s → %s\n' "$1" "$2" "${p#; }"
    sed 's/^/         stderr: /' "$BASE/err"
  fi
}

# Avisa: un color literal en un .kt de android/ fuera del tema.
caso A1 "Color(0xFF…) en una pantalla (Write)" 2 Write "$PANTALLA" 'val rojo = Color(0xFFDE1428)'
caso A2 "Color(0xFF…) en una pantalla (Edit)" 2 Edit "$PANTALLA" 'color = Color(0xFFDE1428),'
caso A3 "Color partido en dos líneas" 2 Write "$PANTALLA" $'val rojo = Color(\n    0xFFDE1428\n)'
caso A4 "Color.Red" 2 Edit "$PANTALLA" 'Text("Mesa 4", color = Color.Red)'
caso A5 "Color.White al final del texto" 2 Edit "$PANTALLA" 'color = Color.White'
caso A6 "Color(red = …)" 2 Write "$PANTALLA" 'Color(red = 222, green = 20, blue = 40)'
caso A7 "Color.hsl(…)" 2 Write "$PANTALLA" 'Color.hsl(354f, 0.83f, 0.47f)'
caso A8 "un hexadecimal como texto" 2 Write "$PANTALLA" 'parseColor("#DE1428")'
caso A9 "un componente de comun/ui/componentes/" 2 Write "$APP/comun/ui/componentes/Boton.kt" 'Color(0xFFDE1428)'
caso A10 "un @Preview de src/debug/" 2 Write "$P/android/app/src/debug/java/com/tabbie/waiter/Previews.kt" 'Color(0xFFDE1428)'

# No avisa.
caso B1 "Color(0xFF…) en el tema" 0 Write "$TEMA" 'val rojo600 = Color(0xFFDE1428)'
caso B2 "Color.Red en el tema" 0 Edit "$TEMA" 'Color.Red'
caso B3 "un color con nombre del tema en una pantalla" 0 Write "$PANTALLA" 'Text("Mesa 4", color = Colores.textoPendiente)'
caso B4 "Color.Transparent y Color.Unspecified" 0 Write "$PANTALLA" 'if (x) Color.Transparent else Color.Unspecified'
caso B5 "el import de Color" 0 Write "$PANTALLA" 'import androidx.compose.ui.graphics.Color'
caso B6 "Colores(…) y un color de otro nombre" 0 Write "$PANTALLA" 'MisColores.Red; Color.RedSuave'
caso B7 "un .md de android/" 0 Write "$P/android/CLAUDE.md" 'Color(0xFFDE1428)'
caso B8 "un .kt fuera de android/" 0 Write "$P/replica/Ajena.kt" 'Color(0xFFDE1428)'
caso B9 "un Edit que solo borra" 0 Edit "$PANTALLA" ''

if command -v cygpath >/dev/null 2>&1; then
  caso C1 "una ruta de Windows (C:\\…) de una pantalla" 2 Write "$(cygpath -w "$PANTALLA")" 'Color(0xFFDE1428)'
  caso C2 "una ruta de Windows (C:\\…) del tema" 0 Write "$(cygpath -w "$TEMA")" 'Color(0xFFDE1428)'
fi

echo
echo "$((total - fallos)) de $total casos pasan."
[ "$fallos" -eq 0 ]
