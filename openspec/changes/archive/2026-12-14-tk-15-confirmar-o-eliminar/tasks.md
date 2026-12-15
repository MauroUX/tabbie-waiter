## 1. Tests en rojo (primer tiempo)

- [x] 1.1 Tests de las acciones con MockWebServer (`ConfirmarPagoTest`, `EliminarSolicitudTest`): el T12 con su cuerpo exacto (HU-07.c2, D3), el T13 (HU-07.c3), la falla, la falta de respuesta y el corte con una sola petición y su aviso según la actualización (HU-07.h1, D6), el 404 de T13, la revisión previa sin la solicitud, cambiada, fallida y con un evento en curso (HU-07.h2, D2), y sin comensal sin ninguna petición (HU-07.h5, D4); se ven fallar
- [x] 1.2 Test del bloqueo por solicitud (`BloqueoPorSolicitudTest`): confirmar y eliminar lanzados a la vez sobre la misma solicitud, en los dos órdenes, con una sola petición, y sobre dos solicitudes distintas, con las dos (HU-07.h2, D1); y que "Mandar a cocina" sigue registrando `accion=mandar-a-cocina`; se ve fallar
- [x] 1.3 Test del ViewModel (`AccionesDePagosViewModelTest`): abrir el diálogo con la solicitud al tocar, no abrirlo sin comensal, cerrarlo sin peticiones, el diálogo que sigue si la solicitud desaparece, "Confirmando…" y el cierre al pasar a `Actualizando` (HU-07.c1, HU-07.h4, D5); se ve fallar
- [x] 1.4 Tests de pantalla con Compose UI test: el diálogo con sus pares y sus bordes de propina (HU-07.c1, HU-07.h4: "Volver", velo y "Atrás"), la tarjeta en cada estado de D7, el aviso dentro de la solicitud y al pie, sin diálogo al eliminar (HU-07.c3), y el reacomodo con sus bordes de 499 y 500 ms (D8), en archivos nuevos; se ven fallar
- [x] 1.5 Los `@Preview` de P-05, P-06, P-06b, P-07, P-08, P-08b, P-09, P-10, P-10b y P-11 a 960 × 600 dp y con `Referencia` a 1280 × 800 dp, y los de los estados nuevos de `TarjetaDeSolicitud` (D11); fallan por falta de referencia
- [x] 1.6 Test del simulador `simulator/test/confirmar-otra-tablet.test.ts`, con `test-writer` (HU-07.h2 en parte, D10); se ve fallar contra la réplica
- [x] 1.7 Rojo de compilación y rojo de cada test contra el esqueleto del contrato; todos congelados por su huella

## 2. Implementación, hasta el verde (primer tiempo)

- [x] 2.1 `Accion.nombre` y `nombresEnCurso` en `comun/acciones/`, sin cambiar `ClienteDeAcciones` (D1); 1.2 pasa y los tests de TK-12 siguen en verde
- [x] 2.2 `ApiTabbie` con T12 y T13, y `CuerpoDeConfirmacion` en `cobros/` (D3); los tests del cuerpo pasan
- [x] 2.3 `RepositorioDeCobros.revisarSolicitudes()` y las acciones `ConfirmarPago` y `EliminarSolicitud` en `cobros/` (D2, D4, D6); 1.1 pasa
- [x] 2.4 `AccionesDePagosViewModel`, `DialogoConfirmarPago`, los estados de `TarjetaDeSolicitud`, el aviso al pie y el reacomodo en `PantallaPagos` (D5, D7 a D9); 1.3 y 1.4 pasan
- [x] 2.5 Los textos en `strings_pagos.xml`, y los nuevos en la guía (6.3)
- [x] 2.6 `confirmar-otra-tablet` en el simulador, con `implementer` (D10); 1.6 pasa y la suite del simulador entera sigue en verde
- [x] 2.7 Toda la suite local en verde, menos las capturas nuevas; la huella en OK; ktlint, sin `!!`, `retryOnConnectionFailure` solo en `false`, sin `Level.HEADERS` ni `Level.BODY`

## 3. En el dispositivo (segundo tiempo, después del rebase sobre TK-10 mergeado, con turno)

- [x] 3.1 Rebase sobre `final-project-mc` con TK-10; "N comensales" en la cabecera de "Pagos" con lo que trae TK-10 (cierra esa parte de DP-191); la suite local sigue en verde
- [x] 3.2 `ConfirmarOEliminarDispositivoTest` y `scripts/confirmar-en-dispositivo.sh` (D11), y la exclusión en `pruebas-en-dispositivo.sh`; compila y se ve fallar donde corresponde
- [x] 3.3 Cada paso en verde (`c1-h4`, `c2`, `c3`, `h5`, `h2`, `h1-rechazo`), con una sola `accion enviada` por acción y la evidencia en `docs/evidencias/tk-15/`
- [x] 3.4 HU-07.h2 falla con la revisión previa quitada (comprobación a mano, sin commitear): lo pagado sube dos veces
- [x] 3.5 `bash android/scripts/e2e.sh` en verde sin cambiar el test, y las pruebas del dispositivo que ya existían siguen en verde
- [x] 3.6 Las capturas en el emulador a 1280×800 y a 1920×1200, al lado de su maqueta, con las diferencias declaradas (D11)

## 4. Documentación

- [x] 4.1 DP-205 a DP-214 en su sección de `docs/backlog/tickets/README.md`; el ticket TK-15 con la clave corregida (D1)
- [x] 4.2 `android/CLAUDE.md` (el script nuevo y la fila de pruebas), `AGENTS.md` y `docs/architecture/infraestructura.md` (el escenario nuevo), y lo que nombre DP-190 como pendiente

## 5. Revisión adversarial del PR #36 (hallazgos 1 y 2)

- [x] 5.1 La spec de HU-07.h1 y h2, D2 y D6, y DP-206 y DP-211: la actualización y la revisión deciden con lo que trajo su T06, corregido por los eventos que llegaron mientras estaba en curso
- [x] 5.2 Tests en rojo en `EventosDuranteLaT06Test.kt` y el control de `RevisarSolicitudesTest.kt`, congelados por su huella
- [x] 5.3 `RepositorioDeCobros` anota los cambios de los eventos por T06 en curso, hasta el verde de la suite entera
