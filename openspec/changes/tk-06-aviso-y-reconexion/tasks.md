## 0. Antes del ticket

- [x] 0.1 `salon/Salon.kt` partido en cuatro archivos, sin cambiar nada (D9); los 239 tests, ktlint y las tres variantes en verde
- [x] 0.2 Con el OK del humano, el commit de la partición, aparte

## 1. Tests en rojo

- [x] 1.1 Tests de WS-c5 y WS-c6 en la suite, con tiempo virtual: el Monitor (el aviso a los 6500 ms y no a los 6499, la cuenta que se reinicia, la vuelta) y el Salón que le informa (sin respuesta, y 401, 500 e ilegible como respuesta); se ven fallar
- [x] 1.2 Tests de WS-c7 en la suite: la consulta periódica que reconecta, Cobros que corta lo colgado y anota siempre con `reconexion`, la sincronización, y la recuperación entera con MockWebServer con las dos formas, solo GET y sin nada de PA-6; se ven fallar
- [x] 1.3 Tests de WS-c9 en la suite, con MockWebServer: la espera creciente con su tope, la vuelta a 500 ms, la reapertura con la vuelta, el cierre por el corte, el 401 y la apertura sin respuesta; se ven fallar
- [x] 1.4 La pantalla del Salón con el aviso, y sin `SinConexion` (D6); se ve fallar
- [x] 1.5 La clase de las repeticiones en tiempo real (WS-c5, WS-c6, WS-c7 y WS-c9, con las dos formas y los momentos del corte), fuera de la CI; compila y falla contra el esqueleto
- [x] 1.6 Los tests de TK-04 y TK-05 que el plan cambia, y todos los nuevos, congelados por su huella

## 2. Implementación, hasta el verde de la suite

- [x] 2.1 El Monitor de conexión, con su vigilante (D1, D2, D7); sus tests pasan
- [x] 2.2 El Salón: T05 cada 1 s, el aviso al Monitor, el origen `reconexion` y sin `SinConexion` (D1, D5, D6); sus tests pasan
- [x] 2.3 La consulta periódica que reconecta y Cobros al reconectar (D3, D5); sus tests pasan
- [x] 2.4 La conexión de eventos que se reabre (D4); sus tests pasan
- [x] 2.5 La sincronización con el Monitor, y la pantalla con el aviso (D6, D7); sus tests pasan
- [ ] 2.6 ktlint sin errores, ningún `!!`, `retryOnConnectionFailure` solo en `false`, la huella de los tests en OK, y la CI con como mucho un minuto más

## 3. Repeticiones en tiempo real

- [x] 3.1 WS-c5: 10 de 10 entre 5 y 7 s
- [x] 3.2 WS-c6: 10 de 10 sin aviso
- [x] 3.3 WS-c7: 10 de 10 en 5 s o menos
- [x] 3.4 WS-c9: 3 de 3 en 5 s o menos, y el pedido por evento en 2 s o menos
- [x] 3.5 La tabla y los registros, en `docs/evidencias/tk-06/`

## 4. Documentación y cierre

- [x] 4.1 DP-115 a DP-123 en `docs/backlog/tickets/README.md`; DP-25 y DP-111 ajustadas donde aparecen; `componentes.md`, `walking-skeleton.md`, TK-06, TK-09 y `android/CLAUDE.md` al día; ningún documento contradice el código
- [ ] 4.2 `/opsx:verify` sin hallazgos críticos
