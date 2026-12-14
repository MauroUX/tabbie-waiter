## 1. Tests en rojo

- [x] 1.1 Tests de Salón con MockWebServer: lo que se lee de T05 (umbrales, `amountPaid`, `createdAt`, `requestingHelp`, `users[].name`, `confirmedAt`), cada campo ausente, nulo o ilegible sin tirar la consulta, y el formato de fecha de la suite de contrato (HU-02.c4, D1); se ven fallar
- [x] 1.2 El registro y `toString()` sin nombres, emails ni tokens, con el restaurante de mentira en T05 (HU-02.h5, D1); se ve fallar
- [x] 1.3 Tests unitarios de las reglas: comensales (D2), inicio de la demora sin cancelados (HU-02.h3, D3), nivel con cada lado de cada umbral, desordenados, en 0, negativos y ausentes (HU-02.c5, D4), formato del cronómetro y de la ocupación con sus bordes (D3, D5), saldada con los dos lados de la tolerancia (HU-02.h4, D7) y la fase del parpadeo (D6); se ven fallar
- [x] 1.4 Tests de `SalonViewModel.ahora` con el reloj virtual (D6); se ven fallar
- [x] 1.5 Tests de la pantalla con Compose UI test y la hora controlada: cada dato de la cabecera, los montos, "Sin consumo", la ayuda, la píldora con su texto, su descripción y el color de la cabecera a cada lado de cada umbral y en las dos fases, la mesa saldada, "Ingresadas", ningún `@` ni token en el árbol, y el pie que no se recompone con el tic (HU-02.c4, c5, h3, h4, h5, D6); se ven fallar
- [x] 1.6 Tests de los componentes nuevos y de los parámetros nuevos de `TarjetaDeMesa`, en archivos nuevos (D8); se ven fallar
- [x] 1.7 Los `@Preview` de O-05, O-08, O-09 y O-10 a 960 × 600 dp y con `Referencia` a 1280 × 800 dp, los de cada componente nuevo, y los de "Órdenes" y "Mandar a cocina" con los datos del salón de ejemplo (D10); fallan por falta de referencia
- [x] 1.8 `TarjetaDispositivoTest` (HU-02.c4, c5 con h3, h4 y h5, y las capturas) (D10); compila
- [x] 1.9 Rojo de compilación y rojo de cada test contra el esqueleto del contrato; todos congelados por su huella

## 2. Implementación, hasta el verde

- [x] 2.1 Los modelos de red de T05 (D1); sus tests pasan
- [x] 2.2 `MesaActiva`, `Pedido`, `Comensales` y `Umbrales`, y Salón que los arma sin nombres en el registro (D1, D2); sus tests pasan
- [x] 2.3 `salon/Demora.kt` (D3 a D5, D7); sus tests pasan
- [x] 2.4 `SalonViewModel.ahora` con el `Clock` de `ModuloComun` (D6); sus tests pasan
- [x] 2.5 Los componentes nuevos, los iconos y los parámetros de `TarjetaDeMesa` (D8); sus tests pasan
- [x] 2.6 La tarjeta de "Órdenes" con la cabecera, la píldora, los montos y la ayuda, y la hora diferida desde `OrdenesConectada` (D6); sus tests pasan
- [x] 2.7 Los textos en `strings_ordenes.xml` (D9)
- [x] 2.8 Toda la suite local en verde, menos las capturas nuevas o cambiadas; la huella en OK; ktlint, sin `!!`, `retryOnConnectionFailure` solo en `false`, sin `Level.HEADERS` ni `Level.BODY`

## 3. En el dispositivo

- [x] 3.1 `android/scripts/tarjeta-en-dispositivo.sh` (D10)
- [x] 3.2 Cada método en verde, con su evidencia en `docs/evidencias/tk-10/`, y `dumpsys gfxinfo` de la tablet mínima (D6)
- [x] 3.3 `bash android/scripts/e2e.sh` completo, sin cambiar el test
- [x] 3.4 Las pruebas del dispositivo que ya existían siguen en verde (WS-c1, SEG-c7 local)

## 4. Capturas

- [x] 4.1 Las referencias de los `@Preview` nuevos y cambiados, grabadas con el OK del humano al lado de su imagen de `docs/design/`
- [x] 4.2 Las del emulador a 1280×800 y 1920×1200 (O-05, O-08, O-09 con los cuatro niveles y el tercero en sus dos fases, O-10), en `docs/evidencias/tk-10/capturas/`

## 5. Documentación

- [x] 5.1 DP-195 a DP-204 en su sección de `docs/backlog/tickets/README.md`
- [x] 5.2 La guía (5.2, el borde de los umbrales; 6.3, los textos nuevos) y `android/CLAUDE.md` (la clase y el script nuevos)
- [x] 5.3 `/opsx:verify`
