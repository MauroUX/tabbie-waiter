# La cuenta de prueba de las pruebas en el dispositivo (DP-93). Se carga con `source`, no se corre.

# Escribe la contraseña del primer mozo del restaurante 1, o nada si no está cargada. Sale de CONTRASENA_MOZO1_R1;
# en Windows, si la terminal no la ve, de las variables de usuario. Es solo para guardarla en una variable: nunca
# se muestra.
contrasena_de_prueba() {
  if [ -n "${CONTRASENA_MOZO1_R1:-}" ]; then
    printf '%s' "$CONTRASENA_MOZO1_R1"
  elif command -v powershell.exe >/dev/null 2>&1; then
    powershell.exe -NoProfile -Command \
      "[Environment]::GetEnvironmentVariable('CONTRASENA_MOZO1_R1','User')" | tr -d '\r\n'
  fi
}
