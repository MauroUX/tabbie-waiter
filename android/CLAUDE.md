# App

- Se carga solo al trabajar en `android/`. Lo general está en `AGENTS.md`; acá va lo propio de la app.
- Los tickets de Frontend se hacen con la skill `app-feature`.

## Stack (0003)

- **Kotlin y Jetpack Compose,** con MVVM y flujo de datos unidireccional. El estado de cada pantalla vive en su ViewModel, en memoria (0005).
- **Hilt** conecta todos los componentes.
- **Retrofit y OkHttp** para HTTP, y **OkHttp SSE** para `/sse/waiters`, con el JWT en el encabezado (0006, 0008).
- **Firebase Authentication,** solo para iniciar sesión y canjear el ID token por el JWT (0004).
- **DataStore,** solo para la sesión y las marcas de "Atendido". La sesión va cifrada entera con AES-256-GCM y una clave del Android Keystore, en `files/datastore/sesion.cifrada` (`comun/almacenamiento/`, DP-176).
  - Nada más se guarda en la tablet: ni Room, ni archivos, ni caché HTTP en disco (0005, PA-3).
  - Por qué: las respuestas traen emails de comensales y tokens de MercadoPago (O4).

Los paquetes van por funcionalidad y, dentro de cada una, por capas: `sesion/`, `salon/`, `cobros/`, `impresora/` y `comun/` ([estructura.md](../docs/architecture/estructura.md), sección 1). Qué hace cada componente está en [componentes.md](../docs/architecture/componentes.md), sección 1.

## Reglas del código

- **`!!` prohibido,** también en los tests.
  - Un dato que el backend puede no mandar se maneja con `?.`, `?:` o un estado de error.
  - Por qué: un `!!` sobre un dato que no llegó cierra la app en medio del turno.
- **Un solo cliente HTTP,** el de `comun/red/`, para las consultas y las acciones (DP-27):
  - con `retryOnConnectionFailure(false)`;
  - sin reintentos propios: ni un interceptor que repita, ni `retry` en un `Flow`, ni un "volver a intentar" automático;
  - con una guardia que deja salir un solo envío de cada petición que no es `GET` ni `HEAD`: OkHttp vuelve a mandar un `POST` ante un 307, un 308 o un 503 con `Retry-After: 0`, y la guardia lo corta (DP-150);
  - las acciones pasan por `ClienteDeAcciones` (`comun/red/`), que termina cada petición como hecha, rechazada, sin respuesta o fallida y actualiza mesas y solicitudes antes de terminar (DP-151 a DP-153). Se declaran en Retrofit devolviendo `T`, no `Response<T>`;
  - una consulta que falla espera a la próxima consulta periódica, y una acción que falla vuelve al mozo (0007, RNF-6);
  - por qué: `/pay` y `/add-payment` no son idempotentes, y una acción repetida es un cobro duplicado (M-2).
- **Tiempos de espera (DP-26):** 4 s para las consultas y 10 s para las acciones. El corte lo marca el Monitor de conexión, a los 6,5 s sin respuesta del sondeo (DP-115).
- **Registros sin datos sensibles (PA-6):**
  - ni el registro de diagnóstico, ni Logcat, ni el de OkHttp llevan cuerpos de respuesta, el JWT, la URL del stream, el ID token, la contraseña, emails, nombres de comensales ni credenciales de cobro;
  - `HttpLoggingInterceptor`, si se usa, nunca en `HEADERS` ni en `BODY`.
- **Solo HTTPS fuera de la réplica local (PA-7):** la configuración de seguridad de red permite HTTP sin cifrar solo en la variante local, y solo hacia la máquina de desarrollo.
- **Solo `waiter`, en un restaurante (PA-1, PA-2):** el `restaurantId` de cada llamada sale de la sesión, nunca de una pantalla ni de una respuesta.
- **La hora entra como dato:** un `Clock` inyectado. Nada de `System.currentTimeMillis()` ni `Instant.now()` en el código que se prueba.
- **Textos de la interfaz** en español, en `res/values/`: `strings.xml` y, los de "Órdenes" desde TK-12, `strings_ordenes.xml`, con los de la tarjeta (TK-10), y los de "Pagos", `strings_pagos.xml`, con los de confirmar y eliminar (TK-15).

## De dónde sale una pieza de interfaz

1. **Primero, el tema y los componentes:** `comun/ui/tema/` y `comun/ui/componentes/`. Si a un componente le falta un estado, se agrega ahí, con su `@Preview`.
2. **Si no está, se crea** en `comun/ui/componentes/`, con un `@Preview` y una captura por estado, y se declara en el plan y en el informe. Ninguna pantalla define la suya.

- **Colores, siempre por nombre de rol** (`Colores.primario`): ni `Color(0xFF…)`, ni `Color.Red`, ni la escala.
  - Un color nuevo entra primero en la guía y en `docs/design/tokens.css`. `ColoresDeTokensTest` falla si no coinciden.
  - El hook `color-con-nombre` avisa si un `.kt` fuera del tema escribe un color literal.
- **Cada pantalla implementa las imágenes de su estado** en `docs/design/`, las del campo "Diseño" del ticket (DP-105). Lo que la imagen no muestra lo dice la [guía](../docs/design/sistema-de-diseno.md); lo que tampoco está ahí es un hueco para el humano.
- **Los `@Preview` van en `app/src/debug/`,** con el paquete de su pieza, dentro de `TabbieTheme`, uno por estado y con nombre único (DP-106). Los de una pantalla o un diálogo miden 960 × 600 dp. `CapturasTest` los encuentra solo.
- **Las referencias** están en `app/src/test/capturas/`, con el nombre del `@Preview`. Se graban cuando el humano las vio, nunca para poner en verde una captura que falla.

## Los estados de cada pantalla

Cada pantalla tiene, además del estado con datos, estos cuatro:

| Estado | Qué muestra |
|---|---|
| Carga | Que los datos están llegando, mientras no llegó la primera respuesta. |
| Error | Qué falló, en palabras del mozo, sin códigos ni cuerpos de respuesta, y cómo sigue. |
| Vacío | Un mensaje propio. Un salón sin mesas ocupadas es normal, no un error. |
| Sin conexión | El aviso del Monitor de conexión (`AvisoSinConexion`): aparece entre los 5 y los 7 s sin respuesta del sondeo, arriba y sobre cualquier otro estado, y se quita solo, en 5 s, cuando vuelve la comunicación (RNF-4, 0006, DP-115). Lo dibuja la navegación principal, a la derecha de la barra lateral, sobre cualquier pantalla de la operación: la pantalla no tiene su propio manejo de los cortes. |

- Sin datos y sin comunicación, la pantalla sigue en carga, con el aviso arriba; con datos, se conservan. "Volver a cargar" es solo del error (DP-121).
- El estado es un tipo sellado expuesto como `StateFlow`. El que cambia por un evento o por la consulta periódica vive en su repositorio, y el ViewModel solo lo lee (DP-109).
- La pantalla es una función sin estado, `(estado, acciones) -> UI`, que lo dibuja con un `when` exhaustivo. Así cada estado se prueba poniéndolo directo.

## Pruebas

| Qué | Dónde | Con qué |
|---|---|---|
| ViewModels, repositorios y reglas | `app/src/test/` | JUnit, MockK, Turbine y `kotlinx-coroutines-test`, con el tiempo virtual de `runTest` |
| Cliente HTTP, Eventos y Monitor de conexión | `app/src/test/` | MockWebServer: cuenta las peticiones (WS-c11) y corta o retiene las respuestas ([walking skeleton](../docs/architecture/walking-skeleton.md), sección 4) |
| Los cortes en tiempo real (WS-c5, WS-c6, WS-c7 y WS-c9, con sus repeticiones) | `app/src/test/`, paquete `tiemporeal` | MockWebServer con el reloj real, en paralelo. No corre en la CI: solo con `-PtiempoReal` (DP-122) |
| Pantallas | `app/src/test/` | Compose UI test sobre Robolectric, así la CI las corre sin emulador |
| Cómo se ve cada estado | `app/src/debug/` (el `@Preview`) y `app/src/test/capturas/` (la referencia) | Roborazzi sobre Robolectric, sin tolerancia: cualquier píxel distinto falla (DP-106) |
| Contra la réplica | `app/src/androidTest/` | En el emulador, con la réplica levantada (WS-c1, WS-c2, WS-c3) |
| "Órdenes" con la máquina al lado | `app/src/androidTest/`, paquete `ordenes` | `OrdenesDispositivoTest` (HU-02.h1, h6, h7 y h8), en el emulador: la máquina mueve el simulador y corta la réplica mientras la prueba mira la pantalla; la evidencia lleva los tiempos del aviso y de la vuelta (DP-145, DP-149) |
| El inicio de sesión, con reinicios de la app | `app/src/androidTest/`, paquete `sesion` | `SesionDispositivoTest` (HU-01.c1, c2, h1, h2, h3, h5 y h6), en el emulador: el script borra los datos de la app y la detiene entre métodos, para probar la sesión guardada con un reinicio real (DP-181) |
| "Mandar a cocina" con la máquina al lado | `app/src/androidTest/`, paquete `ordenes` | `MandarACocinaDispositivoTest` (HU-04.h2 con ESC-7, HU-04.h5 y las capturas de O-12 a O-16), en el emulador: la acción se frena entre la revisión previa y el primer envío con el punto de espera de la variante de depuración, y la máquina mueve el simulador o pausa la réplica (DP-172, DP-173) |
| La tarjeta de "Órdenes" y el cronómetro con la máquina al lado | `app/src/androidTest/`, paquete `ordenes` | `TarjetaDispositivoTest` (HU-02.c4, c5 con h3, h4 y h5, y las capturas de O-05, O-08, O-09 y O-10), en el emulador, con el mismo protocolo que "Órdenes": la máquina deja los datos con el simulador y mueve la mesa 1 mientras la prueba mira la pantalla; c5-h3 dura unos 3 min 10 s porque pasa por los cuatro niveles de demora (DP-149, DP-204) |
| "Pagos" con la máquina al lado | `app/src/androidTest/`, paquete `pagos` | `PagosDispositivoTest` (HU-06.c1, c2, h1, h3, h4, h5, h6 y h7, P-01 y P-03), en el emulador, con el mismo protocolo que "Órdenes": la máquina mueve el simulador, la réplica y la red mientras la prueba mira la pantalla (DP-149, DP-193) |
| "Confirmar pago" y "Eliminar" con la máquina al lado | `app/src/androidTest/`, paquete `pagos` | `ConfirmarOEliminarDispositivoTest` (HU-07.c1 con h4, c2, c3, h5, h2 y h1 con el rechazo de T12, y las capturas de P-05 a P-11), en el emulador, con el mismo protocolo: las acciones en curso se frenan con `EsperaArmable`, y en h2 la máquina confirma la solicitud con `confirmar-otra-tablet` mientras el diálogo está abierto (DP-214) |
| El flujo principal, de punta a punta | `app/src/androidTest/`, paquete `e2e` | `FlujoPrincipalE2ETest`, en el emulador. Está congelado: no se cambia sin el OK del humano (DP-107) |

- **Cada borde, un caso a cada lado.** Por ejemplo, con `yellowTicketSeconds` en 300, el cronómetro se prueba en 300 s (todavía en tiempo) y en 301 s (superó el umbral), porque "superó" es estrictamente mayor (DP-198).
- **Ningún secreto en el código de las pruebas.** La cuenta de prueba de `androidTest/` llega por argumentos de instrumentación, que salen de variables de entorno.

## La tablet

- **Horizontal y en español (RNF-10):** completa y sin desplazamiento horizontal en la referencia de 10,1" a 1920×1200 y en el mínimo de 8" a 1280×800.
- **Se verifica con una captura a 1280×800,** en horizontal. 1920×1200 es requisito, pero no lleva captura.
- **El emulador:**
  - está en `%LOCALAPPDATA%\Android\Sdk\emulator\emulator`, que no está en el `PATH` (`adb` sí);
  - el AVD es `tablet-8-1280x800`: 1280×800, densidad 213 y horizontal.
- **La captura va por Bash,** con `adb exec-out screencap -p > <archivo>.png`. En PowerShell 5.1, `>` reescribe la salida como texto y el PNG queda roto.
- Las pantallas del walking skeleton son sin diseño: RNF-10 aplica desde TK-09.

## ktlint

- El hook `ktlint-formato` formatea el `.kt` o `.kts` de `android/` que se escribe con Write o Edit, y solo ese.
- Lo que ktlint no arregla solo, el hook lo devuelve, y se corrige en el código.
- Lo que no pasa por Write o Edit (un script o una plantilla de Android Studio) se formatea a mano.

## Comandos

Desde `android/`, en Bash (`./gradlew`) o en PowerShell (`.\gradlew.bat`). No inventes otros.

| Para qué | Comando |
|---|---|
| Compilar las tres variantes | `./gradlew assembleLocalDebug assembleDemoDebug assembleTabbieDebug` |
| Tests locales, capturas incluidas | `./gradlew testLocalDebugUnitTest` |
| Las repeticiones de los cortes en tiempo real (unos 3 min); la tabla y los registros quedan en `app/build/evidencias/tk-06/` | `./gradlew testLocalDebugUnitTest -PtiempoReal --tests 'com.tabbie.waiter.tiemporeal.*'` |
| Los mismos tests, con la verificación de las capturas explícita (la CI) | `./gradlew verifyRoborazziLocalDebug` |
| Grabar las capturas de referencia, con el OK del humano | `./gradlew recordRoborazziLocalDebug --tests '*CapturasTest*'` |
| Ver qué cambió en una captura que falla | `app/build/outputs/roborazzi/<nombre>_compare.png` |
| ktlint: comprobar o formatear | `./gradlew spotlessCheck` o `./gradlew spotlessApply` |
| Levantar el emulador (en segundo plano) | `"$LOCALAPPDATA/Android/Sdk/emulator/emulator" -avd tablet-8-1280x800 -no-snapshot-save` |
| Esperar a que arranque | `adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 1; done'` |
| Instalar la variante local en el emulador | `./gradlew installLocalDebug` |
| Tests en el dispositivo, variante local (WS-c1 y SEG-c7 local), con la réplica de `local.env` y ESC-1 en las mesas 1 y 2 | `bash scripts/pruebas-en-dispositivo.sh local` |
| SEG-c7 de la demo, con la variante de demo apuntando por `http://` a la réplica local | `bash scripts/pruebas-en-dispositivo.sh demo com.tabbie.waiter.SegC7DispositivoTest -- -PurlBase=http://10.0.2.2:3000/` |
| Medir WS-c2 y WS-c3 (20 repeticiones de cada uno), con la réplica de `local.env`, ESC-1 en las mesas 1 y 2 y el emulador | `bash scripts/medir-eventos.sh` |
| Probar el cruce de los registros de la medición, sin emulador | `bash scripts/cruzar-eventos-prueba.sh` |
| Una sola clase en el dispositivo | `bash scripts/pruebas-en-dispositivo.sh local com.tabbie.waiter.WsC1DispositivoTest` |
| El E2E del flujo principal, desde cero (**hace `down -v`** y recrea la base con `local.env`) | `bash scripts/e2e.sh` |
| Las pruebas de "Órdenes" en el dispositivo, un método por vez con sus datos (**hace `down -v`** y recrea la base con `local.env`); la evidencia queda en `docs/evidencias/tk-09/` | `bash scripts/ordenes-en-dispositivo.sh` |
| Las pruebas del inicio de sesión en el dispositivo, un paso por vez (**hace `down -v`** y recrea la base con `local.env`, ESC-1 en el restaurante 1 y ESC-8 en el 2); la evidencia queda en `docs/evidencias/tk-11/` | `bash scripts/sesion-en-dispositivo.sh` (o con pasos: `c1-h3 h6 h1-h2 c2-h5 teclado`) |
| Las capturas de I-01 a I-07 en el emulador, a 1280×800 o a 1920×1200 (pone y restaura `wm size` y `wm density`) | `bash scripts/sesion-en-dispositivo.sh --capturas 1280` |
| Las pruebas de "Mandar a cocina" en el dispositivo, un método por vez con sus datos (**hace `down -v`** y recrea la base con `local.env`); con `--1920`, a 1920×1200. La evidencia y las capturas quedan en `docs/evidencias/tk-12/` | `bash scripts/cocina-en-dispositivo.sh [--1920] [h2 h5 o13 o14 o16]` |
| Las pruebas de la tarjeta de "Órdenes" en el dispositivo, un método por vez con sus datos (**hace `down -v`** y recrea la base con `local.env`); con `--1920`, a 1920×1200. La evidencia y las capturas quedan en `docs/evidencias/tk-10/` | `bash scripts/tarjeta-en-dispositivo.sh [--1920] [c4 c5h3 h4 h5]` |
| Las pruebas de "Pagos" en el dispositivo, un método por vez con sus datos (**hace `down -v`** y recrea la base con `local.env`); el vencimiento corto sale de `VENCIMIENTO_S` (60 por defecto, DP-192), y la evidencia queda en `docs/evidencias/tk-14/` | `bash scripts/pagos-en-dispositivo.sh` |
| Las pruebas de "Confirmar pago" y "Eliminar" en el dispositivo, un método por vez con sus datos (**hace `down -v`** y recrea la base con `local.env`); con `--1920`, a 1920×1200. La evidencia y las capturas quedan en `docs/evidencias/tk-15/` | `bash scripts/confirmar-en-dispositivo.sh [--1920] [c1-h4 c2 c3 h5 h2 h1-rechazo]` |
| Compilar `androidTest/` sin correrlo (la CI) | `./gradlew assembleLocalDebugAndroidTest` |
| Leer el registro de diagnóstico | `adb logcat -d -v raw -s TabbieDiag:I` |
| La captura (solo en Bash) | `adb exec-out screencap -p > <archivo>.png` |

- **Los tests en el dispositivo no se corren con `connected…AndroidTest`** (DP-101): Gradle guarda los argumentos de instrumentación en su historial (`android/.gradle/`), y la contraseña quedaría en texto claro. El script instala con Gradle y pasa la cuenta a `am instrument`.
- **Una corrida en el dispositivo está en verde** solo si terminó, ninguna prueba falló y al menos una pasó. Las que saltea `assumeTrue` no cuentan: el script las lista con su motivo, y si se saltean todas, falla. Por eso las de una sola variante se corren pidiendo su clase.
- **El E2E y las pruebas de "Órdenes", de la tarjeta, de "Mandar a cocina", de "Pagos", de "Confirmar pago" y del inicio de sesión** no entran en "todas las pruebas": necesitan sus datos, y `e2e.sh`, `ordenes-en-dispositivo.sh`, `tarjeta-en-dispositivo.sh`, `cocina-en-dispositivo.sh`, `pagos-en-dispositivo.sh`, `confirmar-en-dispositivo.sh` y `sesion-en-dispositivo.sh` los preparan.
- **Desde TK-11 la sesión queda guardada:** una prueba en el dispositivo que entra por la pantalla arranca con la regla `SinSesionGuardada` (en `order = 0`), que la descarta antes de abrir la app. `pruebas-en-dispositivo.sh` no borra los datos de la app; `e2e.sh`, `ordenes-en-dispositivo.sh`, `tarjeta-en-dispositivo.sh`, `cocina-en-dispositivo.sh`, `pagos-en-dispositivo.sh`, `confirmar-en-dispositivo.sh` y `sesion-en-dispositivo.sh` sí, con `pm clear` (DP-175). La captura del final queda en `app/build/e2e/`. Después, para las demás pruebas, hay que recrear la base.
- **La cuenta de prueba** sale de `CONTRASENA_MOZO1_R1` (obligatoria) y `EMAIL_MOZO1_R1` (opcional; por defecto, `waiterapp.mozo1.r1@example.com`) (DP-93). La carga el humano. Si es una variable de usuario de Windows que la terminal no ve, el script la toma de las variables de usuario sin mostrarla.
- **La cuenta que no es de mozo** (rol `user`, para HU-01.c2 y h5) sale de `CONTRASENA_USUARIO_R1` y `EMAIL_USUARIO_R1` (opcional; por defecto, `waiterapp.usuario.r1@example.com`), por el mismo camino (DP-181). Solo la exige el paso `c2-h5` de `sesion-en-dispositivo.sh`.
- **Antes de un script que usa Docker,** ni `COMPOSE_PROJECT_NAME` ni `PORT` en el entorno: Compose les da prioridad sobre `--env-file`, y la réplica se levanta en otro proyecto o en otro puerto. `sesion-en-dispositivo.sh` quita `COMPOSE_PROJECT_NAME`; `PORT` se quita a mano (`env -u PORT …`).
- **En una tablet física,** la variante local se compila con `-PurlBase=http://localhost:<puerto>/` y se usa con `adb reverse tcp:<puerto> tcp:<puerto>`: `10.0.2.2` es la máquina de desarrollo solo en el emulador (DP-98).
- **`google-services.json`** va en `app/` y no se versiona (DP-89). Sin él, la app compila y el inicio de sesión falla con `motivo=sin-configuracion-de-firebase`.
- **La URL de `demo`** es la réplica de Railway (`https://tabbie-waiter-production.up.railway.app/`); la de `tabbie` es un host `.invalid` hasta que exista (DP-90). `-PurlBase=…` reemplaza la URL de la variante que se compila.
- **Con `adb shell` en Git Bash,** `MSYS_NO_PATHCONV=1`: si no, `/sdcard/…` se convierte en una ruta de Windows.
- **Firebase escribe el email del mozo en Logcat,** con la etiqueta `FirebaseAuth` (DP-96): no se pega Logcat entero en un PR ni en un informe.
