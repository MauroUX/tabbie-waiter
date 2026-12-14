## 0. Antes de los tests

- [ ] 0.1 Con el turno del emulador y de la réplica: `bash android/scripts/e2e.sh` sobre la rama sin cambios, para anotar hasta qué paso llega antes de TK-11 (no se hizo: correrlo en otra carpeta pedía copiar `google-services.json`; se toma el paso 2 del ticket)
- [x] 0.2 `androidx.datastore:datastore` en el catálogo de versiones y en `app/build.gradle.kts`

## 1. Tests en rojo

- [x] 1.1 Tests de Sesión con MockWebServer y un Firebase y un almacén falsos: el rol `waiter` guarda y el que no lo es no (HU-01.c1, HU-01.c2, HU-01.h5, D4); el estado de la sesión nunca pasa por `ConSesion` en un rechazo; cada fallo después de Firebase lo cierra (D4); credenciales incorrectas y sin conexión, sin repetir (HU-01.h1, HU-01.h2); se ven fallar
- [x] 1.2 Tests de la recuperación: vigente, vencida a un segundo de cada lado del `exp`, ilegible, vacía, "leyendo" y la regla contra la lectura (HU-01.h3, D3); el restaurante de la sesión recuperada en T05 (HU-01.h6); se ven fallar
- [x] 1.3 Tests del almacén con un `Cifrador` falso y DataStore real en una carpeta temporal (D2); se ven fallar
- [x] 1.4 Tests del ViewModel del formulario, con los bordes de "Entrar" (D6), y de la pantalla y de `RaizDeLaApp` con Compose UI test (D5, D7); los de TK-04 de la pantalla y del ViewModel, reescritos con su motivo; se ven fallar
- [x] 1.5 Tests de `AvisoEnBloque` y del modificador del campo, en archivos nuevos; los `@Preview` de I-01 a I-06, del error genérico, de "leyendo" y del aviso; fallan por falta de referencia
- [x] 1.6 `SesionDispositivoTest`, `CifradorDelKeystoreTest`, la regla `SinSesionGuardada`, `AccesoALaSesionDePrueba` en `app/src/debug/` y los argumentos de la segunda cuenta en `Dispositivo.kt`; compilan
- [x] 1.7 `WsC1DispositivoTest`, `SegC7DispositivoTest` y `MantenerAbiertaTest` con la regla (D1)
- [x] 1.8 Los tests de antes que el cambio deja viejos (los constructores de `RepositorioDeSesion` y `SesionEnMemoria`), ajustados con su motivo
- [x] 1.9 Rojo de compilación y rojo de cada test contra el esqueleto del contrato; todos congelados por su huella

## 2. Implementación, hasta el verde

- [x] 2.1 `comun/almacenamiento/`: `Cifrador`, `CifradorDelKeystore`, `SerializadorDeSesion`, `AlmacenDeSesion` y su módulo de Hilt (D2); sus tests pasan
- [x] 2.2 Sesión: `EstadoDeSesion`, el rol, `recuperar()`, `descartar()`, `cerrarSesion()` de Firebase y el `Mutex` (D3, D4); sus tests pasan
- [x] 2.3 `CampoDeTexto` y `CampoDeContrasena` con el modificador del campo, y `AvisoEnBloque` (D5); sus tests pasan
- [x] 2.4 El ViewModel y la pantalla del inicio de sesión, y `strings_sesion.xml` (D6, D7); sus tests pasan
- [x] 2.5 `RaizDeLaApp`, `MainActivity`, `TabbieWaiterApp` y `adjustResize` (D3, D7); sus tests pasan
- [x] 2.6 Toda la suite local en verde, menos las capturas nuevas; la huella en OK; ktlint, sin `!!`, `retryOnConnectionFailure` solo en `false`, sin `Level.HEADERS` ni `Level.BODY`

## 3. En el dispositivo

- [x] 3.1 `android/scripts/sesion-en-dispositivo.sh` (D8, D9), la segunda cuenta en `cuenta-de-prueba.sh` y `pruebas-en-dispositivo.sh`, y la exclusión del paquete `sesion`
- [x] 3.2 HU-01.c1 (con PA-3), HU-01.c2, HU-01.h1, HU-01.h2, HU-01.h3, HU-01.h5 y HU-01.h6 en verde, con su evidencia en `docs/evidencias/tk-11/`
- [x] 3.3 `CifradorDelKeystoreTest`, WS-c1 y SEG-c7 (local y demo) en verde
- [x] 3.4 `bash android/scripts/e2e.sh` llega al mismo paso que en 0.1, sin cambiar el test

## 4. Capturas

- [x] 4.1 Las referencias de Roborazzi, al lado de su imagen de `docs/design/`, con el OK del humano
- [x] 4.2 I-01 a I-07 en el emulador, a 1280×800 y a 1920×1200, en `docs/evidencias/tk-11/capturas/`, con `capturas.md`

## 5. Documentación

- [x] 5.1 DP-175 a DP-184 en `docs/backlog/tickets/README.md`
- [x] 5.2 `android/CLAUDE.md`: el script nuevo, la segunda cuenta y la regla de D1
- [x] 5.3 `componentes.md` donde la navegación decide según la sesión
- [x] 5.4 `docs/evidencias/tk-11/hecho-cuando.md`: cada punto de la DoD con su evidencia

## 6. Revisión adversarial del PR #33

- [x] 6.1 Hallazgos 1 y 2 (DP-179): `CierreDeFirebaseTest` en rojo y congelado; Firebase se cierra en sus propios fallos, con el canje cancelado y al abrir sin sesión guardada
- [x] 6.2 Hallazgo 3 (DP-182): `ErroresDelKeystoreTest` en rojo y congelado; un error del Keystore que no es `GeneralSecurityException` deja la sesión ilegible, sin cerrar la app
- [x] 6.3 Toda la suite local en verde (525), la huella en OK y ktlint
