## 1. Tests en rojo

- [x] 1.1 Tests de Cobros con MockWebServer y unitarios: el nombre (`userName`) leído de T06 y del evento; MercadoPago por `method` y por `mp-`, con los dos lados (D1); el comensal identificado o no, con los dos lados de cada borde (HU-06.h7, D2); monto, propina y medio de pago (D3); qué se ve y qué cuenta, por sesión, con la mesa que todavía no está y la que se cierra (HU-06.c1, HU-06.h4, D4); `errorSinDatos` y `volverACargar` (D5); la T06 de la reconexión con la solicitud nueva (HU-06.h5); la eliminación por evento y sin evento (HU-06.h3); se ven fallar
- [x] 1.2 El registro sin nombres ni emails de comensales, con T06, el evento y un evento ilegible, y `toString()` sin el nombre (HU-06.h6, D2); se ve fallar
- [x] 1.3 `formatearMonto` con sus bordes (D3); se ve fallar
- [x] 1.4 Tests de la pantalla "Pagos" con Compose UI test: cada estado puesto directo, las tarjetas por número con `pagos-mesa-N`, "Sin solicitudes de cobro", el ítem con nombre, monto, propina, medio y botones que no mandan nada, la variante sin comensal, ningún "@" en el árbol (HU-06.c1, HU-06.c2, HU-06.h6, HU-06.h7, D5, D6); se ven fallar
- [x] 1.5 Tests de la navegación con la insignia en las dos secciones, sus bordes 0/1 y 99/100 y su descripción accesible, y del indicador que cuenta lo que se ve, sin MercadoPago (HU-06.h1, D4, D9); `NavegacionPrincipalTest` sin "Pagos" provisoria (HU-02.c1 modificado); se ven fallar
- [x] 1.6 Tests de los componentes nuevos (`TarjetaDeSolicitud`, `Insignia`, `ItemDeBarraLateral` con insignia) en archivos nuevos (D8); se ven fallar
- [x] 1.7 Los `@Preview` de cada estado y de cada componente, a 960 × 600 dp y con `Referencia` a 1280 × 800 dp; se va el de "Pagos" provisoria (D13); fallan por falta de referencia
- [x] 1.8 `PagosDispositivoTest` (HU-06.c1, HU-06.c2, HU-06.h1, HU-06.h3, HU-06.h4 en sus tres vías, HU-06.h5, HU-06.h6, HU-06.h7, P-01 y P-03) (D10, D12); compila
- [x] 1.9 Rojo de compilación y rojo de cada test contra el esqueleto del contrato (D11); todos congelados por su huella

## 2. Implementación, hasta el verde

- [x] 2.1 `SolicitudDeCobro` con `nombre` y su `toString()`, `LectorDeSolicitudes` con `userName` (D2); sus tests pasan
- [x] 2.2 MercadoPago, el comensal, y lo que se ve en "Pagos" con su conteo (D1, D2, D4); sus tests pasan
- [x] 2.3 `errorSinDatos` y `volverACargar` en `RepositorioDeCobros` (D5); sus tests pasan
- [x] 2.4 `formatearMonto`, `TarjetaDeSolicitud`, `Insignia`, el parámetro de `ItemDeBarraLateral` y los iconos (D3, D8); sus tests pasan
- [x] 2.5 `PantallaPagos`, `TarjetaDePagos`, `PagosViewModel` e `IndicadorDePagosViewModel` (D5 a D7, D9); sus tests pasan
- [x] 2.6 La navegación con "Pagos" y la insignia; se van `PagosProvisoria` y sus textos (D9); sus tests pasan
- [x] 2.7 Los textos en `strings_pagos.xml` (D11)
- [x] 2.8 Toda la suite local en verde, menos las capturas nuevas; la huella en OK; ktlint, sin `!!`, `retryOnConnectionFailure` solo en `false`, sin `Level.HEADERS` ni `Level.BODY`

## 3. En el dispositivo

- [x] 3.1 `android/scripts/pagos-en-dispositivo.sh` (D10, D12), y la exclusión del paquete `pagos` en `pruebas-en-dispositivo.sh`
- [x] 3.2 Cada paso en verde, con sus tiempos y su evidencia en `docs/evidencias/tk-14/`
- [x] 3.3 HU-06.h1: las 5 repeticiones ≤ 2000 ms con los relojes comparados
- [x] 3.4 Las pruebas del dispositivo que ya existían siguen en verde (WS-c1, SEG-c7 local y demo)

## 4. Capturas

- [x] 4.1 Las referencias de los `@Preview` nuevos, grabadas con el OK del humano al lado de su imagen de `docs/design/`
- [x] 4.2 Las del emulador a 1280×800 y 1920×1200 (P-01, P-03, P-04, P-05, P-12) y las dos de HU-06.h3, en `docs/evidencias/tk-14/capturas/`

## 5. Documentación

- [x] 5.1 DP-185 a DP-194 en su sección de `docs/backlog/tickets/README.md`
- [x] 5.2 `android/CLAUDE.md` (el script y la clase nuevos), y la guía y `componentes.md` donde el cambio los deja viejos
- [x] 5.3 `/opsx:verify`
