## 1. Tests en rojo

- [x] 1.1 Test de WS-c1 entero, en el dispositivo (conexión de eventos abierta y primera consulta de solicitudes y cobros), escrito antes que el código; se ve fallar
- [x] 1.2 Tests locales de WS-c2 con MockWebServer: el pedido entra por evento, el evento ilegible y las consultas que se cruzan; se ven fallar
- [x] 1.3 Tests locales de WS-c3 con MockWebServer: la solicitud entra y sale por evento, el evento ilegible sin datos en el registro y las consultas que se cruzan; se ven fallar
- [x] 1.4 Los tests de TK-04 que el plan cambia, y todos los nuevos congelados por su huella

## 2. Implementación, hasta el verde local

- [x] 2.1 La conexión de eventos sobre el mismo cliente, sin tope de espera (D1), y la lectura de los tres eventos; sus tests pasan
- [x] 2.2 El Salón con estado, la consulta periódica de T05 y la regla de las consultas que se cruzan (D2, D3, D4); sus tests pasan
- [x] 2.3 Cobros: T06, T07 de a una mesa y los eventos de solicitudes (D3, D5); sus tests pasan
- [x] 2.4 El arranque y el freno con la sesión (D2) y el registro de diagnóstico completo, sin nada de PA-6; sus tests pasan
- [x] 2.5 ktlint sin errores, ningún `!!`, la huella de los tests en OK

## 3. Medición en el emulador

- [x] 3.1 El script de la medición (D6), probado con registros de ejemplo, uno que cumple y otro que no
- [x] 3.2 Con el OK del humano, levantar la réplica con `local.env` (exige `down -v`); ESC-1 en las mesas 1 y 2; los tres relojes comparados
- [x] 3.3 WS-c1 pasa en el emulador; su registro y su captura, en `docs/evidencias/tk-05/`
- [x] 3.4 WS-c2: 20 de 20 en 2 s o menos y por evento; la tabla y los registros, en `docs/evidencias/tk-05/`
- [x] 3.5 WS-c3: 20 de 20 en 2 s o menos y por evento; la tabla y los registros, en `docs/evidencias/tk-05/`

## 4. Documentación y cierre

- [x] 4.1 RA-6 en `seguridad.md`, las DP nuevas en `docs/backlog/tickets/README.md` y los comandos en `android/CLAUDE.md`; ningún documento contradice el código
- [x] 4.2 `/opsx:verify` sin hallazgos críticos
