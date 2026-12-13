# TK-11 · Hecho cuando

Cada punto de la Definition of Done de TK-11 con su evidencia: la de [Para todos](../../backlog/definition-of-done.md#para-todos), la de [Frontend](../../backlog/definition-of-done.md#frontend-app) y la propia del [ticket](../../backlog/tickets/TK-11-inicio-de-sesion.md). Corrido el 2026-12-13, en el emulador `tablet-8-1280x800` (API 35) contra la réplica de `local.env`.

## Los criterios heredados

| Criterio | Prueba | Dónde | Resultado |
|---|---|---|---|
| HU-01.c1 | `RolYCanjeDeLaSesionTest`, `InicioDeSesionViewModelTest`, `PantallaInicioDeSesionTest`; en el dispositivo, `HU_01_c1_elMozoEntraPorLaPantallaYVeOrdenes` | [c1-h3.txt](c1-h3.txt) | Pasa |
| HU-01.c2 | `RolYCanjeDeLaSesionTest` (con el borde `Waiter`); en el dispositivo, `HU_01_c2_laCuentaQueNoEsDeMozoVeElMensajeYNuncaLaOperacion`, con la cuenta `waiterapp.usuario.r1` (rol `user`) | [c2-h5.txt](c2-h5.txt): `sesion rechazada motivo=no-es-mozo rol=user` | Pasa |
| HU-01.h1 | `RolYCanjeDeLaSesionTest`; en el dispositivo, `HU_01_h1_conUnaContrasenaIncorrectaSigueEnElInicioDeSesion` | [h1-h2.txt](h1-h2.txt): `motivo=credenciales-rechazadas` | Pasa |
| HU-01.h2 | `RolYCanjeDeLaSesionTest`; en el dispositivo, `HU_01_h2_sinRedAvisaQueNoHayConexion`, en modo avión | [h1-h2.txt](h1-h2.txt): `motivo=sin-conexion` | Pasa |
| HU-01.h3 | `RecuperacionDeLaSesionTest` (con el `exp` a un segundo de cada lado) y `RaizDeLaAppTest`; en el dispositivo, `HU_01_h3_…` después de `am force-stop`, un reinicio real | [c1-h3.txt](c1-h3.txt): `sesion recuperada origen=sesion-guardada` | Pasa |
| HU-01.h5 | `RolYCanjeDeLaSesionTest`; en el dispositivo, `HU_01_h5_…` después de `am force-stop` | [c2-h5.txt](c2-h5.txt) | Pasa |
| HU-01.h6 | `SoloSuRestauranteTest`; en el dispositivo, ESC-1 en el restaurante 1 y ESC-8 en las mesas 3 y 4 del restaurante 2 (DP-135), antes y después de reabrir | [h6.txt](h6.txt): `mesas actualizadas cantidad=1 sesiones=[1]` | Pasa |

## Para todos

| Punto | Evidencia |
|---|---|
| El change de OpenSpec, con un scenario por criterio heredado | `openspec/changes/archive/2026-12-13-tk-11-inicio-de-sesion/` (archivado), siete scenarios, sincronizados en `openspec/specs/sesion/spec.md`; `openspec validate --strict` válido |
| Cada test se escribió primero y falló | Contra el esqueleto: 80 de 518 en rojo, 71 con `NotImplementedError: TK-11`, 4 del campo sin el `testTag` en el editable y 9 capturas sin referencia; los de antes, en verde. Congelados por su huella (24 archivos) y `sha256sum -c` en OK después de implementar |
| La documentación que el cambio deja vieja, en el mismo PR | `android/CLAUDE.md`, `docs/architecture/componentes.md` y DP-175 a DP-184 en `docs/backlog/tickets/README.md` |
| El PR sale de una rama `mc` y lo revisa `adversarial-reviewer` | `mc/tk-11-inicio-de-sesion`; el informe, como comentario del PR |

## Frontend

| Punto | Evidencia |
|---|---|
| Estados de carga, de error y vacío | Carga: "leyendo" (solo el fondo, `RaizLeyendoSesion`) y "Entrando…" (I-03). Error: I-04, I-05, I-06 y el genérico (`InicioDeSesionError`). Vacío: el formulario inicial (I-01) |
| Sin conexión | El aviso va en el formulario (I-05): sin sesión no hay Monitor de conexión ni navegación principal |
| Ninguna acción se repite sola | `InicioDeSesionViewModelTest`, RNF-6: un segundo toque mientras envía no vuelve a llamar, y sin conexión no reintenta; `retryOnConnectionFailure` solo en `false` |
| La tablet en horizontal y en español | [capturas.md](capturas.md): I-01 a I-07 a 1280×800 y a 1920×1200, completas y sin desplazamiento horizontal; con el teclado abierto, el campo y "Entrar" a la vista (`RNF_10_…`) |
| ktlint, sin `!!` | `./gradlew spotlessCheck` sin errores; `grep -rn --include='*.kt' '!!' android/` vacío |

## Lo propio de TK-11

| Punto | Evidencia |
|---|---|
| Después de un rechazo, ni sesión de DataStore ni de Firebase | [c2-h5.txt](c2-h5.txt), con `run-as`: `files/datastore/sesion.cifrada: no existe` y `shared_prefs/: ningún archivo tiene la sesión de Firebase`; además, `FirebaseAuth.currentUser == null` en `HU_01_h5_…` |
| El JWT, el `restaurantId` y el rol no están en claro en el archivo (PA-3) | `HU_01_c1_…` lee `sesion.cifrada` y no encuentra ninguno, ni en claro ni en Base64; `AlmacenDeSesionTest` comprueba que el archivo es lo que devolvió el Cifrador; `CifradorDelKeystoreTest` (DP-176), en el dispositivo |
| El E2E sigue llegando al paso 2, sin cambiar el test | `bash android/scripts/e2e.sh`: cumple los pasos 1 y 2 y se frena en el 3, en "Mandar a cocina" de `mesa-4`, que llega con TK-12. La corrida de base sobre la rama sin cambios no se hizo: necesitaba copiar `google-services.json` a otra carpeta. El paso de base es el que da el ticket |

## Las demás pruebas en el dispositivo

`bash android/scripts/pruebas-en-dispositivo.sh local`, con ESC-1 en las mesas 1 y 2: pasaron 6 (WS-c1, SEG-c7 local y `CifradorDelKeystoreTest`) y se salteó SEG-c7 de demo, que se corrió aparte con `demo … -PurlBase=http://10.0.2.2:3000/` y pasó.

## Después de la revisión adversarial del PR #33

| Hallazgo | Evidencia |
|---|---|
| 1 y 2 · Firebase quedaba iniciado si fallaba después de `signIn`, si se cancelaba el canje, y nada lo cerraba al reabrir (DP-179) | `CierreDeFirebaseTest`: 4 tests, los 4 en rojo antes del arreglo (`cerrarSesion()` no se llamaba) y en verde después |
| 3 · Un error del Keystore que no es `GeneralSecurityException` cerraba la app al abrir (DP-182) | `ErroresDelKeystoreTest`: 3 tests con `ProviderException` e `IllegalStateException`, en rojo antes del arreglo (la excepción salía de `leer()`) y en verde después |
| La suite | `./gradlew testLocalDebugUnitTest spotlessCheck`: 525 tests en verde; la huella de los 26 archivos congelados, en OK |
