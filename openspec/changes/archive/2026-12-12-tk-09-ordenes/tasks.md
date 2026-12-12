## 1. Tests en rojo

- [x] 1.1 Tests de Salón con MockWebServer y unitarios: la lectura de ítems, producto, categoría, opciones y total sin los campos de O4 (D1); la separación por pestaña y la regla de qué mesa va en cada una (HU-02.c3, HU-02.h1, HU-02.h2, D3); el orden estable de tarjetas, categorías, filas y opciones, con "Otros" al final (HU-02.c2, D2); el pedido cancelado que sale y el total que baja (HU-02.h8, D4); se ven fallar
- [x] 1.2 Tests de la pantalla "Órdenes" y de la navegación principal con Compose UI test: cada estado puesto directo, las pestañas con `selected`, "Pagos" provisoria, el aviso sobre cualquier estado y a la derecha de la barra (HU-02.c1, HU-02.c2, HU-02.c3, HU-02.h2, HU-02.h6, D5 a D7); se ven fallar
- [x] 1.3 Tests de los componentes nuevos de `comun/ui/componentes/` y sus `@Preview` (D8)
- [x] 1.4 Los `@Preview` de cada estado, a 960 × 600 dp y, para O-01 a O-07 y O-11, a 1280 × 800 dp; `CapturasTest` con el tamaño del `@Preview` (D13); fallan por falta de referencia
- [x] 1.5 `OrdenesDispositivoTest` (HU-02.h1, HU-02.h6 sin red y sin respuesta, HU-02.h7, HU-02.h8) y el punto de entrada de prueba del Salón en `app/src/debug/` (D4, D11, D12); compila
- [x] 1.6 `WsC1DispositivoTest` y `SegC7DispositivoTest` con los cambios de D10
- [x] 1.7 Los tests de TK-04 a TK-06 que el cambio deja viejos, ajustados con su motivo
- [x] 1.8 Rojo de compilación y rojo de cada test contra el esqueleto del contrato; todos congelados por su huella

## 2. Implementación, hasta el verde

- [x] 2.1 `ModelosDeRed.kt` y el dominio de Salón (D1); sus tests pasan
- [x] 2.2 La separación por pestaña, por categoría y el orden en Salón (D2, D3); sus tests pasan
- [x] 2.3 Los componentes nuevos, los iconos y el logo (D8, D9); sus tests pasan
- [x] 2.4 La pantalla "Órdenes" y `SalonViewModel` con la pestaña (D7); sus tests pasan
- [x] 2.5 La navegación principal, "Pagos" provisoria y `MainActivity` (D5, D6); sus tests pasan
- [x] 2.6 Los textos en `strings.xml` (D9)
- [x] 2.7 Toda la suite local en verde, menos las capturas nuevas; la huella en OK; ktlint, sin `!!`, `retryOnConnectionFailure` solo en `false`, sin `Level.HEADERS` ni `Level.BODY`

## 3. En el dispositivo

- [x] 3.1 `android/scripts/ordenes-en-dispositivo.sh` (D12), y la exclusión del paquete `ordenes` en `pruebas-en-dispositivo.sh`
- [x] 3.2 HU-02.h1, HU-02.h6 (las dos formas), HU-02.h7 y HU-02.h8 en verde, con sus evidencias en `docs/evidencias/tk-09/`
- [x] 3.3 WS-c1 y SEG-c7 (local y demo) en verde
- [x] 3.4 `bash android/scripts/e2e.sh` pasa los pasos 1 y 2 y falla en el 3

## 4. Capturas

- [x] 4.1 Las referencias de los `@Preview`, grabadas con el OK del humano después de verlas al lado de su maqueta
- [x] 4.2 Las del emulador a 1280×800 y a 1920×1200 (D13), en `docs/evidencias/tk-09/capturas/`, con `capturas.md`

## 5. Documentación y cierre

- [x] 5.1 DP-140 a DP-149 en su sección de `docs/backlog/tickets/README.md`; el texto de "Pendientes" vacía en la guía (6.3); `android/CLAUDE.md` con el script nuevo; `componentes.md` y `walking-skeleton.md` donde nombran la lista sin diseño o el aviso en la pantalla del Salón; ningún documento contradice el código
- [x] 5.2 `/opsx:verify` sin hallazgos críticos

## 6. Correcciones de la revisión adversarial (PR #29)

- [x] 6.1 El change y las decisiones: HU-02.h6 sin pedido nuevo en el corte sin respuesta, el corte y la vuelta desde la hora del dispositivo, el aviso entre 5 y 8 s y los tiempos en la evidencia (D11, DP-145); la categoría "Otros" y el pedido sin ítems (D1, D3, DP-140 a DP-142, DP-146); el contenido de "Órdenes" por parámetro (D5)
- [x] 6.2 Los tests, cambiados o nuevos, en rojo: `OrdenesDispositivoTest` (horas de la máquina, tope de 8 s, tiempos con `TabbiePrueba`), `NavegacionPrincipalTest` (la pestaña sobrevive a "Pagos" con el ViewModel real), `ReglasDeOrdenesTest` y `PantallaOrdenesTest` ("Otros" y "Pedido sin detalle"), y el `@Preview` `FilaDePedidoSinDetalle`; la huella nueva
- [x] 6.3 La implementación hasta el verde, y el script: la hora del dispositivo en `.pausada` y `.reanudada`, los tiempos de `TabbiePrueba` en la evidencia y el filtro de emails y JWT sobre toda la evidencia
- [x] 6.4 La referencia de `FilaDePedidoSinDetalle`, con el OK del humano; la suite, ktlint y el dispositivo en verde, con las evidencias nuevas
