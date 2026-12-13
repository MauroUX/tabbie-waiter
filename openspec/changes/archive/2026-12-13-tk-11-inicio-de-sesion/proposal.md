## Why

[TK-11](../../../docs/backlog/tickets/TK-11-inicio-de-sesion.md) (issue #12): hoy el inicio de sesión es la pantalla sin diseño de TK-04, acepta cualquier rol que devuelva T01 y guarda la sesión solo en memoria. Quien no es mozo llega a la operación, y al reabrir la app el mozo vuelve a escribir sus datos. TK-11 trae el inicio de sesión con diseño (I-01 a I-07), el control del rol sin dejar rastros (PA-1, RF-2) y la sesión guardada en DataStore cifrado con una clave del Android Keystore (PA-3, 0005). Se verifica sobre "Órdenes", que ya existe (DP-30).

## What Changes

- **Pantalla de inicio de sesión** (`sesion/`), que reemplaza la de TK-04: el logo y "Tabbie Mozo" a la izquierda, y a la derecha la tarjeta de 400 dp anclada a 48 dp del borde de arriba, con "Inicia sesión", los campos, "Entrar" y el aviso de error entre el subtítulo y los campos (I-01 a I-06, DS-18, DS-28). Con el teclado abierto, el campo con foco y "Entrar" siguen a la vista (I-07).
- **Control del rol:** si T01 devuelve un rol que no es `waiter`, la app cierra la sesión de Firebase, descarta el JWT, no guarda nada y muestra el mensaje de RF-2 con los campos vacíos (I-06). La sesión en memoria no llega a cambiar, así que la operación no se ve ni un instante.
- **Sin rastros ante cualquier fallo después de Firebase:** si el canje falla, también se cierra la sesión de Firebase (DP-179).
- **Sesión guardada** (`comun/almacenamiento/`): DataStore con el JWT, su `exp`, el `restaurantId` y el rol, cifrado entero con AES-256-GCM y una clave del Android Keystore, detrás de la interfaz `Cifrador` (DP-176).
- **Al abrir la app,** Sesión lee la sesión guardada: mientras lee no se ve ni el inicio de sesión ni la operación (DP-178); con una sesión vigente se ve "Órdenes"; con una vencida o ilegible, se descarta y se ve el inicio de sesión (DP-177, DP-182).
- **Navegación según la sesión** (raíz del paquete): leyendo, sin sesión o con sesión. Sin sesión se ve solo el inicio de sesión, y "Atrás" no lleva a ninguna pantalla de la operación.
- **Componentes:** `CampoDeTexto` y `CampoDeContrasena` reciben el modificador del campo editable, donde van `campo-email` y `campo-contrasena` (DoD de TK-11, DP-180); un componente nuevo para el aviso en bloque de la guía (sección 4.10), en su variante de error.
- **Pruebas en el dispositivo:** una clase nueva, `SesionDispositivoTest`, con su script `sesion-en-dispositivo.sh`, que reinicia la app de verdad entre pasos y comprueba desde la máquina que no quedó sesión de DataStore ni de Firebase (DP-179, DP-181). Las pruebas que inician sesión por la pantalla arrancan sin sesión guardada (DP-175).
- **Capturas** de I-01 a I-07 en el emulador, a 1280×800 y a 1920×1200 (DP-184).

## Capabilities

### New Capabilities

- `sesion`: el inicio de sesión, el control del rol y la sesión guardada, con los criterios HU-01.c1, HU-01.c2, HU-01.h1, HU-01.h2, HU-01.h3, HU-01.h5 y HU-01.h6.

### Modified Capabilities

Ninguna. WS-c1 y SEG-c7 suman la regla que arranca sin sesión guardada, pero sus scenarios no cambian.

## No alcance

- La renovación (HU-01.c3, HU-01.c4) y la sesión que vence durante un corte (HU-01.h4): van con la renovación, en la ampliación. Un JWT que vence con la app abierta sigue como hoy.
- Cerrar sesión (HU-09) y el mensaje de I-08.
- HU-01.h8, campos vacíos: descartado en la historia. "Entrar" deshabilitado con su porqué es diseño (DS-28), no ese criterio.
- SEG-c5 entero (lo que queda en la tablet): TK-11 cumple la parte de la sesión que le pide su DoD.
- `salon/` y `cobros/`: los cambian TK-12 y TK-14, que corren en paralelo.
- El E2E (`FlujoPrincipalE2ETest`) no cambia (DP-107).
- El contrato: se usan T19, T01 y T05 como ya se usaban.

## Impact

- **App:** `sesion/` (repositorio, ViewModel, pantalla, Firebase), `comun/almacenamiento/` (nueva), `MainActivity`, `TabbieWaiterApp`, una raíz de navegación según la sesión en la raíz del paquete, `comun/ui/componentes/` (campos y aviso en bloque), `res/values/strings_sesion.xml` (nuevo) y `strings.xml` (salen los textos del inicio de TK-04), `AndroidManifest.xml` (`adjustResize`).
- **Gradle:** `androidx.datastore:datastore`.
- **Pruebas:** tests locales nuevos de Sesión, del almacén, de la navegación, de la pantalla y de los componentes; los de TK-04 de la pantalla y del ViewModel del inicio de sesión se reescriben, porque el estado cambia de forma; `WsC1DispositivoTest`, `SegC7DispositivoTest` y `MantenerAbiertaTest` suman la regla de DP-175; clases nuevas en el dispositivo y su script; `pruebas-en-dispositivo.sh` borra los datos de la app antes de correr y excluye el paquete `sesion`.
- **Documentación:** DP-175 a DP-184 en `docs/backlog/tickets/README.md`; `android/CLAUDE.md` (el script nuevo y la cuenta que no es de mozo); `componentes.md` donde dice cómo se decide la navegación; la evidencia en `docs/evidencias/tk-11/`.
