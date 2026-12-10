#!/usr/bin/env bash
# PostToolUse (Write y Edit) · color-con-nombre
#
# Avisa cuando lo que se acaba de escribir en un .kt de android/ trae un color
# literal. Los colores de la app tienen nombre (Colores.primario) y su valor
# se escribe una sola vez, en comun/ui/tema/, que queda exceptuado.
#
# Detecta:
#   - Color(0xFF…), Color(red = …), Color(12, 34, 56) y Color.hsl(…), .hsv(…)…
#   - los colores con nombre de Compose: Color.Red, Color.White…
#     (Color.Transparent y Color.Unspecified no: no son un color de la guía);
#   - "#RRGGBB" y "#AARRGGBB" como texto.
#
# AVISA, NO BLOQUEA. Corre después de escribir: el código 2 no deshace nada,
# solo le pone el aviso delante a quien escribió.
#
# Mira solo el texto nuevo (new_string de Edit, content de Write), no el
# archivo entero, para no avisar por lo que ya estaba.
#
# Lo que no ve: un Color importado con otro nombre, un color en un recurso XML
# y lo que se escribe fuera de Write y Edit. Un color en un comentario sí lo
# marca: es un aviso.
set -uo pipefail

HOOK="color-con-nombre"
entrada=$(cat)

if ! command -v jq >/dev/null 2>&1; then
  echo "El aviso de colores no corrió (.claude/hooks/$HOOK.sh): falta jq, así que no se puede saber qué se escribió. Instalá jq." >&2
  exit 2
fi

archivo=$(printf '%s' "$entrada" | jq -r '.tool_input.file_path // empty' 2>/dev/null)
case "$archivo" in
  *.kt) ;;
  *) exit 0 ;;
esac

root="${CLAUDE_PROJECT_DIR:-}"
[ -n "$root" ] || root=$(git rev-parse --show-toplevel 2>/dev/null) || root=$PWD

# Rutas comparables en Windows (C:\…, /c/…) y en Linux.
normalizar() {
  local p=$1
  if command -v cygpath >/dev/null 2>&1; then p=$(cygpath -m -- "$p"); fi
  p=${p//\\//}
  printf '%s' "${p,,}"
}
ruta=$(normalizar "$archivo")
case "$ruta" in
  "$(normalizar "$root/android")"/*/comun/ui/tema/*) exit 0 ;;
  "$(normalizar "$root/android")"/*) ;;
  *) exit 0 ;;
esac

texto=$(printf '%s' "$entrada" | jq -r '.tool_input.new_string // .tool_input.content // empty' 2>/dev/null)
[ -n "$texto" ] || exit 0

nombres='Black|DarkGray|Gray|LightGray|White|Red|Green|Blue|Yellow|Cyan|Magenta'
colores=$(printf '%s' "$texto" | tr '\n' ' ' | grep -Eo \
  "(^|[^[:alnum:]_])Color(\([[:space:]]*(0[xX][0-9a-fA-F_]+|red[[:space:]]*=|[0-9])[^)]*\)?|\.(hsl|hsv|rgb|oklab|lab)[[:space:]]*\(|\.($nombres)([^[:alnum:]_]|$))|\"#([0-9a-fA-F]{8}|[0-9a-fA-F]{6})\"" \
  | sed -E 's/^[^C"]*//; s/[[:space:]]+$//' | sort -u | head -5)
[ -n "$colores" ] || exit 0

{
  echo "AVISO de .claude/hooks/$HOOK.sh: hay un color literal en $archivo"
  printf '%s\n' "$colores" | sed 's/^/  - /'
  echo "Los colores de la app van por su nombre de rol (Colores.primario), y su valor está solo en comun/ui/tema/."
  echo "Usá el rol que corresponde (docs/design/sistema-de-diseno.md, sección 2.3). Si no hay uno, entra primero en la guía y en docs/design/tokens.css. Si es un caso legítimo, dejalo y decilo en el informe: esto avisa, no bloquea."
} >&2
exit 2
