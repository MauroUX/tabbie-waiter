## 1. Tests primero (deben fallar antes de implementar)

- [x] 1.1 `replica/tests/contrato/t08-send-to-kitchen.test.ts`: los tres scenarios de T08
- [x] 1.2 `replica/tests/contrato/t09-cancel.test.ts`: los cuatro scenarios de T09
- [x] 1.3 `replica/tests/contrato/t11-add-payment.test.ts`: los seis scenarios de T11 (con O2)
- [x] 1.4 `replica/tests/contrato/t14-close.test.ts`: los tres scenarios de T14 (con C13)
- [x] 1.5 `replica/tests/contrato/request-help.test.ts`: los dos scenarios de `request-help`
- [x] 1.6 `replica/tests/seguridad/seg-c1.test.ts`, `seg-c3.test.ts` y `seg-c4.test.ts`, con la evidencia por `EVIDENCIA_DIR`
- [x] 1.7 `replica/tests/seguridad/evidencia-tk08.test.ts`: la evidencia solo tiene datos sintéticos
- [x] 1.8 `simulator/test/ordenes.test.ts`: HU-02.c4, ESC-4, HU-02.h4, HU-02.h8, HU-04.h2, la cancelación rechazada, los montos del cobro y las líneas del mozo
- [x] 1.9 `simulator/test/restaurante-2.test.ts`: HU-02.h7, HU-01.h6 y `--invitado`
- [x] 1.10 `simulator/test/linea-de-comandos-tk08.test.ts`: los argumentos inválidos de TK-08
- [x] 1.11 `simulator/test/cobro-local.test.ts`: el segundo mozo con Firebase (local, `PRUEBAS_LOCALES=1`)
- [x] 1.12 Correr las dos suites y ver cada test nuevo en rojo por lo que falta; los de TK-01 a TK-03 siguen en verde
- [x] 1.13 Congelar la huella de los tests (`sha256sum`)

## 2. Réplica

- [x] 2.1 `PaymentsService.borrarSolicitudesDeSesion` (DP-128)
- [x] 2.2 `TableSessionsService.saldarSiCorresponde`, en un solo lugar (DP-128)
- [x] 2.3 T08 en `OrdersController` y `OrdersService` (DP-125)
- [x] 2.4 T09 (DP-126)
- [x] 2.5 T11, con O2 (DP-127)
- [x] 2.6 T14, con O3 y C13 (DP-129)
- [x] 2.7 `request-help`, con O1 (DP-130)
- [x] 2.8 Regenerar `docs/api/openapi.yaml` y comprobar que no tiene diferencias con el generado

## 3. Simulador

- [x] 3.1 `--invitado` en ESC-2, ESC-4, ESC-5 y ESC-7 (DP-133)
- [x] 3.2 ESC-4 y ESC-7
- [x] 3.3 El segundo mozo: `JWT_OTRA_TABLET`, o Firebase y T01, sin secretos en la salida (DP-132)
- [x] 3.4 `cobro-otra-tablet`, con los tres montos (DP-134), y las líneas del mozo en el registro

## 4. Compose, evidencia y documentación

- [x] 4.1 `compose.yaml`:
  - `simulador`: `FIREBASE_WEB_API_KEY`, `JWT_OTRA_TABLET` y `cuentas.env` opcional;
  - `pruebas-simulador`: `PRUEBAS_LOCALES`, `FIREBASE_WEB_API_KEY` y `cuentas.env` opcional;
  - `pruebas`: `EVIDENCIA_DIR` y `docs/evidencias/` con escritura.
- [x] 4.2 Correr la suite con `EVIDENCIA_DIR` y guardar `docs/evidencias/tk-08/seg-c1.md`, `seg-c3.md` y `seg-c4.md`
- [x] 4.3 La corrida de punta a punta: ESC-1 con dos comensales, ESC-2 y ESC-4 con uno de ellos, un cobro de otra tablet y T05. Se guarda en `docs/evidencias/tk-08/punta-a-punta.md`
- [x] 4.4 Documentación:
  - `infraestructura.md` y `AGENTS.md`: los comandos nuevos;
  - `componentes.md`: ESC-8 y el cobro de otra tablet;
  - `seguridad.md`: la "Comprobación" de O1, O3 y O4, y el riesgo de T09;
  - `docs/backlog/tickets/README.md`: DP-125 a DP-137, y TK-13 depende de TK-08.

## 5. Cierre

- [x] 5.1 Las dos suites en verde sobre una base recién cargada, con la huella intacta
- [x] 5.2 `/opsx:verify`

## 6. Revisión adversarial (DP-138, DP-139)

- [x] 6.1 Tests: T11 contra el total y no contra el saldo; rechazos con el monto fuera de rango; cobros, envíos y cancelaciones a la vez sin 500; el título del saldo de $0,02. Rojo y huella
- [x] 6.2 T11: el tope contra el total y los montos en rango (DP-138)
- [x] 6.3 T08, T09 y T11 bloquean en el mismo orden, y un fallo de Redis después del commit no da 500 (DP-139)
- [x] 6.4 DP-127 corregido y DP-138 y DP-139 en `docs/backlog/tickets/README.md`; OpenAPI regenerado si cambia
- [x] 6.5 Las dos suites en verde sobre una base recién cargada
