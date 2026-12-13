## 0. Antes del ticket

- [x] 0.1 La sonda de las repeticiones de OkHttp, descartable: 307, 308 y 503 con `Retry-After: 0` repiten el `POST` (`docs/evidencias/tk-07/repeticiones-de-okhttp.md`)

## 1. Tests en rojo

- [x] 1.1 WS-c11 en la suite, con MockWebServer y T11 solo en la prueba, una vez con cada forma (retiene y se desconecta): una sola petición, el resultado, la T05 y la T06 entre T11 y el fin, y el registro sin PA-6; se ve fallar
- [x] 1.2 Los bordes del cliente de las acciones, con tiempo virtual: 9999 y 10000 ms; la actualización a la vez, 3999 y 4000 ms, y no 8000; el total, 13999 y 14000 ms; se ven fallar
- [x] 1.3 El contrato de la acción: cada excepción y su resultado, la actualización con cada resultado y cuando el bloque lanza, la cancelación sin actualizar, varias peticiones en serie con una actualización al final, `alActualizar` antes de actualizar, y el Monitor sin tocar; se ven fallar
- [x] 1.4 Los segundos envíos con MockWebServer: 301, 302, 303, 307, 308 y 503 con `Retry-After: 0` dan una sola petición y `Rechazada(codigo)`; los controles: 503 sin `Retry-After` y una consulta `GET` con 307, que sigue la redirección; se ven fallar
- [x] 1.5 `actualizarSolicitudes` de Cobros: datos, sin conexión, fallida, sin sesión, el tope de 4 s, el origen `accion` y un evento que llega en medio; se ve fallar
- [x] 1.6 Las reglas del cliente, leídas en las fuentes: un solo `OkHttpClient.Builder` y un solo `Retrofit.Builder` en `main`, ambos en `comun/red/ClienteHttp.kt`, ningún `retryOnConnectionFailure(true)`, ni `retry` ni `retryWhen`; pasa en verde: es control, no rojo
- [x] 1.7 Las repeticiones de WS-c11 en tiempo real (10 con cada forma, en paralelo), fuera de la CI; compila y falla contra el esqueleto
- [x] 1.8 Todos los tests nuevos, congelados por su huella

## 2. Implementación, hasta el verde de la suite

- [x] 2.1 La guardia de un solo envío en `ClienteHttp` (D1); pasa 1.4
- [x] 2.2 `ClienteDeAcciones`, `ResultadoDeAccion` y el registro (D2, D3, D4, D7); pasan 1.2 y 1.3
- [x] 2.3 `Origen.ACCION`, `actualizarSolicitudes` y `ActualizacionDeSalonYCobros`, con su módulo de Hilt (D5, D6); pasan 1.5 y 1.1
- [x] 2.4 Toda la suite en verde, ktlint sin errores, ningún `!!`, `retryOnConnectionFailure` solo en `false`, ningún `Level.HEADERS` ni `Level.BODY`, las tres variantes compiladas y la huella en OK

## 3. Repeticiones y "Hecho cuando" del skeleton

- [x] 3.1 WS-c11 en tiempo real: 20 de 20, con la tabla y los registros en `docs/evidencias/tk-07/`
- [x] 3.2 WS-c5, WS-c6, WS-c7 y WS-c9 otra vez, con las suites en tiempo real de TK-06, y sus registros en `docs/evidencias/tk-07/skeleton/`
- [x] 3.3 En el turno del emulador que da el humano, con el merge de TK-09 traído y la réplica del puerto 3000: WS-c1 con `WsC1DispositivoTest`, y WS-c2 y WS-c3 con `medir-eventos.sh`, con sus registros
- [x] 3.4 `docs/evidencias/tk-07/hecho-cuando.md`: los ocho criterios, cada uno con su corrida, y cada riesgo de la sección 6.1 con el test que lo despeja

## 4. Documentación y cierre

- [x] 4.1 DP-150 a DP-154 en su sección de `docs/backlog/tickets/README.md`; `componentes.md` (Cliente HTTP y Acciones), `walking-skeleton.md` (sección 8), `android/CLAUDE.md` y TK-12, TK-15 y TK-16 al día; ningún documento contradice el código
- [x] 4.2 `/opsx:verify` sin hallazgos críticos

## 5. Revisión adversarial del PR #30

- [x] 5.1 Tests nuevos de R1, R2, R3, R4, R6 y R8, uno por hallazgo y con sus controles; se ven fallar (R2, plantando un segundo cliente) y se congelan por su huella
- [x] 5.2 Los arreglos en `comun/` y lo mínimo de `cobros/`, sin `salon/` ni `sesion/`, hasta el verde de toda la suite (D9)
- [x] 5.3 `estructura.md` (R7) y DP-150, DP-151 y DP-153 al día
- [x] 5.4 WS-c11 y WS-c5 a WS-c9 otra vez en tiempo real, con los arreglos: 20 de 20, 10, 10, 10 y 3 de 3; la evidencia de `docs/evidencias/tk-07/` es de esa corrida
