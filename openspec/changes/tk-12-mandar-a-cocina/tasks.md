## 1. Tests primero, en rojo (skill `app-feature`, `android-test-writer`)

- [x] 1.1 HU-04.c1: test de MockWebServer, en `salon/MandarACocinaTest.kt`: tres `PUT` en serie, uno por pedido, ninguno de la mesa 5, una sola actualización y el aviso al pie hasta los 6 s. Tiene que fallar.
- [x] 1.2 HU-04.h1: test con un 500 y otro sin respuesta, en `salon/MandarACocinaTest.kt`. Comprueba:
  - un solo `PUT` por pedido;
  - el aviso a los 10 s y no a los 9,999 s;
  - "Actualizando…" hasta que responde la T05;
  - el botón disponible recién después.

  Tiene que fallar.
- [x] 1.3 HU-04.h2: test con 200, 409 y 200, en `salon/MandarACocinaTest.kt`: el tercero sale igual, y el aviso dice "1 pedido…" y "2 pedidos…". Tiene que fallar.
- [x] 1.4 HU-04.h2 en el dispositivo: el método `h2` de `ordenes/MandarACocinaDispositivoTest.kt`, con el punto de espera de `src/debug/` (D8). Tiene que fallar.
- [x] 1.5 HU-04.h4: test con un `PUT` demorado y un pedido nuevo que llega en la T05 periódica, en `salon/MandarACocinaTest.kt`, más el pedido `confirmed` en la revisión que no se veía. Tiene que fallar.
- [x] 1.6 HU-04.h5: test del segundo toque, de dos `lanzar` seguidos y de la mesa 5 disponible, en `salon/MandarACocinaTest.kt` y `salon/PantallaOrdenesCocinaTest.kt`. Tiene que fallar.
- [x] 1.7 HU-04.h5 en el dispositivo: el método `h5` de `ordenes/MandarACocinaDispositivoTest.kt`. Tiene que fallar.
- [x] 1.8 Las reglas comunes, en `comun/acciones/ReglasDeAccionesTest.kt`:
  - el bloqueo por clave;
  - la revisión que no actúa;
  - el aviso que se quita al relanzar;
  - los 6 s del pie y el reemplazo;
  - los 4 s del éxito;
  - la excepción inesperada;
  - el corte al cambiar la sesión;
  - la acción que sigue y actualiza después de `ViewModelStore.clear()` (D2).

  Tienen que fallar.
- [x] 1.9 Los estados de la tarjeta y el aviso al pie con Compose UI test (`salon/PantallaOrdenesCocinaTest.kt`), y el componente `AvisoDeResultado` (`comun/ui/componentes/AvisoDeResultadoTest.kt`). Tienen que fallar.
- [x] 1.10 Los `@Preview` de D10 en `src/debug/`, y el punto de espera de depuración con su `@EntryPoint`.
- [x] 1.11 El script `android/scripts/cocina-en-dispositivo.sh`, la máquina de D9.
- [x] 1.12 Congelar los tests, los `@Preview`, el punto de espera de depuración y el script por su huella.

## 2. Reglas comunes de Acciones (`comun/acciones/`)

- [x] 2.1 `ClaveDeAccion`, `EstadoDeAccion`, `Texto`, `Aviso`, `Revision`, `TrasLosEnvios` y `Accion`.
- [x] 2.2 `ReglasDeAcciones`: el bloqueo, la revisión previa, el punto de espera, `ClienteDeAcciones.ejecutar`, el desenlace, los tiempos de los avisos y el corte al cambiar la sesión.
- [x] 2.3 `ModuloAcciones`: el alcance de la app, `ReglasDeAcciones` y `@BindsOptionalOf PuntoDeEsperaDePrueba`.

## 3. "Mandar a cocina" (`salon/`, `comun/red/`)

- [x] 3.1 T08 en `ApiTabbie`: `mandarACocina`, sin `@Body` y devolviendo `Unit`.
- [x] 3.2 `MandarACocina`:
  - la revisión previa con T05 (D4);
  - S = V ∩ `confirmed`;
  - un `enviar` por pedido, en serie;
  - el registro por pedido;
  - `trasLosEnvios` y el desenlace (D5).
- [x] 3.3 `MandarACocinaViewModel`.

## 4. El botón, los estados de la tarjeta y los avisos

- [x] 4.1 `AvisoEnTarjeta` y `AvisoAlPie` en `comun/ui/componentes/AvisoDeResultado.kt`, y el icono `ic_info`.
- [x] 4.2 El pie de `TarjetaDeOrdenes` en "Pendientes": el aviso de la mesa y "Mandar a cocina" con sus estados. El aviso al pie de `PantallaOrdenes`. `OrdenesConectada` con `MandarACocinaViewModel`.
- [x] 4.3 Los textos en `res/values/strings_ordenes.xml`.

## 5. Verde, capturas y cierre

- [x] 5.1 Los tests locales en verde, con la huella intacta.
- [x] 5.2 `bash android/scripts/e2e.sh` completo, sin cambiar el test, en el turno del emulador.
- [x] 5.3 `bash android/scripts/cocina-en-dispositivo.sh`: `h2` y `h5` en verde, con la evidencia en `docs/evidencias/tk-12/`.
- [x] 5.4 Las referencias nuevas, y las de TK-09 que cambian, grabadas con el OK del humano.
- [x] 5.5 Las capturas del emulador de D10, a 1280×800 y a 1920×1200.
- [x] 5.6 ktlint, sin `!!`, y las búsquedas de las reglas del cliente.
- [x] 5.7 La documentación:
  - DP-165 a DP-174 en `docs/backlog/tickets/README.md`;
  - `estructura.md` y `componentes.md`;
  - la guía, secciones 5.1 y 6.3;
  - `android/CLAUDE.md`;
  - TK-15 y TK-16;
  - DP-31 y DP-32 en `componentes.md`, según lo que se encontró (paso 7 del ticket).

## 6. Arreglos de la revisión adversarial (PR #32)

- [x] 6.1 Hallazgo 1: el aviso de la tarjeta no pasa a otro grupo en la misma mesa. Test en `salon/MandarACocinaFallosTest.kt`, primero en rojo.
- [x] 6.2 Hallazgo 2: un pedido repetido en la T05 de la revisión sale en un solo `PUT`. Tests unitario y de red en `salon/MandarACocinaFallosTest.kt`, primero en rojo.
- [x] 6.3 El E2E vuelve a correr después de los arreglos, con su evidencia en `docs/evidencias/tk-12/`.
