## 1. Tests primero (deben fallar antes de implementar)

- [x] 1.1 `replica/tests/contrato/t12-pay.test.ts`: los seis scenarios de T12 que no son de concurrencia (con O2 y C11)
- [x] 1.2 `replica/tests/contrato/t12-concurrencia.test.ts`: confirmaciones, cobros, envíos y cancelaciones a la vez sin 500
- [x] 1.3 `replica/tests/contrato/t13-delete-request.test.ts`: los tres scenarios de T13, con el evento
- [x] 1.4 `replica/tests/apoyo/evidencia.ts`: la carpeta y el change como parámetros (por defecto, los de TK-08) y `DELETE`
- [x] 1.5 `replica/tests/seguridad/seg-c2.test.ts`, con la evidencia por `EVIDENCIA_DIR` en `tk-13/`
- [x] 1.6 `replica/tests/seguridad/evidencia-tk08.test.ts`: suma `tk-13/seg-c2.md`, con su control positivo
- [x] 1.7 `simulator/test/pagos.test.ts`: HU-06.h4, HU-06.h7, HU-07.h5, HU-06.h3, la elección del objetivo y las líneas del registro
- [x] 1.8 `simulator/test/linea-de-comandos-tk13.test.ts`: los argumentos inválidos de TK-13
- [x] 1.9 `simulator/test/apoyo/orden-de-archivos.js`: `pagos.test.ts` después de `restaurante-2.test.ts`
- [x] 1.10 Correr las dos suites y ver cada test nuevo en rojo por lo que falta; los de TK-01 a TK-08 siguen en verde
- [x] 1.11 Congelar la huella de los tests (`sha256sum`)

## 2. Réplica

- [x] 2.1 `PaymentsService.borrarSolicitud` y `eliminarSolicitud`, con el evento (DP-159, DP-160)
- [x] 2.2 T13 en `PaymentsController`, J + R (DP-159)
- [x] 2.3 `EventoSolicitudEliminada` en el OpenAPI de `/sse/waiters` (DP-160)
- [x] 2.4 T12: cuerpo, validación compartida con T11, efecto, `prepaid` y la solicitud confirmada (DP-155, DP-157, DP-158)
- [x] 2.5 T12: C11 con commit y 400 (DP-156)
- [x] 2.6 Regenerar `docs/api/openapi.yaml` y comprobar que no tiene diferencias con el generado

## 3. Simulador

- [x] 3.1 `Envio` con `DELETE`, `PATCH` y `requestId`, y las peticiones nuevas (DP-162)
- [x] 3.2 ESC-6 sobre el código de ESC-5 (DP-161)
- [x] 3.3 `eliminar-otra-tablet`, con `--mesa` y `--solicitud` (DP-162)
- [x] 3.4 `cerrar-otra-tablet` (DP-162)

## 4. Evidencia y documentación

- [x] 4.1 Correr la suite con `EVIDENCIA_DIR` y guardar `docs/evidencias/tk-13/seg-c2.md`; descartar los cambios de `docs/evidencias/tk-08/`
- [x] 4.2 La corrida de punta a punta (design, D4), en `docs/evidencias/tk-13/punta-a-punta.md`
- [x] 4.3 Documentación:
  - `infraestructura.md` y `AGENTS.md`: los escenarios nuevos y sus comandos;
  - `componentes.md`: ESC-6 y lo que hace el segundo mozo;
  - `seguridad.md`: la "Comprobación" de O2 (RA-2);
  - `compose.yaml`: los comentarios de la evidencia y de los escenarios;
  - `docs/backlog/tickets/README.md`: DP-155 a DP-164, en "Decisiones tomadas en TK-13".

## 5. Cierre

- [x] 5.1 Las dos suites en verde sobre una base recién cargada, con la huella intacta
- [x] 5.2 `/opsx:verify`

## 6. Revisión adversarial del PR #31

- [x] 6.1 Hallazgo 1: un test de C11 por el total, visto en rojo con una mutación pasajera
- [x] 6.2 Hallazgo 2: las notas de quién es cada JWT en la evidencia de SEG-c2, y el control de `evidencia-tk08`
- [x] 6.3 Hallazgo 3: `eliminar-otra-tablet` sin `--restaurante`, y con `--solicitud` lee T06 antes (DP-162)
- [x] 6.4 Hallazgo 4: T12 rechaza un `userId` que no es número ni texto (DP-155, DP-156)
- [x] 6.5 Las dos suites en verde sobre una base recién cargada, con la huella nueva intacta, y el OpenAPI sin diferencias
