# Tickets: walking skeleton delgado y lote 1

> La descomposición en tickets del [walking skeleton](../../architecture/walking-skeleton.md) delgado (DP-04) y de las historias del lote 1 del backlog (DP-03): [HU-02](../historias/HU-02-mesas-activas.md), [HU-01](../historias/HU-01-iniciar-sesion.md) sin la renovación, [HU-04](../historias/HU-04-cocina-y-cancelacion.md), [HU-06](../historias/HU-06-solicitudes-y-cobros.md), [HU-07](../historias/HU-07-confirmar-o-eliminar-solicitud.md) y [HU-08](../historias/HU-08-cerrar-mesa.md). Cada ticket cumple la [Definition of Done](../definition-of-done.md) de su tipo.
>
> La base son el [backlog](../README.md), la [arquitectura](../../architecture/README.md) (walking skeleton, componentes, estructura, infraestructura, seguridad y modelo de datos), los [ADRs](../../adr/README.md) y el [documento de contexto](../../context/panel-mozos-actual.md).

**Referencias:** las mismas que en los ADRs. Un número de cuatro cifras remite a un ADR; "PRD", "contexto" y "backlog" remiten a esos tres documentos; los IDs (RF-n, RNF-n, M-n, Cn, Tnn, On, HU-nn) son los de cada documento. `WS-cN` es un criterio del walking skeleton, `SEG-cN` uno de [seguridad.md](../../architecture/seguridad.md), `ESC-n` un escenario del simulador ([componentes.md](../../architecture/componentes.md), sección 3) y `TK-NN` un ticket de esta carpeta.

## Cómo se leen los tickets

- **Archivos:** uno por ticket, `TK-NN-<nombre>.md`. El número sigue el orden en que se hacen.
- **Gestor:** GitHub Issues, con `gh` (DP-05). Desde el 2026-11-17 hay un issue por ticket, enlazado en la columna "Issue" de la tabla de abajo. El issue enlaza el archivo y no copia su contenido: el archivo sigue siendo la fuente.
- **Criterios:** un ticket no tiene criterios propios. Hereda los de las historias (`HU-nn.cN`, `HU-nn.hN`), del walking skeleton (`WS-cN`) y de seguridad (`SEG-cN`) por su ID, con enlace, y suma su Definition of Done. El cambio de OpenSpec de cada ticket copia el texto de los criterios que hereda, para que el agente los tenga sin abrir otros archivos (DP-08). El scenario ejecutable vive en la spec de ese cambio.
- **Herencia en parte:** un ticket de réplica, simulador o datos hereda **en parte** un criterio de la app cuando hace lo que ese criterio necesita del lado de la réplica. Su scenario comprueba esa parte por HTTP, y el criterio se cumple completo en el ticket de la app que lo hereda entero, que el ticket nombra.
- **Diseño:** cada ticket de frontend con pantalla enlaza las imágenes de los estados que implementa, en `docs/design/` (DP-105). El [índice de las maquetas](../../design/README.md) dice qué muestra cada una, y la [guía del sistema de diseño](../../design/sistema-de-diseno.md) da las reglas. Los tickets de frontend del skeleton no tienen imágenes, porque sus pantallas son sin diseño.
- **Tamaño:** cada ticket se cierra con un PR. El skeleton se parte en siete tickets; HU-02, en tres (uno de simulador y dos de pantalla); HU-06, HU-07 y HU-08 comparten un ticket de simulador, y cada una tiene el suyo de pantalla.
- **El backend de Tabbie no se modifica:** la réplica es propia, en `replica/`, construida desde el contrato del contexto ([0010](../../adr/0010-replica-propia-desde-el-contrato.md)). Cada endpoint que hace falta entra en un ticket de Backend (DP-53), y ningún ticket cambia una ruta, un cuerpo o un evento del contexto si no lo dice.
- **Renumeración:** en la revisión de la Entrega 1 se rehízo la descomposición para el lote 1 y se renumeró desde TK-01. Los tickets de la ampliación se borraron y se vuelven a escribir cuando arranque; la versión anterior queda en el historial de git.

## Antes del primer ticket

El **setup del proyecto** (DP-06) no es un ticket, pero va antes de TK-01, en la rama `feature/entrega-2-mc` y antes de cualquier código:

- `AGENTS.md` con la [Definition of Done](../definition-of-done.md), y `CLAUDE.md`;
- `openspec/`, `.gitignore` y `.gitattributes`;
- el hook de pre-commit de `.claude/hooks/` (DP-07);
- la CI de `.github/workflows/`, que corre desde el primer PR de código (DP-11).

## Tickets, en el orden en que se hacen

| # | ID | Título | Tipo | Origen | Depende de | Issue |
|---|---|---|---|---|---|---|
| 1 | [TK-01](TK-01-replica.md) | Réplica base: proyecto, migraciones, inicio de sesión, mesas activas y stream | Backend | Walking skeleton | Setup | [#2](https://github.com/MauroUX/tabbie-waiter/issues/2) |
| 2 | [TK-02](TK-02-datos-iniciales.md) | Datos iniciales sintéticos y cuentas de prueba | Datos | Walking skeleton | TK-01 | [#3](https://github.com/MauroUX/tabbie-waiter/issues/3) |
| 3 | [TK-03](TK-03-simulador-mesas-pedidos-y-cobros.md) | Simulador: ocupar mesas, confirmar pedidos y pedir cobros | Backend | Walking skeleton | TK-02 | [#4](https://github.com/MauroUX/tabbie-waiter/issues/4) |
| 4 | [TK-04](TK-04-app-base.md) | App: proyecto, variantes, inicio de sesión mínimo y registro de diagnóstico | Frontend | Walking skeleton | TK-01, TK-02 | [#5](https://github.com/MauroUX/tabbie-waiter/issues/5) |
| 5 | [TK-05](TK-05-eventos-y-consulta-periodica.md) | App: eventos y consulta periódica | Frontend | Walking skeleton | TK-03, TK-04 | [#6](https://github.com/MauroUX/tabbie-waiter/issues/6) |
| 6 | [TK-06](TK-06-aviso-y-reconexion.md) | App: aviso sin conexión y reconexión, con MockWebServer | Frontend | Walking skeleton | TK-05 | [#7](https://github.com/MauroUX/tabbie-waiter/issues/7) |
| 7 | [TK-07](TK-07-cliente-de-acciones.md) | App: cliente de las acciones, sin reintentos, con MockWebServer | Frontend | Walking skeleton | TK-04, TK-05, TK-06 | [#8](https://github.com/MauroUX/tabbie-waiter/issues/8) |
| 8 | [TK-08](TK-08-simulador-ordenes.md) | Simulador: lo que piden "Órdenes" y el inicio de sesión | Backend | HU-02, HU-01, HU-04 | TK-03 | [#9](https://github.com/MauroUX/tabbie-waiter/issues/9) |
| 9 | [TK-09](TK-09-ordenes.md) | Navegación principal y "Órdenes": pestañas y tarjetas | Frontend | HU-02 | TK-05, TK-06, TK-08 | [#10](https://github.com/MauroUX/tabbie-waiter/issues/10) |
| 10 | [TK-10](TK-10-tarjeta-y-cronometro.md) | Datos de la tarjeta y cronómetro de demora | Frontend | HU-02 | TK-08, TK-09 | [#11](https://github.com/MauroUX/tabbie-waiter/issues/11) |
| 11 | [TK-11](TK-11-inicio-de-sesion.md) | Inicio de sesión: pantalla, errores, rechazo y sesión guardada | Frontend | HU-01 | TK-08, TK-09 | [#12](https://github.com/MauroUX/tabbie-waiter/issues/12) |
| 12 | [TK-12](TK-12-mandar-a-cocina.md) | Mandar a cocina desde "Órdenes" | Frontend | HU-04 | TK-07, TK-08, TK-09 | [#13](https://github.com/MauroUX/tabbie-waiter/issues/13) |
| 13 | [TK-13](TK-13-simulador-pagos.md) | Simulador: lo que piden "Pagos" | Backend | HU-06, HU-07, HU-08 | TK-03, TK-08 | [#14](https://github.com/MauroUX/tabbie-waiter/issues/14) |
| 14 | [TK-14](TK-14-pagos-solicitudes.md) | "Pagos": solicitudes de cobro presencial e indicador | Frontend | HU-06 | TK-05, TK-08, TK-09, TK-13 | [#15](https://github.com/MauroUX/tabbie-waiter/issues/15) |
| 15 | [TK-15](TK-15-confirmar-o-eliminar-solicitud.md) | Confirmar o eliminar una solicitud de cobro | Frontend | HU-07 | TK-07, TK-12, TK-13, TK-14 | [#16](https://github.com/MauroUX/tabbie-waiter/issues/16) |
| 16 | [TK-16](TK-16-cerrar-mesa.md) | Cerrar una mesa | Frontend | HU-08 | TK-07, TK-08, TK-12, TK-13, TK-14 | [#17](https://github.com/MauroUX/tabbie-waiter/issues/17) |

- **El orden** es el de DP-30: el skeleton delgado (TK-01 a TK-07), "Órdenes" (HU-02: TK-08 a TK-10), el resto de HU-01 (TK-11), mandar a cocina (TK-12), las solicitudes (HU-06: TK-13 y TK-14), HU-07 (TK-15) y HU-08 (TK-16). Dentro de cada grupo, un ticket va después de los que necesita.
- **"Órdenes" antes:** la primera pantalla con diseño es TK-09; en la descomposición anterior era TK-13.
- **TK-08 y TK-13** no dependen de las pantallas: se pueden hacer en cualquier momento después de TK-03, antes de los tickets que los usan. TK-13 va después de TK-08, que construye T11 y T14 y la regla de la mesa saldada que T12 reusa (DP-128).
- **Por tipo:** 4 de backend, 1 de datos, 11 de frontend y ninguno de bug.

## Los tres tickets del Readme.md

| Sección 6 del Readme.md | Ticket |
|---|---|
| Base de datos | [TK-02](TK-02-datos-iniciales.md) · Datos iniciales sintéticos y cuentas de prueba |
| Backend | [TK-01](TK-01-replica.md) · Réplica base: proyecto, migraciones, inicio de sesión, mesas activas y stream |
| Frontend | [TK-12](TK-12-mandar-a-cocina.md) · Mandar a cocina desde "Órdenes" |

## Cobertura de los criterios

Cada criterio del lote 1 y del walking skeleton delgado está en al menos un ticket. "En parte" marca los tickets que hacen la parte de la réplica, el simulador o los datos.

### Walking skeleton

| Criterio | Ticket | En parte |
|---|---|---|
| WS-c1 | TK-05 | TK-01, TK-02, TK-03, TK-04 |
| WS-c2 | TK-05 | TK-03 |
| WS-c3 | TK-05 | TK-03 |
| WS-c5 | TK-06 | — |
| WS-c6 | TK-06 | — |
| WS-c7 | TK-06 | — |
| WS-c9 | TK-06 | — |
| WS-c11 | TK-07 | — |

WS-c4, WS-c8 y WS-c10 pasaron a la ampliación ([walking-skeleton.md](../../architecture/walking-skeleton.md), sección 5.2).

**Riesgos técnicos del skeleton** ([walking-skeleton.md](../../architecture/walking-skeleton.md), sección 6.1):

| Riesgo | Ticket que lo despeja |
|---|---|
| Un stream caído sin heartbeat | TK-06 |
| La espera creciente de la reconexión no tiene tope | TK-06 |
| El JWT del stream | TK-05 |
| Los reintentos automáticos del cliente HTTP | TK-07 |
| Unirse a la mesa y autenticar al comensal | TK-03 |
| El reloj del emulador | TK-05 |

El riesgo "La réplica no arranca sin las variables de MercadoPago ni de almacenamiento de archivos" lo cerró DP-48: la réplica propia no tiene esos módulos.

### HU-02

| Criterio | Ticket | En parte |
|---|---|---|
| HU-02.c1, HU-02.c2, HU-02.c3 | TK-09 | — |
| HU-02.c4 | TK-10 | TK-08 |
| HU-02.c5 | TK-10 | — |
| HU-02.h1, HU-02.h2 | TK-09 | — |
| HU-02.h3 | TK-10 | — |
| HU-02.h4 | TK-10 | TK-08 |
| HU-02.h5 | TK-10 | — |
| HU-02.h6 | TK-09 | — |
| HU-02.h7, HU-02.h8 | TK-09 | TK-08 |

### HU-01 (lote 1)

| Criterio | Ticket | En parte |
|---|---|---|
| HU-01.c1, HU-01.c2 | TK-11 | — |
| HU-01.h1, HU-01.h2, HU-01.h3, HU-01.h5 | TK-11 | — |
| HU-01.h6 | TK-11 | TK-08 |

HU-01.c3, HU-01.c4 y HU-01.h4 van en la ampliación, con la renovación.

### HU-04

| Criterio | Ticket | En parte |
|---|---|---|
| HU-04.c1 | TK-12 | — |
| HU-04.h1 | TK-12 | — |
| HU-04.h2 | TK-12 | TK-08 |
| HU-04.h4 | TK-12 | — |
| HU-04.h5 | TK-12 (el envío; la cancelación, con HU-12 en la ampliación) | — |

### HU-06

| Criterio | Ticket | En parte |
|---|---|---|
| HU-06.c1, HU-06.c2 | TK-14 | — |
| HU-06.h1 | TK-14 | — |
| HU-06.h3 | TK-14 | TK-13 |
| HU-06.h4 | TK-14 | TK-13 (y el cobro de TK-08) |
| HU-06.h5, HU-06.h6 | TK-14 | — |
| HU-06.h7 | TK-14 | TK-13 |

### HU-07

| Criterio | Ticket | En parte |
|---|---|---|
| HU-07.c1, HU-07.c3 | TK-15 | — |
| HU-07.c2 | TK-15 (lo pagado; "el ítem marcado como pagado", con HU-13 en la ampliación) | — |
| HU-07.h1, HU-07.h2, HU-07.h4 | TK-15 | — |
| HU-07.h5 | TK-15 | TK-13 |

HU-07.c4 y HU-07.h3 pasaron a HU-13 (HU-13.c3 y HU-13.h3), en la ampliación (DP-38).

### HU-08

| Criterio | Ticket |
|---|---|
| HU-08.c1, HU-08.c2, HU-08.c3, HU-08.c4 | TK-16 |
| HU-08.h1, HU-08.h2, HU-08.h3, HU-08.h4, HU-08.h5, HU-08.h6, HU-08.h7 | TK-16 |

### Seguridad

| Criterio | Ticket |
|---|---|
| SEG-c1 | TK-08 |
| SEG-c2 | TK-13 |
| SEG-c3 | TK-08 |
| SEG-c4 | TK-08 |
| SEG-c5 | Fuera de esta descomposición |
| SEG-c6 | Fuera de esta descomposición |
| SEG-c7 | TK-04 |
| SEG-c8 | Fuera de esta descomposición |
| SEG-c9 | Fuera de esta descomposición |
| SEG-c10 | TK-01 |
| SEG-c11 | TK-02 |

## Fuera de esta descomposición

Todo lo de la ampliación del backlog (backlog, "Orden del backlog"). Sus tickets se escriben cuando arranque la ampliación:

- **La renovación:** HU-01.c3, HU-01.c4 y HU-01.h4, y WS-c10, con la baja y el alta de una cuenta de prueba para HU-01.c4 y el perfil con un vencimiento corto del JWT.
- **Lo que sale del walking skeleton** (DP-04): WS-c4 y WS-c8; Toxiproxy en `compose.yaml` y en el camino de la app, con los cortes de punta a punta (DP-41); ESC-4 en la consulta periódica y la solicitud de MercadoPago medida por WS-c4.
- **Las historias de la ampliación:** HU-12 (cancelar pedidos), HU-03, HU-13 (cobros y MercadoPago, con HU-13.c3 y HU-13.h3, antes HU-07.c4 y HU-07.h3), HU-05, HU-10, HU-09 y HU-11. La solicitud de MercadoPago escrita en Redis (DP-23) se escribe con HU-13 (DP-38).
- **Seguridad:**
  - **SEG-c5:** pide marcas de "Atendido" (HU-10) y cerrar sesión (HU-09).
  - **SEG-c6:** pide un turno con renovaciones y cortes con Toxiproxy; con DP-22, se comprueba con un turno de ESC-1, ESC-2, ESC-4 y ESC-5, y se repite con ESC-9 cuando exista.
  - **SEG-c8:** pide que el mozo cancele (HU-12) y registre un cobro manual (HU-05).
  - **SEG-c9:** pide un JWT vencido y la renovación.
- **El simulador y las métricas:** ESC-3, ESC-9 a ESC-11, la confirmación de una solicitud desde otra tablet (HU-12.h3) y la medición de M-1 a M-3.
- **El entorno de demo en Railway y la publicación del APK** ([infraestructura.md](../../architecture/infraestructura.md), secciones 2.2 y 3), al final de la ampliación.

## Decisiones tomadas (2026-11-14)

Fuente de cada una: decisión del humano después de la revisión de la Entrega 1. Valen tal cual; cada una dice a qué tickets de esta descomposición afecta.

**Del proceso:**

- **DP-05 · Gestor de tickets:** GitHub Issues, con `gh`: primero solo lectura y después escritura controlada. Los issues se crean desde esta carpeta más adelante. Afecta a todos.
- **DP-06 · Configuración del proyecto:** `AGENTS.md` con la [Definition of Done](../definition-of-done.md), `CLAUDE.md`, `openspec/`, `.gitignore`, `.gitattributes` y el hook se hacen en un setup antes de TK-01, en la rama `feature/entrega-2-mc` y antes de cualquier código. Afecta a todos (ver "Antes del primer ticket").
- **DP-07 · Hook de pre-commit:** en `.claude/hooks/`, bloquea `.env`, la cuenta de servicio de Firebase, `JWT_SECRET`, los tokens de MercadoPago, las contraseñas de las cuentas de prueba y los emails que no son del dominio de prueba. Afecta a todos.
- **DP-08 · Criterios en el cambio de OpenSpec:** el ticket sigue heredando los criterios por ID, y el cambio de OpenSpec de cada ticket copia el texto de los criterios que hereda. Afecta a todos.
- **DP-09 · OpenAPI** (reemplazada por DP-52)**:** se escribe a mano en `docs/api/openapi.yaml`, desde el código de la copia, con los campos sensibles marcados `x-sensitive: true`. Lo validan las pruebas de contrato de la réplica, y no se toca `backend/`. Afecta a TK-01.
- **DP-10 · Wireframes** (revisada por DP-105: diseño en alta fidelidad)**:** de baja fidelidad, en `docs/design/`, y se enlazan desde los tickets de frontend. Afecta a TK-09, TK-10, TK-11, TK-12, TK-14, TK-15 y TK-16.
- **DP-11 · CI:** GitHub Actions desde el primer PR de código, con ktlint, tests de la app, tests de la réplica y gitleaks ([infraestructura.md](../../architecture/infraestructura.md#6-integración-continua)). Afecta a todos.
- **DP-12 · Revisión adversarial:** en cada PR, antes del merge, el humano lanza el subagente `adversarial-reviewer` contra los criterios del ticket, y el informe queda como comentario del PR ([Definition of Done](../definition-of-done.md#para-todos)). Afecta a todos.
- **DP-14 · Pruebas de la réplica:** viven en `replica/tests/`, en TypeScript con Jest y Supertest, por HTTP contra la réplica levantada con Docker Compose, con MySQL y Redis reales. Ahí van también las comprobaciones de O1 a O4. Afecta a TK-01, TK-02, TK-03, TK-08 y TK-13.

**De la réplica, los datos y el simulador:**

- **DP-15 · El JWT de mozo para el contrato de TK-01:** la prueba inserta un mozo en MySQL y firma su JWT con el `JWT_SECRET` de la réplica, porque la réplica, como el backend (contexto, sección 0), solo verifica la firma y busca el `userId`. El canje con Firebase se prueba en TK-02. Afecta a TK-01 y TK-02.
- **DP-16 · Carga de los datos iniciales** (ajustada por DP-48)**:** SQL propio en `replica/datos-iniciales/`, que carga un servicio de Compose que corre una sola vez, espera a que terminen las migraciones de la réplica (DP-51) y ejecuta el SQL. La réplica no tiene seeder ([componentes.md](../../architecture/componentes.md#decisiones-tomadas-2026-11-14)). Afecta a TK-02.
- **DP-17 · Cómo se autentica el comensal:** como invitado, con `POST /auth/guest` y un `guestId` generado (rol `user`, sin Firebase). TK-02 no crea cuentas de comensales. Afecta a TK-02 y TK-03.
- **DP-18 · Unirse a la mesa:** con `POST /table-sessions/join/restaurant/:restaurantId/table/:tableNumber`. Afecta a TK-03.
- **DP-19 · Cancelar como comensal (ESC-7):** con `PUT /orders/:id/cancel`, con `JwtAuthGuard` y sin restricción de rol. Afecta a TK-08, y por él a TK-09 y TK-12.
- **DP-20 · Quién provoca los cortes y los fallos:** el fallo de una sola petición de varias (HU-04.h2, HU-04.h3 y HU-04.h4) se prueba en la app con MockWebServer; los cortes completos se provocan con Toxiproxy desde el script de la prueba, por su API. El simulador no controla Toxiproxy. Afecta a TK-12; los cortes con Toxiproxy van en la ampliación.
- **DP-21 · El cobro "desde otro lugar" de HU-04.h7 (hoy HU-12.h3):** lo registra el simulador con la cuenta del segundo mozo, como otra tablet. No afecta a estos tickets: HU-12 va en la ampliación. Los cobros de otra tablet de TK-08 usan la misma cuenta.
- **DP-22 · SEG-c6 y el turno simulado:** se comprueba con un turno de ESC-1, ESC-2, ESC-4 y ESC-5, y se repite con ESC-9 cuando exista. No afecta a estos tickets: SEG-c6 va en la ampliación.
- **DP-23 · MercadoPago en las pruebas:** la solicitud se escribe directo en Redis y el cobro se inserta como fila en MySQL con el método de MercadoPago. No se usa la API de MercadoPago. Afecta a TK-13.
- **DP-24 · Medición de M-2 y M-3:** lee MySQL con consultas de solo lectura. No afecta a estos tickets: la medición es de ESC-11, en la ampliación.

**De la app:**

- **DP-25 · Intervalos de consulta y sondeo:** el sondeo corre cada 1 s (DP-115; antes, cada 5 s) con las mesas activas (T05) y hace también de consulta periódica de las mesas; las solicitudes (T06) y los cobros (T07) se consultan cada 15 s y siempre al reconectar. Afecta a TK-05, TK-06, TK-09 y TK-14.
- **DP-26 · Tiempo de espera:** 4 s para las consultas y 10 s para las acciones. Antes, el corte se detectaba con la consulta que vencía a los 4 s; desde DP-115, lo marca el Monitor a los 6,5 s sin respuesta del sondeo. Afecta a TK-05, TK-06 y TK-07.
- **DP-27 · Reintentos de OkHttp:** un solo cliente HTTP, sin reintentos automáticos, para las consultas y las acciones; la próxima consulta periódica es el reintento. Afecta a TK-04, TK-05 y TK-07.
- **DP-28 · JWT en el encabezado del stream:** `Authorization: Bearer`, porque `jwt.strategy.ts` lo lee antes que el query param; TK-05 lo comprueba contra la réplica ([0008](../../adr/0008-jwt-del-stream-en-el-encabezado.md)). Afecta a TK-05.
- **DP-29 · Eventos de solicitud ilegibles:** siguen la regla de RF-12: no se muestra nada y se vuelven a consultar las solicitudes. Afecta a TK-05 y TK-14.
- **DP-31 · Qué pedidos manda "Mandar a cocina" (HU-04.h4):** los que el mozo veía al tocar el botón y que, en la revisión previa, siguen `confirmed`; los que llegaron durante el envío quedan en "Pendientes" con su aviso. Afecta a TK-12.
- **DP-32 · Varias peticiones por acción:** en serie, y siguen aunque una falle; al final, la app actualiza la mesa y avisa cuáles no salieron, sin reintentos (RNF-6). Afecta a TK-12.
- **DP-34 · Limpieza de las marcas de "Atendido":** en cada actualización de las mesas, se borran las marcas de las sesiones de mesa que ya no están activas. No afecta a estos tickets: las marcas son de HU-10, en la ampliación.

**Del alcance** (backlog, "Orden del backlog"):

- **DP-03 · Lote 1 y ampliación**, **DP-04 · Walking skeleton delgado** y **DP-30 · "Órdenes" antes que el resto de HU-01:** definen qué tickets tiene esta descomposición y en qué orden.

## Decisiones tomadas después de la descomposición (2026-11-14)

Eran las decisiones pendientes de esta descomposición. Fuente de cada una: decisión que el humano delegó en la IA, que eligió la opción recomendada.

- **DP-36 · Comensales con email para SEG-c3 y SEG-c4** (ajustada por DP-54: SEG-c3 ya no usa una cuenta de comensal, y la de comensal sin restaurante solo la usa SEG-c4)**:** TK-02 crea una cuenta de comensal, con rol `user` y sin restaurante, y le da el rol `user` a la cuenta que no es de mozo, que tiene el restaurante 1. TK-08 las usa solo para SEG-c3 y SEG-c4; para todo lo demás el comensal sigue siendo invitado (DP-17). Así no se reescribe ningún criterio. Afecta a TK-02 y TK-08.
- **DP-37 · SEG-c11 sin la lista del `Readme.md`:** el "Dado" de SEG-c11 compara los datos iniciales con las cuentas que crea el script de `replica/firebase/` a partir de ellos, porque el `Readme.md` ya no lista las cuentas (DP-35). Es el único cambio de texto de un criterio, y lo pide una decisión anterior. Afecta a TK-02.
- **DP-38 · MercadoPago fuera del lote 1:** HU-07.c4 y HU-07.h3 pasan a HU-13 (HU-13.c3 y HU-13.h3), con el resto de MercadoPago. En el lote 1, "Pagos" muestra y cuenta solo las solicitudes presenciales. De HU-07.c2, el lote 1 comprueba que lo pagado sube y que la solicitud deja de verse; "el ítem queda marcado como pagado" se comprueba con HU-13, que muestra los cobros, como HU-04.h5 con HU-12. Afecta a TK-13, TK-14 y TK-15.
- **DP-39 · "Cerrar mesa" en el lote 1:** va al pie de la tarjeta de la mesa en "Pagos", debajo de las solicitudes. Cuando llega HU-13, los cobros se suman encima y queda "al pie de los cobros", como dice el backlog. Afecta a TK-16.
- **DP-40 · HU-07 antes que HU-08:** se sigue el orden del flujo, cobrar y después cerrar, y el "Orden del backlog" se corrige para que coincida. La confirmación de HU-07 deja una mesa que pagó el total para HU-08.c2. Afecta a TK-15 y TK-16.
- **DP-41 · Toxiproxy fuera del camino de la app en el lote 1:** `compose.yaml` no tiene Toxiproxy, y la variante local apunta directo a la réplica. Toxiproxy se suma con los cortes de punta a punta, en la ampliación, y desde entonces la app pasa siempre por él ([infraestructura.md](../../architecture/infraestructura.md), sección 2.1). Afecta a TK-01 y TK-04.
- **DP-42 · `docs/api/openapi.yaml` lo escribe TK-01** (en parte reemplazada por DP-52: ya no se escribe a mano, y cada ticket de Backend genera la entrada de lo que construye)**:** con una entrada por cada fila de la columna "Waiter App" del inventario, mientras escribe las pruebas del contrato, que validan las respuestas contra él. TK-01 copia tres endpoints en la sección 4 del `Readme.md`. Afecta a TK-01.
- **DP-43 · CI sin credenciales de Firebase:** las pruebas de la réplica corren en la CI con `USE_FIREBASE` desactivada y JWT firmados con un `JWT_SECRET` de prueba (como DP-15). Las que necesitan el proyecto de Firebase de Tabbie se marcan como locales y su evidencia va en el PR ([infraestructura.md](../../architecture/infraestructura.md#6-integración-continua)). Afecta a TK-01 y TK-02.
- **DP-44 · Lo que el PRD dejaba para las historias:** la sección "Pendiente para las historias" del PRD pasa a "Definido en el backlog", con el lugar de cada definición. No afecta a los tickets.
- **DP-46 · Cómo se comprueba que `backend/` no cambió** (obsoleta por DP-48: no hay copia)**:** al importar la copia, con `git diff --no-index` contra un export de `c18b0f7`; después, contra la etiqueta `backend-base` del commit que la importa, en local y en la CI. Fuente: decisión del humano durante el setup. Afecta a TK-01.
- **DP-47 · Dónde vive la ficha de la copia** (obsoleta por DP-48: no hay copia, ni ficha, ni parada del humano)**:** en `docs/architecture/backend-upstream.md`, fuera de `backend/`, que queda idéntico al original sin excepciones. La importación de la copia en TK-01 es una parada del humano: `settings.json` bloquea que el agente escriba en `backend/`, y copiar por la terminal sería esquivar ese bloqueo. Fuente: decisión del humano durante el setup. Afecta a TK-01.

## Decisiones tomadas (2026-11-17)

Fuente de cada una: decisión del humano en la revisión de la réplica. Las baja a un ADR [0010](../../adr/0010-replica-propia-desde-el-contrato.md), que reemplaza en parte a 0002.

- **DP-48 · Réplica propia, sin oráculo:** la réplica es un proyecto NestJS propio en `replica/` (`replica/src/`, con las pruebas en `replica/tests/`), con el stack de 0003, construido desde el contrato y el comportamiento del contexto. Las pruebas de contrato van primero y corren solo contra la réplica, y el código de Tabbie no se lee. No tiene que ser 100 % igual a Tabbie: las diferencias aparecen al conectar con el backend real y se ajustan entonces; "cambiar solo la URL" pasa a ser una intención, con ese riesgo aceptado. Los requisitos de prueba se resuelven con variables de entorno, datos y el simulador, sin endpoints solo de prueba. DP-46 y DP-47 quedan obsoletas. Siguen igual DP-02, DP-14, DP-15, DP-16 (que ahora espera las migraciones), DP-17 a DP-19 y DP-43. Afecta a TK-01, TK-02, TK-03, TK-08 y TK-13.
- **DP-49 · Alcance del contrato:** las filas de la columna "Waiter App" del inventario (T01, T05 a T09, T11 a T14), los tres eventos de `/sse/waiters` y los endpoints del comensal que necesita el simulador para originarlos y para sus escenarios. Las rutas, los cuerpos y los eventos son los del contexto. No se construyen T02 a T04, T10, T15 ni T18, salvo `POST /auth/guest`, que es la ruta de T02. La excepción que construía T04, T10 y T18 en TK-08 para SEG-c1 y SEG-c3 la reemplaza DP-54: DP-49 rige sin excepción. Afecta a TK-01, TK-03, TK-08 y TK-13.
- **DP-50 · O1 a O4 se reproducen a propósito:** son comportamiento heredado que la app rodea (C3, C6, C7, C11), y la réplica deja provocarlos de punta a punta. Cada uno tiene su scenario y su prueba de contrato, con ese motivo escrito, y SEG-c1 a SEG-c4 los comprueban contra la réplica. Si uno no se reproduce, se corrige la réplica. Afecta a TK-01, TK-03, TK-08 y TK-13.
- **DP-51 · Migraciones propias:** migraciones de TypeORM desde [modelo-de-datos.md](../../architecture/modelo-de-datos.md), solo con las 13 tablas del inventario, cada una con cómo se deshace ([Definition of Done](../definition-of-done.md#backend-réplica-y-simulador)). `synchronize` desactivado: no hay `DB_SYNC`. Afecta a TK-01 y TK-02.
- **DP-52 · OpenAPI generado:** `docs/api/openapi.yaml` se genera desde el código con `@nestjs/swagger` y se contrasta con las specs de `openspec/`. Las pruebas de contrato validan las respuestas contra él, y la CI falla si el generado difiere del commiteado. Los campos sensibles siguen marcados `x-sensitive: true`; cómo se logra con el generador lo resuelve TK-01. Reemplaza a DP-09 y a la escritura a mano de DP-42; sigue en pie que la sección 4 del `Readme.md` copie tres endpoints, cuando existan. Afecta a TK-01, TK-03, TK-08 y TK-13.
- **DP-53 · Reparto:** TK-01 deja la réplica base (el proyecto, las migraciones, T01 con Firebase y los guards, T05 y el stream `/sse/waiters` con el JWT en el encabezado, 0008). Cada endpoint restante entra en el ticket de Backend de su grupo que lo necesita primero, según la tabla de abajo. Afecta a TK-01, TK-03, TK-08, TK-12 y TK-13.

**Reparto de los endpoints y eventos (DP-53):** cada uno, en un solo ticket.

| Endpoint o evento | Ticket | Por qué |
|---|---|---|
| T01 `POST /auth/login`, con Firebase y los guards | TK-01 | La base |
| T05 `GET /restaurants/:id/tables/active` | TK-01 | La base; reproduce O4 |
| `GET /sse/waiters`, el stream de T16 y T17 | TK-01 | La base (0008) |
| `POST /auth/guest` (la ruta de T02) | TK-03 | ESC-1 (DP-17) |
| `POST /table-sessions/join/restaurant/:restaurantId/table/:tableNumber` | TK-03 | ESC-1 (DP-18) |
| `POST /orders` | TK-03 | ESC-2 necesita un pedido para confirmarlo |
| `PUT /orders/:id/confirm` y `order-confirmed-notification` (T16) | TK-03 | ESC-2 lo origina (WS-c2) |
| `POST /payments/in-person-request` e `in-person-payment-request` (T17) | TK-03 | ESC-5 lo origina (WS-c3) |
| T06 `GET /payments/in-person-requests` | TK-03 | Las comprobaciones de TK-03 |
| T07 `GET /table-sessions/:id/payments` | TK-03 | TK-05 lo consulta contra la réplica; reproduce O2 |
| T08 `PUT /orders/:id/send-to-kitchen` | TK-08 | Las comprobaciones de C5; después, TK-12 |
| T09 `PUT /orders/:id/cancel` (también la del comensal) | TK-08 | ESC-7 (DP-19) |
| T11 `POST /table-sessions/:id/add-payment` | TK-08 | Los cobros de otra tablet; reproduce O2 |
| T14 `PATCH /table-sessions/close/:id` | TK-08 | SEG-c3 lo necesita antes que TK-13; reproduce O3 |
| `PUT /table-sessions/:id/request-help` | TK-08 | ESC-4 y O1 (DP-50) |
| T12 `POST /table-sessions/:id/pay` | TK-13 | SEG-c2; después, TK-15; reproduce O2 |
| T13 `DELETE /payments/in-person-requests/:requestId` e `in-person-payment-request-deleted` | TK-13 | La eliminación desde otra tablet; después, TK-15 |

Ningún ticket de Frontend usa contra la réplica un endpoint antes de que lo construya un ticket de Backend del que depende. TK-05 escucha `in-person-payment-request-deleted` antes de TK-13, pero sus criterios no lo piden contra la réplica.

**Huecos del contrato:** el contexto no fija el cuerpo de `POST /orders`, `/join` y `request-help` (ni si `PUT /orders/:id/confirm` lleva uno), las respuestas de `/auth/guest`, `/join`, `POST /orders`, `confirm` e `in-person-request`, el payload completo de `order-confirmed-notification` (solo que se lee `data` y después `data.body`, con `confirmedAt`), los códigos de los rechazos de negocio (mandar a cocina un pedido cancelado, cerrar una sesión ya cerrada) ni cómo `request-help` comprueba que el comensal sea de la sesión. Los resuelve con el humano el ticket que construye cada uno, sin leer el código de Tabbie. Los de TK-03 son DP-72 a DP-82.

## Decisiones tomadas (2026-11-18)

Fuente: decisión del humano en la segunda revisión de la réplica. La baja a [0010](../../adr/0010-replica-propia-desde-el-contrato.md) y a [seguridad.md](../../architecture/seguridad.md#43-criterios-nuevos).

- **DP-54 · Recortar SEG-c1 y SEG-c3:** T04 (`GET /table-sessions/:id/orders`), T10 (`PUT /table-sessions/:id/attend`) y T18 (`GET /table-sessions/:id/subscribe`) no se construyen, y DP-49 vuelve a regir sin excepción. SEG-c1 y SEG-c3 se recortan a lo que la app usa: SEG-c1 comprueba con T05 que la ayuda no se apaga, y SEG-c3, que T14 cierra una sesión sin JWT. El texto nuevo de los dos criterios lo aprobó el humano. Los tres endpoints siguen documentados en el contexto como huecos de Tabbie, y la descripción de O1 y O3 en la [sección 3 de seguridad.md](../../architecture/seguridad.md#3-riesgos-aceptados) no cambia; su línea "Comprobación" dice qué parte de cada hueco se reproduce. La réplica diverge a propósito en `/attend`: en Tabbie responde 500, y en la réplica no existe, porque la app no lo llama (C7). Ajusta DP-36: SEG-c3 ya no usa una cuenta de comensal, y la de comensal sin restaurante solo la usa SEG-c4. Afecta a TK-02 y TK-08.

## Decisiones tomadas en TK-01 (2026-11-18)

Fuente: decisión del humano sobre el cambio de OpenSpec de TK-01 (`tk-01-replica-base`), que aprobó las propuestas para los huecos del contrato de T01, T05 y el stream. El contexto no los fijaba y el código de Tabbie no se leyó (0010). La réplica puede diferir de Tabbie en estos puntos; si difiere, se ajusta al conectar con el backend real (DP-48).

- **DP-55 · T01, código de éxito:** `POST /auth/login` responde 201, el de un `POST` en NestJS sin `@HttpCode`. La app acepta cualquier 2xx. Afecta a TK-01 y TK-04.
- **DP-56 · T01, cuerpo de la respuesta:** `{"access_token": "<jwt>", "user": {"id", "email", "name", "role", "restaurantId"}}`. `restaurantId` es un string, y vale `"-1"` si el usuario no tiene restaurante. Afecta a TK-01, TK-02 y TK-04.
- **DP-57 · Claims del JWT propio:** HS256 con `JWT_SECRET`, con los claims `{userId, role, iat, exp}`. `JwtAuthGuard` usa solo `userId`, y responde 401 si no está en `user`. Afecta a TK-01, TK-03 y TK-04.
- **DP-58 · T01, errores:** un body sin `firebaseIdToken`, un ID token inválido o vencido y un ID token sin `email` responden 401, con un mensaje que nombra el motivo y sin emitir JWT. TK-01 prueba los dos primeros, en local con Firebase; el del ID token sin `email` necesita un ID token válido de una cuenta de Firebase, así que lo prueba TK-02, que crea las cuentas (DP-15). Afecta a TK-01, TK-02 y TK-04.
- **DP-59 · T01 sin Firebase:** con `USE_FIREBASE` desactivada, `POST /auth/login` responde 503 con el mensaje "Firebase desactivado (USE_FIREBASE)" y sin JWT. Es un error explícito, y no un 401 que la app leería como credenciales incorrectas. Afecta a TK-01.
- **DP-60 · T05, forma del JSON:** un arreglo de mesas ocupadas, ordenado por `number` ascendente. Cada mesa trae sus columnas, `restaurant` (la fila completa, con los umbrales) y `activeSession` con sus columnas, `users[]` (cada uno con su `restaurant`) y `orders[]`, ordenados por `createdAt` ascendente. Cada pedido trae `user` (con su `restaurant`) e `items[]`, y cada ítem trae `product` y `selectedOptions[]`, con `productOption` y `values[]`. Una mesa sin pedidos trae `orders: []`, y un restaurante sin mesas ocupadas devuelve `[]`. Afecta a TK-01 y TK-04.
- **DP-61 · T05, códigos de rechazo:** 403 cuando el restaurante del usuario es distinto de `:id` y cuando `RolesGuard` rechaza el rol. Afecta a TK-01.
- **DP-62 · SEG-c10, "sus nombres aparecen solo en el archivo de ejemplo":** se lee como que los únicos archivos de variables de entorno que versiona el repo son `replica/entornos/*.env.example`, con los nombres y sin valores. Los nombres aparecen también en la documentación, en el código y en la CI, que los leen del entorno. Afecta a TK-01.
- **DP-63 · Ejemplos de `replica/entornos/`:** traen solo los nombres. Los valores sugeridos que no son secretos, como el vencimiento corto de `REDIS_EXPIRATION_TIME` del perfil de pruebas (HU-06.h4), van como comentario, y los secretos llevan el comentario "secreto: no se versiona". Afecta a TK-01.
- **DP-64 · Stream de un usuario sin restaurante:** con un JWT válido de un usuario sin restaurante, `GET /sse/waiters` responde 403 con el mensaje "El usuario no tiene restaurante: no hay stream que abrir", antes de abrir el stream. El contexto dice que el stream usa el restaurante del usuario y no qué hace si no tiene, y la réplica no se queda en silencio. La app no llega a este caso, porque solo admite `waiter` y todo `waiter` tiene restaurante (contexto, sección 0). Su prueba de contrato está en TK-01. Afecta a TK-01.
- **DP-65 · Los `package-lock.json` van sin los campos `deprecated`:** npm copia en esos campos avisos de terceros, algunos con un correo, y el hook `datos-que-no-salen` los bloquea con razón: el repo no versiona correos fuera de los dominios de ejemplo (PR-3). `npm ci` no los lee, así que quitarlos no cambia ninguna dependencia. Cada vez que se regenera un lock se le quitan (`AGENTS.md`, "Comandos"), y si es el de `replica/tests/` se vuelve a congelar su huella. El hook no cambia. Afecta a todos los tickets que regeneran un lock.

## Decisiones tomadas en TK-02 (2026-11-19)

Fuente: decisión del humano sobre el plan de TK-02 (`tk-02-datos-iniciales`), que aprobó las propuestas para los huecos del [modelo de datos](../../architecture/modelo-de-datos.md) que los datos iniciales tienen que llenar. El contexto no los fijaba y el código de Tabbie no se leyó (0010).

- **DP-66 · `paymentStyle` de los datos iniciales:** `after-order` en los dos restaurantes, el valor por defecto de la columna. La cadena del mozo no lo lee. Afecta a TK-02.
- **DP-67 · Umbrales de demora de los datos iniciales:** el restaurante 1 usa 60, 120 y 180 s, para ver los tres colores de HU-02.c5 en tres minutos; el restaurante 2 usa los valores por defecto, 300, 420 y 600 s. Los dos cumplen el orden y el rango de 10 a 10800 s, que la base no controla. Afecta a TK-02 y TK-10.
- **DP-68 · `limit` de las opciones de producto:** el contexto no dice qué significan `product_option.limit` y `product_option_value.limit`. Los datos iniciales usan opciones `single-choice` con `limit` 1 en la opción y en cada valor; T05 solo los devuelve. Afecta a TK-02 y TK-08.
- **DP-69 · `mercadoPagoUserId` de los datos iniciales:** `NULL`. PR-2 nombra solo `mercadoPagoToken` y `mercadoPagoRefreshToken`, y un número inventado se confunde con uno real. Afecta a TK-02.
- **DP-70 · Tamaño de los datos iniciales:** el restaurante 1 tiene las mesas 1 a 8, con 2 a 6 lugares, y 8 productos en 4 categorías (Entradas, Principales, Bebidas y Postres), uno con la opción "Punto de cocción" y tres valores; el restaurante 2 tiene las mesas 1 a 4 y 3 productos. Las imágenes y las URL van en `NULL`. Afecta a TK-02, TK-03 y TK-08.
- **DP-71 · Claves y marcas de los datos iniciales:** los restaurantes tienen los uuid `11111111-1111-4111-8111-111111111111` y `22222222-2222-4222-8222-222222222222`, y todas las filas llevan su ID fijo en el SQL, para que dos cargas desde cero den la misma base. Los valores de mentira de MercadoPago empiezan con `FALSO-NO-ES-MERCADOPAGO-`, sin la forma de un token real. Los emails son `waiterapp.<papel>@example.com`, y la contraseña de cada cuenta va en la variable `CONTRASENA_<PAPEL>` de `replica/entornos/cuentas.env`, que no entra al repo. Afecta a TK-02, TK-03, TK-08 y TK-13.

## Decisiones tomadas en TK-03 (2026-11-19)

Fuente: decisión del humano sobre el cambio de OpenSpec de TK-03 (`tk-03-simulador-mesas-pedidos-y-cobros`), que aprobó las propuestas para los huecos del contrato de los endpoints del comensal, T06 y T07. El contexto no los fijaba y el código de Tabbie no se leyó (0010). La réplica puede diferir de Tabbie en estos puntos; si difiere, se ajusta al conectar con el backend real (DP-48).

- **DP-72 · `/auth/guest` escribe el invitado en `user`:** inserta una fila con `isGuest = true`, rol `user`, sin restaurante, `name` nulo y email `invitado.<guestId>@example.com` (PR-3), o reusa la de ese `guestId`, y firma el JWT con su `userId` y los claims de DP-57. Así el JWT pasa `JwtAuthGuard`, y `order.userId`, `table_session_users_user` y la solicitud de cobro tienen un usuario. Difiere de la nota de T02 del contexto ("sin acceder a la base") en una ruta que la app no usa (DP-49). Afecta a TK-03, TK-08 y TK-13.
- **DP-73 · `/auth/guest`, cuerpo, respuesta y rechazos:** body `{guestId}`, un string de 1 a 64 caracteres `[A-Za-z0-9-]`. Responde 201 con la forma de T01 (DP-56): `{"access_token", "user": {"id", "email", "name", "role": "user", "restaurantId": "-1"}}`; el JWT vence a los `JWT_EXPIRATION`. Sin `guestId` o con otro formato, 400. Público y sin Firebase. Afecta a TK-03.
- **DP-74 · `/join`, cuerpo, respuesta y rechazos:** body `{userId}`, el `user.id` de `/auth/guest`. Con la mesa libre, crea la `table_session`, pone `isBusy = true` y `activeSessionId` y suma al comensal; con la mesa ocupada, lo suma a la sesión activa sin duplicarlo. Bloquea la fila de la mesa en una transacción, para que dos comensales a la vez no abran dos sesiones. Responde 201 con la sesión: sus columnas y `users[]`, cada uno con sus columnas y su `restaurant`, como `activeSession` en T05. Body sin `userId` entero, 400; restaurante, mesa o usuario inexistente, 404. Sin guard (contexto). Afecta a TK-03 y TK-08.
- **DP-75 · `POST /orders`, guards, cuerpo, respuesta y rechazos:** J, sin roles. Body `{tableSessionId, items: [{productId, quantity, note?, selectedOptions?: [{productOptionId, valueIds: []}]}]}`; `userId` sale del JWT, `restaurantId` de la mesa de la sesión y `type` es el valor por defecto. Responde 201 con el pedido, sus columnas e `items[]` con el árbol de T05, sin `user`. Rechazos: 400 sin ítems, con una cantidad que no es un entero ≥ 1, con un producto inexistente o de otro restaurante, o con una opción o un valor que no corresponden; 404 si la sesión no existe; 409 si está cerrada; 403 si el comensal no está en la sesión. Afecta a TK-03 y TK-08.
- **DP-76 · `PUT /orders/:id/confirm`, cuerpo, respuesta y rechazos:** sin body. Responde 200 con el pedido, en la forma de DP-75; fija `status = confirmed` y `confirmedAt` (UTC, sin fracción), recalcula `total` (DP-77) y emite T16 (DP-78). Rechazos: 403 si el rol no es `admin` ni `user` (el mozo no confirma) o si un `user` no está en la sesión del pedido; 404 si el pedido no existe; 409 si no está `pending`. Afecta a TK-03.
- **DP-77 · Cómo se recalcula `table_session.total`:** la suma, en los pedidos `confirmed` e `in_kitchen` de la sesión, de `(product.price + suma de los price de los valores elegidos) × quantity`, con dos decimales. La recalculan `confirm` y los endpoints de TK-08 que cambian qué pedidos cuentan. Afecta a TK-03 y TK-08.
- **DP-78 · Payload de T16:** `data` = `{"body": "<JSON en string>"}`; el JSON de adentro es `{"orderId": number, "tableNumber": number, "tableSessionId": number, "restaurantId": "<uuid>", "confirmedAt": "<ISO 8601 en UTC con milisegundos>"}`. Se emite solo al restaurante del pedido. Afecta a TK-03 y TK-05.
- **DP-79 · `POST /payments/in-person-request`, `id`, respuesta y rechazos:** guarda el body sin validar (contexto, 3.3), y si trae `{body: "<JSON>"}` guarda el de adentro. El `id` lo genera la réplica (uuid v4) y reemplaza al del body. La clave es `in-person-request:restaurant-<restaurantId del body>:<id>`, con `EX` = `REDIS_EXPIRATION_TIME`. Responde 201 con la solicitud guardada, y T17 lleva esa misma solicitud en `data`, al restaurante del body. El único rechazo de negocio es 400 si falta `restaurantId` (string no vacío), porque sin él no hay clave. Afecta a TK-03, TK-05 y TK-13.
- **DP-80 · `REDIS_EXPIRATION_TIME` inválida:** vacía o ausente, 3600 s; un entero positivo, esos segundos; otro valor, la réplica no arranca y lo dice nombrando la variable, sin mostrar el valor. Afecta a TK-03 y TK-14.
- **DP-81 · T06, forma y usuario sin restaurante:** 200 con un arreglo de las solicitudes del restaurante del usuario, cada una el JSON guardado, sin orden garantizado (sale de `SCAN`), incluidas las de MercadoPago. Sin solicitudes, `[]`. Un valor que no es JSON se omite y se anota en el registro de la réplica. Un usuario sin restaurante recibe 403, con el mismo criterio que DP-64. Afecta a TK-03, TK-05 y TK-14.
- **DP-82 · T07, forma y sesión inexistente:** 200 con un arreglo de `payment` de la sesión, por `createdAt` e `id` ascendente, cada uno con sus columnas (`amount` string) y `user` con su `restaurant` (`null` en los pagos manuales, C10). Sin pagos o con una sesión que no existe, `[]`. Sin `RolesGuard` ni chequeo de restaurante: reproduce O2 a propósito (DP-50). Afecta a TK-03, TK-05 y TK-13.

## Decisiones tomadas en la revisión de TK-03 (2026-11-19)

Fuente: decisión que el humano delegó en la IA, que eligió la opción recomendada para cada hallazgo de la revisión adversarial del PR de TK-03 que pedía una decisión.

- **DP-83 · `/join` solo para comensales:** acepta solo un `userId` con rol `user` y sin restaurante (un invitado o un comensal registrado). Con otro usuario responde 403 sin tocar la mesa. Sin esto, `/join`, que no tiene guard, devolvía sin JWT el email de un mozo y la fila de su restaurante con los tokens de MercadoPago: una vía anónima a O4 que el contexto no describe. Ajusta DP-74. Afecta a TK-03 y TK-08.
- **DP-84 · Los nombres de comensales son datos sensibles:** `user.name` y `userName` de la solicitud de cobro llevan `x-sensitive: true` en el OpenAPI, como el email (PR-3, PA-6, SEG-c5). Solo cambia la marca, no las respuestas. Afecta a TK-03 y TK-04.
- **DP-85 · Precio de las opciones en el total:** el scenario de `confirm` usa un valor de opción con precio distinto de 0 y suma un caso con dos opciones en la misma línea, para que la prueba detecte si `total` no suma las opciones (DP-77). Afecta a TK-03.
- **DP-86 · Cuerpo de la solicitud de cobro:** se desenvuelve `{body: "<JSON>"}` solo si `body` es un string con el JSON de un objeto; si no, el body se guarda tal como llegó, con `body` incluido (contexto, 3.3). El OpenAPI declara el cuerpo de entrada aparte de la solicitud guardada: sin `id` (lo genera la réplica) y con `restaurantId` como único campo obligatorio. Ajusta DP-79. Afecta a TK-03 y TK-13.
- **DP-87 · Cantidad de una línea de pedido:** un entero entre 1 y 2147483647, el rango de la columna `int`; fuera de ese rango, 400. Ajusta DP-75. Afecta a TK-03.

## Decisiones tomadas en TK-04 (2026-11-19)

Fuente: decisión del humano sobre el cambio de OpenSpec de TK-04 (`tk-04-app-base`) y su plan, y sobre la disputa de WS-c1 (DP-96).

- **DP-88 · `applicationId` y paquete base:** `com.tabbie.waiter`, el mismo en las tres variantes, sin sufijo, así la app se registra una sola vez en el proyecto de Firebase de Tabbie (infraestructura.md, 2.3). Afecta a TK-04.
- **DP-89 · La configuración de Firebase no se versiona:** `android/app/google-services.json` es un archivo local que deja el humano, ignorado por `.gitignore` y bloqueado por el hook `datos-que-no-salen`. El plugin `google-services` se aplica solo si el archivo existe: sin él (la CI) la app compila, y el inicio de sesión falla con `motivo=sin-configuracion-de-firebase`. Afecta a TK-04.
- **DP-90 · Variantes y URL base:** `local` usa `http://10.0.2.2:3000/` (la máquina de desarrollo vista desde el emulador). Las URLs de la réplica de demo y del backend real no están en ningún documento: son un hueco, con hosts `.invalid` que no resuelven hasta que existan. `-PurlBase=…` reemplaza la URL de la variante que se compila. Afecta a TK-04 y al despliegue de la demo.
- **DP-91 · El registro de diagnóstico va a Logcat:** etiqueta `TabbieDiag`, nivel INFO, una línea `<instante ISO-8601 UTC> <qué> origen=<origen> <clave>=<valor> …`, que se lee con `adb logcat -d -v raw -s TabbieDiag:I`. No es un archivo, porque un archivo en la tablet rompe PA-3 y SEG-c5. Afecta a TK-04 a TK-07.
- **DP-92 · Tiempos de espera por llamada:** las consultas se marcan con `@Consulta` en la interfaz de Retrofit y usan 4 s; las demás llamadas, 10 s. El canje de T01 no es una consulta periódica y usa 10 s. Afecta a TK-04 y TK-07.
- **DP-93 · La cuenta de prueba de `androidTest/`:** `CONTRASENA_MOZO1_R1` (obligatoria) y `EMAIL_MOZO1_R1` (opcional; por defecto, el email de los datos iniciales) pasan como los argumentos de instrumentación `contrasenaMozo` y `emailMozo`. La carga el humano como variable de entorno; no se escribe en el APK ni en el repo. Afecta a TK-04 y a cada ticket con pruebas en el dispositivo.
- **DP-94 · CI de la app:** `.github/workflows/app.yml`, con JDK 17, ktlint, los tests locales sobre Robolectric en la variante `local` y la compilación de las tres variantes, sin emulador ni `google-services.json` (DP-11, DP-43). Afecta a TK-04 en adelante.
- **DP-95 · Versiones de la app:** la última estable de cada librería cuya metadata de AAR pide `minCompileSdk` 35 o menos, con `compileSdk` y `targetSdk` 35 y JDK 17. Por eso quedan Compose BOM 2026.06.01, `core-ktx` 1.16.0, `activity-compose` 1.10.1, `lifecycle` 2.10.0, `hilt-lifecycle-viewmodel-compose` 1.3.0 y OkHttp 5.3.2. El catálogo completo está en `android/gradle/libs.versions.toml`. Afecta a TK-04 en adelante.
- **DP-96 · El email del mozo que escribe el SDK de Firebase:** `firebase-auth` 25.0.0 escribe el email al iniciar sesión, con la etiqueta `FirebaseAuth`, y la app no lo controla. La prueba de WS-c1 busca el email fuera de las etiquetas del SDK de Firebase; la contraseña y `token=` se buscan en todo el Logcat. Queda como riesgo conocido en [seguridad.md](../../architecture/seguridad.md) (PA-6 y SEG-c6). Afecta a TK-04 y a SEG-c6.

## Decisiones tomadas en la revisión de TK-04 (2026-11-19)

Fuente: decisión que el humano delegó en la IA, que eligió la opción recomendada para cada hallazgo de la revisión adversarial del PR de TK-04 (MauroUX/tabbie-waiter#23). El hallazgo de que otro rol llega al Salón (PA-1) no cambia: el rechazo de quien no es mozo es de TK-11, como dice el ticket.

- **DP-97 · Nada sale de la tablet por copia ni por transferencia:** `allowBackup="false"` solo apaga la copia en la nube. El manifiesto declara `android:dataExtractionRules="@xml/reglas_de_extraccion"`, que excluye todos los dominios en `<cloud-backup>` y en `<device-transfer>` (PA-3, SEG-c5). Afecta a TK-04 y TK-11.
- **DP-98 · La variante local en una tablet física:** `10.0.2.2` es la máquina de desarrollo solo en el emulador. En una tablet física, la variante local se compila con `-PurlBase=http://localhost:<puerto>/` y se usa con `adb reverse tcp:<puerto> tcp:<puerto>` (PA-7). Afecta a las pruebas manuales de las historias.
- **DP-99 · Un error no previsto termina en el estado de error:** cada repositorio, después de los casos conocidos, atrapa cualquier otra excepción y devuelve `Fallida` con `motivo=error-inesperado`, sin anotar su mensaje; `CancellationException` se vuelve a lanzar. Así un 204 o un dato que Retrofit no acepta no cierran la app. Afecta a TK-04 en adelante.
- **DP-100 · Una consulta tiene un tope total de 4 s:** los 4 s por fase del cliente HTTP no limitan el total de la llamada. Cada repositorio pone la consulta dentro de `withTimeout(ClienteHttp.ESPERA_CONSULTA)`, en un contexto inyectable que por defecto es `Dispatchers.IO` (tiempo real), y el timeout cancela la llamada; vencido el tope, el resultado es `SinConexion` con `motivo=sin-respuesta`. El test del borde inyecta el contexto del test para usar el tiempo virtual (disputa resuelta por el humano). Ajusta DP-92. Afecta a TK-04 a TK-06.
- **DP-101 · La contraseña de la cuenta de prueba no pasa por Gradle:** como argumento de instrumentación, Gradle la guardaba en texto claro en su historial de ejecución (`android/.gradle/…/executionHistory.bin`). Los tests en el dispositivo corren con `android/scripts/pruebas-en-dispositivo.sh`, que instala con Gradle y pasa `emailMozo` y `contrasenaMozo` a `am instrument`. Ajusta DP-93. Afecta a cada ticket con pruebas en el dispositivo.
- **DP-102 · Lo menor de la revisión:** la CI valida el `gradle-wrapper.jar` con `gradle/actions/wrapper-validation` antes de ejecutarlo; si Firebase no devuelve usuario o ID token sin lanzar una excepción, el inicio de sesión termina en `Fallida`, no en "credenciales rechazadas"; los insets de borde a borde quedan para TK-09, con RNF-10. Afecta a TK-04 y TK-09.

## Decisiones tomadas en el diseño del lote 1 (2026-12-09)

Fuente: decisión que el humano delegó en la IA, que eligió la opción recomendada, sobre la [guía del sistema de diseño](../../design/sistema-de-diseno.md) y las maquetas de `docs/design/`.

- **DP-103 · La franja de atención queda fuera del lote 1:** la franja con una píldora por mesa con demora grave o que pide ayuda no la hace ningún ticket. Ningún criterio la pide, y un ticket no tiene criterios propios: su scenario sería un criterio inventado (DP-08). En "Pagos" además contradice "igual que en el panel actual" (backlog, "Navegación principal y ubicación de las acciones"). Queda como propuesta en la guía (DS-25, sección 9.1), y entra solo si una historia suma un criterio que la pida. Afecta a TK-10 y TK-14.
- **DP-104 · "Órdenes" completa, en la DoD de TK-09:** quiere decir las seis mesas en la grilla de 3 columnas, sin desplazamiento horizontal, con la primera fila entera y, de la segunda, el número y la demora de cada mesa a la vista; el resto se ve con desplazamiento vertical. Las seis tarjetas enteras no entran en los 600 dp de la tablet mínima con pedidos reales, y la grilla tiene desplazamiento vertical (DS-2, DS-24). Afecta a TK-09.

## Decisiones tomadas en la base del diseño en la app (2026-12-09)

Fuente: decisión del humano sobre el plan de S-008, que programa el tema y los componentes genéricos de la guía.

- **DP-105 · Diseño en alta fidelidad:** en lugar de los wireframes de baja fidelidad de DP-10, `docs/design/` tiene una guía, sus tokens, una hoja de componentes y una imagen por estado de cada pantalla, y los tickets de frontend implementan esas imágenes. El campo "Wireframe" de los tickets pasa a llamarse "Diseño". Un dato visual que no está en la imagen ni en la guía es un hueco para el humano. Revisa DP-10. Afecta a TK-09, TK-10, TK-11, TK-12, TK-14, TK-15 y TK-16.
- **DP-106 · Prueba visual:** Roborazzi 1.81.0 sobre Robolectric, con una captura por cada `@Preview`, que encuentra ComposablePreviewScanner 0.11.1.
  - **Los `@Preview`** van en `android/app/src/debug/`, así los escribe `android-test-writer` sin leer la implementación y no llegan al APK final.
  - **Las referencias** se versionan en `android/app/src/test/capturas/` y se comparan sin tolerancia, en local y en la CI: Windows y Linux las dibujan iguales. Las graba la sesión principal, con el OK del humano.
  - **Los colores del tema** los compara un test con `docs/design/tokens.css`.

  Afecta a TK-09 en adelante.

## Decisiones tomadas en el E2E del flujo principal (2026-12-09)

Fuente: decisión del humano sobre el prompt del E2E y su plan.

- **DP-107 · El E2E del flujo principal:** va del inicio de sesión a ver en "Ingresadas" los pedidos mandados a cocina (HU-01.c1, HU-02.c3 y HU-04.c1).
  - **Con Compose UI test en el emulador y no con Maestro:** usa lo que ya usan las pruebas en el dispositivo, y la contraseña sigue el mismo camino (DP-101). Maestro sumaba otra herramienta y otro lenguaje para un solo test.
  - **Escrito antes que las pantallas:** es la especificación ejecutable de lo que falta, y está en rojo hasta TK-12. Hoy cumple el paso 1 de 4; con TK-09 y TK-11, el 2; con TK-12, los cuatro. Es también la prueba de HU-04.c1 en el dispositivo.
  - **El test no se cambia sin el OK del humano:** está congelado con su huella SHA-256, `11c61af61fbeac399c3da6166b4680fbbfba38851ff858108d71be461e98b6e4`.
  - **Aparte:** va en el paquete `com.tabbie.waiter.e2e`, que `pruebas-en-dispositivo.sh` excluye cuando corre todas las pruebas. Sigue aparte cuando pase, porque sus datos y los de WS-c1 no pueden estar a la vez. Se corre con `bash android/scripts/e2e.sh`, que recrea la base.
  - **Fuera de la CI,** que no tiene emulador ni Firebase (DP-43): la CI solo compila `androidTest/`. Ajusta DP-94.

  Afecta a TK-09, TK-11 y TK-12.

## Decisiones tomadas en TK-05 (2026-12-10)

Fuente: decisión del humano sobre el change y el plan de `tk-05-eventos-y-consulta-periodica`.

- **DP-108 · El stream, sin tope de espera:** la conexión de eventos usa el cliente de DP-27 derivado con `newBuilder()`, con `callTimeout` y `readTimeout` en 0. No tiene heartbeat, así que el silencio no es un error, y con los 10 s del cliente base se cortaría sola. Comparte el despachador, las conexiones, el JWT y la falta de reintentos: no es otro cliente armado aparte. Conserva 10 s para conectarse.
- **DP-109 · El estado vive en los repositorios:** `RepositorioDeSalon` y `RepositorioDeCobros` son únicos en la app y exponen su estado. `Sincronizacion` observa la sesión: cuando la hay, abre los eventos y arranca las consultas; cuando se va o cambia, los corta y vacía el estado. Los ViewModels solo leen, así el contador de "Órdenes" anda con otra pantalla a la vista. Afecta a TK-09 y TK-14.
- **DP-110 · Una consulta a la vez por tipo, y el evento gana:**
  - Un evento que llega durante una consulta periódica la cancela y saca otra, con origen "evento". Si la que está en curso ya la pidió otro evento, termina y sale una más.
  - Un evento de solicitud cambia el estado en el momento, y ninguna T06 que salió antes lo pisa. Si todavía no respondió ninguna T06, no lo cambia: solo saca la T06 que trae la lista entera (DP-111).
  - T06 llega sin orden: lo que ya estaba conserva su lugar y lo nuevo va al final. Que venga en otro orden no es un cambio.
  - Si la consulta periódica trae el pedido antes que su evento, el origen es "consulta".
- **DP-111 · Lo que falla, hasta TK-06:** una consulta que falla conserva lo que había y espera a la siguiente; si todavía no había datos, la pantalla muestra el error o "sin conexión" y se recupera sola en la próxima. La conexión de eventos que se cae o es rechazada se anota y no se reabre. Afecta a TK-06, que la reemplaza: la reapertura es DP-119 y la pantalla sin datos ni conexión, DP-121.
- **DP-112 · T07 va de a una mesa por vez:** OkHttp admite 5 peticiones a la vez por host y la conexión de eventos ocupa una. Con seis mesas en paralelo, T05 esperaría en la cola hasta vencer sus 4 s: un corte falso.
- **DP-113 · Cómo se miden WS-c2 y WS-c3:**
  - Se comparan los relojes del emulador, de la máquina y del contenedor antes y después de cada repetición. La demora se corrige con esa diferencia y se le suma el margen de la comparación: lo que no se sabe cuenta en contra.
  - `MantenerAbiertaTest` inicia sesión y deja la app abierta; `android/scripts/medir-eventos.sh` corre los escenarios de a uno, con una pausa variable, y `cruzar-eventos.sh` cruza los dos registros por el ID.
  - El reloj de Docker Desktop se adelanta y se corrige de golpe cada unos 30 s: el script espera a esa corrección antes de cada repetición, y una que la agarra en medio no vale.
  - Una repetición que pasa de 2 s o que no llegó por evento hace fallar la tanda. No se descarta ninguna.
  - Va en el paquete `com.tabbie.waiter.medicion`, que `pruebas-en-dispositivo.sh` excluye cuando corre todas las pruebas.
- **DP-114 · La app guarda 4 s como máximo una conexión sin uso:** la réplica (Node) cierra a los 5 s la que no se usa, y OkHttp la guardaba 5 minutos. Con una consulta cada 5 s, a veces reusaba una recién cerrada y la consulta fallaba como si hubiera un corte, porque el cliente no reintenta (DP-27). Lo encontró la primera tanda de la medición. Afecta a TK-06: cada una de esas fallas podía mostrar el aviso de que no hay conexión.

## Decisiones tomadas en TK-06 (2026-12-11)

Fuente: decisión del humano sobre el change y el plan de `tk-06-aviso-y-reconexion`.

- **DP-115 · El sondeo cada 1 s y el aviso a los 6,5 s de la última respuesta (cambia DP-25):** con T05 cada 5 s, WS-c5 no se puede cumplir. Si el sistema no responde, la última respuesta pudo llegar hasta 5 s antes del corte, y ningún umbral deja el aviso entre los 5 y los 7 s.
  - **La cuenta con 1 s:** la última respuesta llega entre 1 s (más lo que tarda) antes del corte y el corte, así que el aviso, a 6,5 s de ella, sale entre 5,5 y 6,5 s después del corte.
  - **Un corte de 3 s no lo muestra:** el sondeo colgado vence a los 4 s, el siguiente responde, y faltan 1,5 s para el aviso.
  - **El vigilante:** el aviso lo marca un vigilante con su propio reloj, no el resultado de un sondeo, así un sondeo colgado no lo atrasa.
  - **T06 y T07** siguen cada 15 s y siempre al reconectar.
  - **Costo:** T05 sale 3600 veces por hora por tablet. El contrato no cambia.
  - Afecta a TK-06, TK-09 y TK-14.
- **DP-116 · Qué es un corte:** no recibir respuesta del sondeo, porque falló la red o venció el tope de 4 s.
  - Cualquier respuesta HTTP es comunicación, también un 401, un 500 o un cuerpo ilegible.
  - Solo cuenta el sondeo (T05, sea periódica, de un evento o de "volver a cargar"). T06, T07 y el stream no le hablan al Monitor.
  - Una consulta sin sesión o cancelada no cuenta para ningún lado.
- **DP-117 · Una consulta que falla no muestra el aviso:** el alcance de TK-06 decía "cuando falla una consulta", pero así un corte de 3 s lo mostraría, y WS-c6 lo prohíbe. Mandan los criterios: el aviso sale solo a los 6,5 s sin respuesta del sondeo.
- **DP-118 · La recuperación:** la primera respuesta del sondeo con el aviso a la vista lo quita. Esa T05 es la actualización de mesas al reconectar. Cobros corta la T06 y la ronda de T07 en curso, aunque estén colgadas, y las saca en el momento. La conexión de eventos se reabre en el momento.
  - Nada espera a una consulta colgada ni al próximo turno de 15 s.
  - **El peor caso ("no responde"):** el sondeo colgado vence a los 4 s de restablecida la comunicación, y todo queda anotado a 4 s + (N + 1)·δ, con N las mesas activas y δ lo que tarda una petición. Con seis mesas, cumple si δ ≤ 140 ms.
  - **"Sin red":** los sondeos fallan en el momento, así que la recuperación queda en 1 s + (N + 1)·δ.
  - Solo consulta: ninguna acción que cambia datos.
- **DP-119 · La conexión de eventos se reabre (ajusta DP-111):**
  - **Al mostrarse el aviso:** se cierra aunque no haya dado error (`motivo=corte-detectado`) y no se reabre mientras dure.
  - **Al volver la comunicación:** se reabre en el momento. "Volver" es la primera respuesta del sondeo después de uno sin respuesta, haya habido aviso o no.
  - **Si se cae sola con comunicación:** se reabre con espera creciente de 500, 1000 y 2000 ms, y 4000 ms de tope. La espera vuelve a 500 ms con cada apertura que responde 200.
  - **Con un 401:** no se reabre hasta que cambie la sesión, porque la renovación es de la ampliación.
  - **Una apertura que no responde en 4 s** cuenta como caída (`motivo=sin-respuesta`).
- **DP-120 · El registro al reconectar:** hay un origen nuevo, `reconexion`.
  - Con ese origen, mesas, solicitudes y cobros (una línea por mesa) se anotan siempre, aunque no hayan cambiado. Sin mesas activas, la línea es `cobros actualizados origen=reconexion cantidad=0`.
  - El aviso se anota con `aviso de sin conexion mostrado` y `aviso de sin conexion quitado`, con `origen=monitor`.
  - La conexión de eventos anota cada espera (`conexion de eventos en espera … espera=<ms>ms`) y cada reapertura (`origen=reconexion`).
- **DP-121 · `EstadoSalon.SinConexion` se va (cierra lo provisorio de DP-111):** sin datos y sin comunicación, el Salón sigue en "cargando", y el aviso del Monitor (`AvisoSinConexion`) aparece arriba, sobre cualquier estado. "Volver a cargar" queda solo para el error. Afecta a TK-09.
- **DP-122 · Cómo se prueban los cortes:**
  - **Sin red:** MockWebServer se cierra y se vuelve a levantar en el mismo puerto.
  - **No responde:** MockWebServer acepta y lee cada petición y no contesta nunca (`SocketEffect.Stall`), y lo retenido no se contesta ni al volver, que es el peor caso.
  - **En la suite (la CI):** la lógica y los bordes van con tiempo virtual, más dos pruebas cortas de punta a punta con el umbral acortado.
  - **Las repeticiones de WS-c5, WS-c6, WS-c7 y WS-c9:** corren en tiempo real en `com.tabbie.waiter.tiemporeal`, que solo corre con `-PtiempoReal` y no en la CI. Van en paralelo, cada una con su MockWebServer, y el corte cae a 0, 200, 400, 600 u 800 ms de la última respuesta de T05.
  - Una repetición que no cumple hace fallar la tanda. No se descarta ninguna.
- **DP-123 · El Monitor va con la sesión:** `Sincronizacion` lo arranca con la sesión y lo reinicia, sin anotar, cuando la sesión cambia o se va. La cuenta empieza al arrancar: si la primera T05 no responde en 6,5 s, aparece el aviso.

## Decisiones tomadas en TK-08 (2026-12-11)

Fuente: decisión del humano sobre el change y el plan de `tk-08-simulador-ordenes`. El detalle de cada una está en el `design.md` del change (D1).

- **DP-125 · T08 `PUT /orders/:id/send-to-kitchen`:** J + R (`admin`, `backoffice`, `waiter`), y 403 si el pedido es de otro restaurante o el usuario no tiene restaurante. `confirmed` → `in_kitchen` fija `sentToKitchenAt`; `pending` → `in_kitchen` no recalcula el total (C5, a propósito); `in_kitchen` o `canceled`, 409. Id no entero, 400; inexistente, 404. No lee body, no controla la sesión cerrada y no emite eventos. Responde 200 con el pedido en la forma de DP-75. Afecta a TK-12.
- **DP-126 · T09 `PUT /orders/:id/cancel`:** J, sin `@Roles`. Un rol distinto de `user` cancela en cualquier estado menos `canceled`, sin chequeo de restaurante (la fila T09 no lo pide; anotado junto a O2 en [seguridad.md](../../architecture/seguridad.md)). El comensal cancela solo `pending` o `confirmed` (`in_kitchen`, 409) de una sesión de la que forma parte (si no, 403). Ya cancelado, 409. `reason` en la raíz del body: si falta o viene vacío, "Cancelado por el cliente" (rol `user`, como [modelo-de-datos.md](../../architecture/modelo-de-datos.md)) o "El restaurante ha cancelado el pedido" (otros roles); si no es texto, 400. Fija `canceledAt` y recalcula el total (DP-77), sin revertir lo pagado (C6). Afecta a TK-09 y TK-12.
- **DP-127 · T11 `POST /table-sessions/:id/add-payment`:** J y `@Roles(admin, waiter, backoffice)` sin `RolesGuard` ni chequeo de restaurante: reproduce O2 (DP-50). Body `{amount, noTipAmount}`, con `amount` > 0 y `noTipAmount` entre 0 y `amount` (por defecto, `amount`), los dos con 2 decimales como máximo. En una transacción con la sesión bloqueada: `amountPaid += noTipAmount`, `tips += amount − noTipAmount` y un `payment` con `amount`, `'UYU'`, `'cash'`, `prepaid` falso y `userId` nulo. Rechazos: 400 si el cuerpo es inválido o si `noTipAmount` supera el total (en centavos, sin tolerancia, C8; corregido por DP-138); 409 con la sesión cerrada; 404 si no existe. Responde 201 con las columnas de la sesión, sin `users` ni `orders`. Afecta a TK-13 y TK-16.
- **DP-128 · La mesa saldada:** cuando `amountPaid ≥ total − 0.01`, se marcan `isPaid` y `paidAt` en los pedidos `confirmed` e `in_kitchen` sin pagar, y se borran de Redis, sin evento (C9), las solicitudes de la sesión: las claves `in-person-request:restaurant-<restaurante de la mesa>:*` cuyo JSON trae `tableSessionId` igual a la sesión, como número o como texto. Viven en un solo lugar (`saldarSiCorresponde` en `TableSessionModule`, `borrarSolicitudesDeSesion` en `PaymentModule`), y T12 los reusa en TK-13. Afecta a TK-13.
- **DP-129 · T14 `PATCH /table-sessions/close/:id`:** sin guard, reproduce O3 (DP-50). Fija `closedAt` y libera la mesa (`isBusy` falso, `activeSessionId` nulo); volver a cerrar una sesión cerrada reescribe `closedAt` y libera la mesa aunque tenga otra sesión activa (C13, a propósito). Borra las solicitudes de la sesión como DP-128. Responde 200 con la sesión, sin `users` ni `orders`; id no entero, 400; inexistente, 404. Afecta a TK-13 y TK-16.
- **DP-130 · `PUT /table-sessions/:id/request-help`:** J, sin body. Lo pide un usuario de la sesión, con cualquier rol. `requestingHelp` pasa a verdadero y ningún endpoint lo vuelve a falso (O1). Responde 200 con la sesión, sin `users` ni `orders`. Rechazos, en orden: 400 id, 404, 409 sesión cerrada, 403 fuera de la sesión.
- **DP-131 · SEG-c4 sin cambiar `/join` (ajusta DP-36):** un invitado ocupa la mesa por `/join`, la prueba siembra una sola fila en `table_session_users_user` con el usuario `waiterapp.usuario.r1@example.com` (rol `user`, restaurante 1), y ese usuario crea y confirma su pedido por HTTP con un JWT firmado por la prueba (DP-15). La otra mesa la ocupa `waiterapp.comensal@example.com` por `/join`. No necesita Firebase y corre en la CI.
- **DP-132 · El segundo mozo del simulador:** el cobro de otra tablet usa `JWT_OTRA_TABLET` si está; si no, inicia sesión como `waiterapp.mozo2.r1@example.com` con `accounts:signInWithPassword` de Firebase (`FIREBASE_WEB_API_KEY`, `CONTRASENA_MOZO2_R1`) y T01. Si falta una variable, termina con 1 y la nombra sin su valor. Ni el JWT, ni el ID token, ni la contraseña, ni la API key, ni la URL con `?key=` salen en stdout, stderr o el registro; los errores de Firebase nombran solo el método y el código. La prueba del inicio de sesión real es local (DP-43).
- **DP-133 · `--invitado <guestId>`:** en ESC-2, ESC-4, ESC-5 y ESC-7, el comensal entra con ese `guestId` (DP-72, DP-73; inválido, código 2). ESC-7 lo exige junto con `--pedido <id>`, admite `--motivo` y no llama a `/join`. Afecta a TK-09 a TK-12.
- **DP-134 · `cobro-otra-tablet`:** exactamente uno de `--monto X`, `--dejar-pagado X` o `--dejar-saldo X`, con hasta 2 decimales, calculado en centavos desde T05 de `--restaurante` (por defecto, el 1) con el JWT del segundo mozo; `amount` = `noTipAmount`. Si la mesa no está en T05 o el monto da 0 o menos, termina con error sin mandar T11. Sus líneas del registro llevan `comensal: null` y `mozo: {userId}`. Afecta a TK-09, TK-10 y TK-16.
- **DP-135 · ESC-8 sin escenario nuevo:** es `esc-2 --restaurante 22222222-2222-4222-8222-222222222222 --mesa <n> --productos 9`, porque el producto por defecto es del restaurante 1 y la réplica no tiene menú. Afecta a TK-09 y TK-11.
- **DP-136 · SEG-c1, SEG-c3 y SEG-c4:** viven en `replica/tests/seguridad/` y corren en la CI, con el restaurante 1 de los datos iniciales, haciendo por HTTP lo del comensal (las peticiones de ESC-1, ESC-2 y ESC-4), y dejan la base como la encontraron. Con `EVIDENCIA_DIR`, escriben `docs/evidencias/tk-08/seg-cN.md` con cada JWT cambiado por `[jwt]`; `evidencia-tk08` comprueba que la evidencia versionada no tiene JWT, que los emails son de `example.com` y que los tokens de MercadoPago son los de mentira.
- **DP-137 · `--dejar-saldo 0.01` ya salda la mesa:** con DP-128, un saldo de un centavo cuenta como saldada, y el scenario HU-02.h4 del simulador lo espera así: los pedidos quedan pagados con `amountPaid` en `total − 0.01`, y `--dejar-saldo 0` cobra el último centavo. Lo decidió el humano en la disputa entre ese scenario, que esperaba la mesa sin saldar, y el de T11 "Un saldo de $0,01 no deja la mesa saldada". Afecta a TK-10.
- **DP-138 · T11 se controla contra el total, no contra el saldo:** corrige DP-127. Como dicen 0007 y RA-5, T11 rechaza con 400 solo un `noTipAmount` mayor que el total; un cobro que deja `amountPaid` por encima del total se acepta, y la mesa queda saldada. La réplica no arregla la carrera que la app rodea (HU-05.h1, HU-05.h8). Los montos que no entran en `decimal(10,2)`, también después de sumarlos a `amountPaid` o `tips`, dan 400 y no 500. Lo decidió el humano sobre el hallazgo bloqueante de la revisión adversarial del PR #28. Afecta a TK-13 y TK-16.
- **DP-139 · Orden de bloqueos y fallo de Redis después del commit:** T08, T09 y T11 bloquean primero los pedidos y después la sesión, para que un envío o una cancelación y un cobro que salda la mesa no terminen en un deadlock (500). Si borrar las solicitudes de Redis falla después de guardar el cobro (T11) o el cierre (T14), la réplica lo anota en su registro y responde igual con éxito: un 500 con el cobro ya escrito invitaría a repetirlo (RNF-6, 0007), y las solicitudes vencen solas (contexto, 3.3). Ese fallo no se prueba por HTTP. Lo decidió el humano sobre la revisión adversarial del PR #28. Afecta a TK-13.

## Decisiones tomadas en TK-09 (2026-12-12)

Fuente: decisión del humano sobre el change y el plan de `tk-09-ordenes`. El detalle de cada una está en el `design.md` del change.

- **DP-140 · Qué lee la app de T05:** además de lo que ya leía, el `total` de la sesión (texto decimal, sin punto flotante) y, de cada pedido, sus ítems: `id`, `quantity`, `product.name`, `product.category` y la `description` de cada valor de `selectedOptions`. Todo con valores por defecto, así una respuesta sin esos campos no tira la consulta. No se declaran los campos de O4, ni `users`, `user`, `note` o `price`. Un ítem sin producto se muestra "Producto sin nombre"; uno sin producto, con la categoría nula, vacía o en blanco, o con la categoría "Otros", va al bloque "Otros", que es uno solo. Un pedido sin ítems se muestra como una fila "Pedido sin detalle" en ese bloque, sin cantidad. Afecta a TK-10 y TK-12.
- **DP-141 · El orden de "Órdenes":** las tarjetas, por número de mesa. Los bloques, por categoría en orden alfabético del español (`Collator` en fuerza primaria), con "Otros" al final y una sola vez (una categoría que se llama "Otros", sin mayúsculas ni tildes, se junta con él); se agrupan por el texto exacto, sin los espacios de alrededor. Las filas, por pedido y por ítem; las opciones, por la opción elegida y por el valor, unidas con " · ". Una fila por ítem: dos ítems iguales no se juntan.
- **DP-142 · Qué mesa va en cada pestaña:** "Pendientes" tiene las mesas con algún pedido `confirmed` (con esos pedidos) y las que no tienen ningún pedido vivo (sin pedidos, todos cancelados o de estados que la app no conoce), con "Sin pedidos". "Ingresadas", solo las que tienen algún pedido `in_kitchen`. Un pedido de la pestaña sin ítems no deja la tarjeta en "Sin pedidos": se ve como "Pedido sin detalle". Con mesas ocupadas y "Pendientes" vacía, el estado vacío dice "No hay pedidos pendientes" · "Los pedidos que confirmen los comensales aparecen acá." (guía, 6.3). La pestaña elegida vive en el ViewModel de "Órdenes" y arranca en "Pendientes".
- **DP-143 · El total en TK-09:** Salón lee el `total` de cada mesa y HU-02.h8 lo comprueba en el estado del Salón: en el dispositivo, por un `@EntryPoint` de Hilt que existe solo en la variante de depuración. La tarjeta lo dibuja desde TK-10.
- **DP-144 · Los tests del dispositivo que cambian:** WS-c1 mira la grilla de "Órdenes" (`grilla-mesas`) en lugar de la lista sin diseño. SEG-c7 de la demo comprueba que el mozo sigue en el inicio de sesión (`campo-email` a la vista) y que la navegación principal no aparece, porque "la lista no existe" pasaría siempre.
- **DP-145 · Cómo se corta la comunicación en el emulador:** "sin red", con el modo avión desde el shell de la instrumentación (`cmd connectivity airplane-mode`); la vuelta se cuenta desde que una petición por `nc` a la réplica, cada 200 ms, vuelve a tener respuesta. "Sin respuesta", con `docker pause` de la réplica desde la máquina: la conexión se acepta y no responde; el corte y la vuelta se cuentan desde la hora del dispositivo que la máquina anota justo antes de `docker pause` y de `docker unpause`, y en esta forma no hay pedido nuevo durante el corte, porque la réplica en pausa tampoco le responde al simulador. El aviso se acepta entre 5 y 8 s del corte, y los dos tiempos quedan en la evidencia. Comprobado el 2026-12-12 en el emulador de 8".
- **DP-146 · La tarjeta en piezas de `comun/ui/componentes/`:** `TarjetaDeMesa` (cabecera con "Mesa N", color y accesorios que suman TK-10 y TK-12), `SeccionDePedidos` ("Pedidos" y "Sin pedidos"), `BloqueDeCategoria`, `FilaDePedido` (con la cantidad nula para "Pedido sin detalle"), `BarraLateral` con `ItemDeBarraLateral`, y `FranjaDePestanas` con `Pestana`. "Órdenes" las arma en `TarjetaDeOrdenes`; "Pagos" las reusa en TK-14.
- **DP-147 · "Pagos" hasta TK-14:** el ítem de la barra se puede tocar y queda activo, y la pantalla muestra un estado vacío provisorio: "Pagos todavía no está disponible" · "Por ahora, sigue las mesas en Órdenes.". Ese texto no entra en la guía: lo reemplaza TK-14.
- **DP-148 · Las capturas de "Órdenes":** un `@Preview` por estado a 960 × 600 dp y, para O-01 a O-07 y O-11, otro a 1280 × 800 dp (sufijo `Referencia`), que `CapturasTest` captura a su tamaño; las referencias que ya existían no cambian. El de O-06 muestra las mesas 5, 6 y 7, porque un `@Preview` no se desplaza. En el emulador, O-03, O-04, O-06, O-07 y O-11 a 1280×800 y a 1920×1200 (con `wm size` y `wm density`), sacadas mientras una prueba del dispositivo espera algo en pantalla. O-01, O-02 y O-05, solo el `@Preview`: la carga dura unos 200 ms después de iniciar sesión, y un error que no sea un corte o un pedido en cocina no se provocan sin tocar la réplica. Van en `docs/evidencias/tk-09/capturas/`, al lado de su maqueta.
- **DP-149 · Las pruebas de "Órdenes" en el dispositivo:** `OrdenesDispositivoTest` (HU-02.h1, h6 sin red y sin respuesta, h7 y h8) no entra en "todas las pruebas" del dispositivo. La corre `scripts/ordenes-en-dispositivo.sh`: recrea la base con `local.env`, prepara los datos de cada método con el simulador, borra los datos de la app y corre un método por vez. La prueba y la máquina se avisan con archivos en `/data/local/tmp/`, y los ids salen del registro del simulador. Las esperas tienen tope (30 s en h1 y h8; 5 s para la vuelta en h6) y se miden con el reloj del dispositivo. La evidencia queda en `docs/evidencias/tk-09/`.

## Decisiones tomadas en TK-07 (2026-12-12)

Fuente: decisión del humano sobre el change y el plan de `tk-07-cliente-de-acciones`. El detalle de cada una está en el `design.md` del change.

- **DP-150 · Un solo envío por acción:** OkHttp manda una segunda vez un `POST` ante un 307, un 308 o un 503 con `Retry-After: 0`, aunque `retryOnConnectionFailure` esté apagado. Ante un 301, un 302 o un 303 lo manda como `GET` ([sonda](../../evidencias/tk-07/repeticiones-de-okhttp.md)).
  - **La guardia:** en el cliente HTTP único, para toda petición que no es `GET` ni `HEAD`, deja salir un solo envío a la red. Si OkHttp intenta otro, por cualquier causa, no sale, y la acción termina rechazada con el código de la primera respuesta.
  - **Las consultas no cambian, ni el canje (T01):** el canje no cambia datos, y OkHttp lo sigue como antes de TK-07.
  - **Un solo cliente:** `UnSoloClienteTest` falla si una fuente arma otro `OkHttpClient`, deriva uno con `newBuilder()` fuera de `ClienteHttp` o toca sus interceptores.
  - Afecta a TK-12, TK-15 y TK-16.
- **DP-151 · Lo que devuelve una acción:** cada petición termina de una de cuatro formas:
  - **hecha**, con su valor;
  - **rechazada**, con el código HTTP;
  - **sin respuesta**, a los 10 s;
  - **fallida**, con su motivo.

  La acción devuelve además lo que encontró la actualización de mesas y de solicitudes. Sin respuesta y fallida significan lo mismo para el mozo: la app no sabe si se registró (0007). Una acción de varias peticiones (DP-32) las manda en serie y se actualiza una sola vez, al final. Un aviso `alActualizar` le dice a la pantalla cuándo pasar a "Actualizando…" (guía, sección 4.1).

  **Si quien llama cancela la acción** (o vence un tope suyo), no es "sin respuesta": el registro anota `resultado=cancelada` y `accion cancelada`, no se actualiza y la cancelación sale hacia quien llama. Lo mismo vale para el tope de una consulta (`consultaConTope`): solo su propio tope es "sin respuesta". Afecta a TK-12, TK-15 y TK-16.
- **DP-152 · Cuánto tarda una acción:**
  - cada petición, 10 s (DP-26);
  - la actualización, T05 y T06 a la vez, cada una con su tope de 4 s;
  - una acción de una petición termina en 14 s como mucho desde que se manda;
  - con la revisión previa de cada historia, que es otra T05, son 18 s como mucho del toque al resultado.

  Si la actualización no responde, la acción termina igual. Afecta a TK-12, TK-15 y TK-16.
- **DP-153 · La actualización antes de terminar:**
  - **Las mesas:** `RepositorioDeSalon.consultarMesas`, sin cambiarla. Su T05 le informa al Monitor como cualquier sondeo (DP-116).
  - **Las solicitudes:** `RepositorioDeCobros.actualizarSolicitudes`.
  - **El registro:** el origen nuevo `accion`.
  - **El Monitor:** las peticiones de una acción no le informan.
  - **Dos T06 cruzadas:** cada T06 toma un número al salir, y la respuesta de una que salió antes que otra ya aplicada se descarta. La acción devuelve lo que quedó en el estado.
  - **Si la sesión cambia durante la actualización,** se corta antes de aplicar nada y devuelve sin sesión en las dos (PA-2).

  Afecta a TK-12, TK-15 y TK-16.
- **DP-154 · Cómo se prueba WS-c11:**
  - **T11:** se declara solo en una interfaz de Retrofit de la prueba, armada con el cliente de la app. `ApiTabbie` no la tiene hasta HU-05.
  - **En la suite:** cada forma una vez, con MockWebServer, y los bordes en tiempo virtual.
  - **En tiempo real, fuera de la CI (DP-122):** las 10 repeticiones de cada forma, con la tabla y los registros en `docs/evidencias/tk-07/`.

## Decisiones tomadas en TK-13 (2026-12-12)

Fuente: decisión del humano sobre el change y el plan de `tk-13-simulador-pagos`, que aprobó las propuestas para los huecos del contrato de T12, T13 y su evento, y las del simulador. El contexto no los fijaba y el código de Tabbie no se leyó (0010). El detalle de cada una está en el `design.md` del change (D1).

- **DP-155 · T12 `POST /table-sessions/:id/pay`:** J y `@Roles(admin, waiter, backoffice)` sin `RolesGuard` ni chequeo de restaurante: reproduce O2 (DP-50). Acepta los diez campos de la fila T12 y usa `paymentRequestId` (texto no vacío), `userId`, `amount` y `noTipAmount` (como T11, DP-127), `method` (texto, guardado tal cual; si falta, `null`) y `prepaid` (booleano; si falta, falso). En una transacción, con los pedidos y después la sesión bloqueados (DP-139): `amountPaid += noTipAmount`, `tips += amount − noTipAmount` y un `payment` con `method`, `prepaid` y `userId`; si queda saldada, marca los pedidos (DP-128) y, solo si `prepaid` es falso, borra las solicitudes de la sesión (contexto, 3.3). Después del commit borra la solicitud confirmada, sin evento (C9). El tope contra el total y el rango de `decimal(10,2)` son los de T11 (DP-138), por analogía. Un `userId` que no es número ni texto (`true`, un arreglo, un objeto o `null`), o que pasado por `Number()` no es un entero positivo de un usuario existente (un texto vacío da 0), da 400 sin escribir. Responde 201 con la sesión sin `users` ni `orders`. Afecta a TK-15.
- **DP-156 · C11 a propósito:** si falta `userId`, o si es un texto con `Number(userId)` `NaN` (`"guest"`), T12 escribe `amountPaid` y `tips`, hace commit y responde 400; no inserta el `payment`, no marca pedidos y no borra la solicitud. Afecta a TK-15.
- **DP-157 · T12 con una solicitud que ya no está:** cobra igual, porque confirmar no revisa que la solicitud siga existiendo (RA-5, 0007). La app lo rodea revisando T06 antes de confirmar (HU-07.h2). Afecta a TK-15.
- **DP-158 · Lo que T12 no construye:** `order`, `orderIds` y `lineItemIds` se aceptan y no se usan, y `sessionId` tampoco (la sesión es la de la ruta). Los pedidos se marcan pagados solo al saldar la mesa: no "por usuario", "por `orderIds`" ni "por `lineItemIds`" (contexto, sección 4), porque el contexto no fija cómo, la app no los manda y ningún criterio los pide. Es una diferencia conocida con Tabbie (DP-48), y C6 no la rodea: la app decide si un pedido tiene algo cobrado por su `isPaid` y su `quantityPaid` (C6), y un T12 parcial deja el pedido con `isPaid` 0 y `quantityPaid` 0 en la réplica, mientras que en Tabbie, "por usuario", quedaría pagado. Por eso, contra la réplica no se puede provocar un pedido con algo cobrado sin saldar la mesa, y el caso "parcialmente" de HU-12.c2 y el de HU-12.h3 con un cobro parcial (ampliación) no se pueden probar con cobros parciales: se prueban con la mesa saldada, o se construye "por usuario" cuando el humano fije su regla. Afecta a TK-15 y a HU-12.
- **DP-159 · T13 `DELETE /payments/in-person-requests/:requestId`:** J + R (`admin`, `waiter`, `backoffice`); usuario sin restaurante, 403 (como DP-81). Busca solo en `in-person-request:restaurant-<restaurante del usuario>:<requestId>`, con un solo `DEL`: si no borró nada (inexistente, vencida, ya eliminada o de otro restaurante), 404 sin evento; así dos tablets que eliminan a la vez reciben 200 y 404 y sale un solo evento. Responde 200 con `{requestId, restaurantId}`, el `data` del evento. Afecta a TK-14 y TK-15.
- **DP-160 · `in-person-payment-request-deleted`:** `data` = `{"requestId": "<id>", "restaurantId": "<uuid>"}`, al restaurante de la solicitud. Solo lo emite T13 (C9). Afecta a TK-14 y TK-15.
- **DP-161 · ESC-6:** el escenario `esc-6`, con las opciones de `esc-5`, que manda la solicitud con `userId: "guest"` y el mismo `userName` que ESC-5: la app identifica la solicitud por `userId` (TK-14). Afecta a TK-14 y TK-15.
- **DP-162 · Eliminar y cerrar desde otra tablet:** `eliminar-otra-tablet --mesa <n> [--solicitud <id>]` (T13 en el restaurante del segundo mozo, sin `--restaurante`; sin `--solicitud`, la única solicitud de la mesa en T06; con ninguna o con varias, código 1 sin eliminar; con `--solicitud`, lee T06 antes y, si la trae de otra mesa, código 1 sin eliminar) y `cerrar-otra-tablet --mesa <n>` (T14 sobre la sesión activa de T05; mesa libre, código 1 sin cerrar), con el segundo mozo de DP-132. Sus líneas del registro llevan `comensal: null`, `mozo: {userId}`, y el `requestId` o el `tableSessionId`. Afecta a TK-14 a TK-16.
- **DP-163 · SEG-c2:** vive en `replica/tests/seguridad/seg-c2.test.ts` y corre en la CI, con JWT firmados por la prueba, en la mesa 5 del restaurante 1, haciendo por HTTP lo de ESC-1, ESC-2 y ESC-5; deja la base y Redis como los encontró. Con `EVIDENCIA_DIR`, escribe `docs/evidencias/tk-13/seg-c2.md`, y `evidencia-tk08` la revisa con las mismas reglas que las de TK-08 (DP-136).
- **DP-164 · Los escenarios de TK-13 en la suite del simulador:** `simulator/test/pagos.test.ts` corre al final, después de `restaurante-2.test.ts`, y empieza cerrando la mesa 8 del restaurante 1 con `cerrar-otra-tablet`, para seguir en esa mesa libre sin cambiar lo que suponen los archivos anteriores.

## Decisiones tomadas en TK-12 (2026-12-13)

Fuente: decisión del humano sobre el change y el plan de `tk-12-mandar-a-cocina`. El detalle de cada una está en el `design.md` del change.

- **DP-165 · Dónde viven las reglas comunes de las acciones:**
  - **En `comun/acciones/`:** `ReglasDeAcciones` es el componente Acciones. Toma la clave al tocar, hace la revisión previa que le da la acción, manda con `ClienteDeAcciones.ejecutar` y deja el aviso de resultado.
  - **`ClienteDeAcciones` no cambia.**
  - **Cada acción sigue en su funcionalidad:** "Mandar a cocina" en `salon/`; confirmar, eliminar y cerrar en `cobros/`.

  Revisa lo que decía `estructura.md`, que dejaba la revisión previa y el bloqueo en cada funcionalidad. Afecta a TK-12, TK-15 y TK-16.
- **DP-166 · Dónde corre una acción:**
  - **En un alcance de la app** (`SupervisorJob` en el hilo principal), no en el `viewModelScope` de una pantalla. Hoy el ViewModel de "Órdenes" es de la actividad: pasar a "Pagos" no lo limpia, pero cerrar la actividad sí, y lo haría una navegación con un ViewModel por sección.
  - **Si cambia la sesión,** las acciones en curso se cancelan y se vacían estados y avisos (PA-2).

  Afecta a TK-12, TK-15 y TK-16.
- **DP-167 · El bloqueo:**
  - **Va por clave,** la acción y su objetivo: la mesa, o la solicitud.
  - **Se toma al tocar,** antes de la revisión previa y sin suspender, y se libera recién cuando termina la actualización posterior.
  - **Las demás mesas** siguen disponibles.

  Afecta a TK-12, TK-15 y TK-16.
- **DP-168 · La revisión previa de "Mandar a cocina" y qué manda** (completa DP-31):
  - **"Lo que el mozo veía"** son los pedidos `confirmed` de la tarjeta tal como estaba dibujada al tocar.
  - **La revisión** es una T05:
    - si no responde, no manda nada y avisa el envío fallido;
    - si la mesa ya no está (por número y sesión) o no le queda nada para mandar, avisa al pie sin mandar nada.
  - **Un `PUT` por pedido,** aunque la T05 de la revisión traiga el mismo pedido dos veces (revisión adversarial del PR #32).
  - **T08** va en `ApiTabbie` sin `@Body` y devuelve `Unit`: la respuesta no se lee.

  Afecta a TK-12.
- **DP-169 · El resultado se dice con lo que encontró la actualización:**
  - **Un pedido no se mandó** si después de actualizar no está `in_kitchen`. Si la actualización falló, cuenta el que no salió `Hecha`.
  - **Si la tarjeta sigue en "Pendientes",** el aviso va en la tarjeta:
    - envío fallido, si no se mandó ninguno;
    - a medias, si se mandaron algunos;
    - información, si llegó un pedido nuevo.

    Un error tapa la información.
  - **Si la tarjeta sale de "Pendientes",** el aviso va al pie.
  - **El aviso final es el del desenlace:** si no hay ninguno, se quita el que haya puesto el paso a "Actualizando…".
  - **El aviso es de la mesa tal como estaba al tocar,** con su `sesionDeMesaId`: si vuelve otro grupo a la misma mesa, su tarjeta no lo muestra. Lo anota `MandarACocinaViewModel` al tocar, y la clave sigue siendo el número de mesa (revisión adversarial del PR #32).

  Afecta a TK-12.
- **DP-170 · Textos nuevos:** "1 pedido de la mesa %d no se mandó a cocina." / "%d pedidos de la mesa %d no se mandaron a cocina.", al pie, para el envío a medias que deja la mesa sin pedidos `confirmed` (por ejemplo, el rechazado lo canceló el comensal). Entran en la guía, secciones 5.1 y 6.3. Los textos de "Órdenes" van en `res/values/strings_ordenes.xml`. Afecta a TK-12.
- **DP-171 · El aviso de resultado como componente:**
  - **`AvisoEnTarjeta` y `AvisoAlPie`,** en `comun/ui/componentes/`. En la tarjeta hay tres tipos: error, éxito e información.
  - **Los tiempos los maneja `ReglasDeAcciones`:**
    - el aviso al pie dura 6 s, y uno nuevo lo reemplaza;
    - el de éxito en la tarjeta, 4 s;
    - los de error e información quedan hasta la próxima acción sobre esa tarjeta.
  - **Sin colores nuevos.** El único dibujo nuevo es `ic_info`.

  Afecta a TK-12, TK-15 y TK-16.
- **DP-172 · El punto de espera de la variante de depuración:**
  - **`main` declara `PuntoDeEsperaDePrueba`,** opcional en Hilt (`@BindsOptionalOf`).
  - **`src/debug/` lo implementa con `EsperaArmable`,** que una prueba del dispositivo arma por un `@EntryPoint` (como DP-143). Frena la primera acción entre su revisión previa y su primer envío, hasta que la sueltan o hasta 30 s, y se desarma sola.
  - **Fuera de la variante de depuración** no existe.

  Afecta a TK-12, y sirve para TK-15 y TK-16.
- **DP-173 · Las pruebas de "Mandar a cocina" en el dispositivo:**
  - **`MandarACocinaDispositivoTest`** tiene `h2` (ESC-7 cancela un pedido con la acción frenada, y la réplica lo rechaza con 409), `h5` (dos toques) y `o13`, `o14` y `o16` (capturas).
  - **La corre `scripts/cocina-en-dispositivo.sh`,** como DP-149:
    - recrea la base con `local.env` por método y prepara los pedidos de la mesa 4 con ESC-2;
    - hace de máquina con archivos `tabbie-cocina.*` en `/data/local/tmp/`;
    - saca las capturas que pide la prueba;
    - deja la evidencia en `docs/evidencias/tk-12/`.

  HU-04.c1 en el dispositivo es el E2E del flujo principal. Afecta a TK-12.
- **DP-174 · Las capturas de TK-12:**
  - **Un `@Preview` por estado** de O-12 a O-16, a 960 × 600 dp y con `Referencia` a 1280 × 800 dp, y uno por tipo de aviso.
  - **Las referencias de TK-09 con tarjetas de "Pendientes" se vuelven a grabar,** porque suman "Mandar a cocina", como O-04.
  - **En el emulador,** a 1280×800 y a 1920×1200: O-12, O-12b, O-13, O-14, O-16 y el aviso al pie del envío a medias.
  - **O-15 en la tarjeta va solo como `@Preview`:** un pedido que la réplica rechaza y que sigue `confirmed` no se provoca sin tocar la réplica.

  Afecta a TK-12.

## Decisiones tomadas en TK-11 (2026-12-13)

Fuente: decisión del humano sobre el change y el plan de `tk-11-inicio-de-sesion`, que aprobó las propuestas para cada pregunta del plan. El detalle de cada una está en el `design.md` del change.

- **DP-175 · Las pruebas del dispositivo arrancan sin sesión:** la regla `SinSesionGuardada` de `androidTest/` llama a `RepositorioDeSesion.descartar()`, por un punto de entrada de Hilt de `app/src/debug/`, antes de abrir la actividad; la usan WS-c1, SEG-c7 y `MantenerAbiertaTest`. `e2e.sh` y `ordenes-en-dispositivo.sh` siguen con `pm clear`, y el E2E no cambia. `pruebas-en-dispositivo.sh` no borra los datos: HU-01.h3 necesita la sesión entre dos invocaciones (D1). Afecta a cada ticket con pruebas en el dispositivo que inician sesión.
- **DP-176 · La sesión, cifrada detrás de `Cifrador`:** AES-256-GCM con una clave del Android Keystore (alias `tabbie-sesion`) y un IV nuevo en cada escritura; el archivo `files/datastore/sesion.cifrada` va cifrado entero. Las pruebas locales usan un `Cifrador` falso (Robolectric no tiene el Keystore); en el dispositivo se prueban el cifrador y el archivo real de la DoD de PA-3 (D2).
- **DP-177 · Sesión vencida al reabrir:** con `exp` igual o anterior a la hora del `Clock`, Sesión borra la sesión guardada, cierra Firebase y muestra el inicio de sesión. La renovación sigue en la ampliación (D3).
- **DP-178 · Mientras se lee la sesión guardada:** el estado `Leyendo` dibuja solo el fondo, sin el inicio de sesión ni la operación. La lectura y el descarte van con un mismo `Mutex`, y la lectura no hace nada si el estado ya cambió (D3).
- **DP-179 · Sin rastros:** el rol se controla antes de guardar nada, también en memoria. Cualquier fallo después de que Firebase inició sesión cierra la sesión de Firebase: también un fallo de Firebase mismo (sin conexión o sin ID token después de iniciar), el canje cancelado mientras espera y una apertura de la app sin sesión guardada (revisión adversarial del PR #33). En el dispositivo, `run-as` comprueba que el archivo de la sesión no existe o tiene 0 bytes y que `shared_prefs/` no tiene el usuario de Firebase, sin mostrar el contenido (D4).
- **DP-180 · El `testTag` en el campo editable:** `CampoDeTexto` y `CampoDeContrasena` suman `modificadorDelCampo` y `accionesDeTeclado`, y el aviso de la guía (sección 4.10) entra como `AvisoEnBloque`, por ahora en su variante de error (D5). Afecta a TK-12.
- **DP-181 · `sesion-en-dispositivo.sh` y la cuenta que no es de mozo:** `SesionDispositivoTest` corre por pasos, con `pm clear` y `am force-stop` entre métodos, sobre la base recién cargada con ESC-1 en la mesa 1 del restaurante 1 y ESC-8 en las mesas 3 y 4 del restaurante 2. La cuenta que no es de mozo sigue el camino de DP-101: `CONTRASENA_USUARIO_R1` y `EMAIL_USUARIO_R1` (por defecto, `waiterapp.usuario.r1@example.com`), como los argumentos `contrasenaUsuario` y `emailUsuario` (D8).
- **DP-182 · Una sesión ilegible o que no se pudo escribir:** la ilegible (por ejemplo, sin la clave del Keystore, o con cualquier error del Keystore al descifrar, también una `RuntimeException`) se borra y se ve el inicio de sesión. Si no se pudo escribir, el mozo entra igual, con la sesión en memoria, y el registro lo anota (D3).
- **DP-183 · El formulario en el ViewModel:** email, contraseña, envío y aviso, con un `toString` sin la contraseña. "Entrar" se habilita con el email no en blanco y la contraseña no vacía; el email va sin espacios a los lados; "no es mozo" vacía los campos (I-06) y los demás avisos los conservan; la tecla "Ir" hace lo mismo que "Entrar" (D6).
- **DP-184 · Las capturas de I-01 a I-07:** las sacan los métodos de `SesionDispositivoTest` con `sesion-en-dispositivo.sh --capturas 1280|1920`; I-03, con la réplica pausada; I-07 no tiene `@Preview`, porque Robolectric no dibuja el teclado del sistema (D9).

## Decisiones tomadas en TK-14 (2026-12-13)

Fuente: decisión del humano sobre el change y el plan de `tk-14-pagos-solicitudes`, y sobre las capturas y las pruebas en el dispositivo. El detalle de cada una está en el `design.md` del change (D1 a D13).

- **DP-185 · Las solicitudes de MercadoPago:** una solicitud es de MercadoPago si su `method` es `Mercadopago` comparado sin mayúsculas (C10) o si su `requestId` empieza con `mp-` (contexto, 3.3); cualquiera de las dos alcanza. No se ve en "Pagos" ni se cuenta en el indicador (DP-38). El filtro va en lo que se ve, no en `LectorDeSolicitudes`: TK-15 puede eliminarlas y HU-13 las muestra.
- **DP-186 · El comensal:** está identificado si su `userId`, como texto, es un entero en base 10 mayor que cero escrito solo con dígitos (sin espacios ni signo `+`); si no (`"guest"`, `"0"`, `"-1"`, `"1.5"`, `" 12"`, `""` o ausente), es "Comensal sin identificar" aunque traiga `userName` (C11, DP-161). El nombre se lee de `userName`, opcional; identificado sin nombre, con el nombre en blanco o con un nombre que contiene `@` (puede ser un email, y el comensal escribe `userName` sin validar, O3), "Comensal sin nombre", texto nuevo de la guía (6.3). `SolicitudDeCobro.toString()` no incluye el nombre (DP-84, PA-6). Afecta a TK-15.
- **DP-187 · Monto, propina y medio de pago:** el monto grande es `noTipAmount`, o `amount` si no viene; "Propina $ X" solo si `amount − noTipAmount` > 0. `Cash` es "Efectivo" y `POS` es "POS", sin mayúsculas (C10); otro valor va tal cual. Un solo formateador, `formatearMonto` en `comun/ui/`: `$` + U+00A0, miles con punto, coma decimal, siempre dos decimales, `HALF_UP`, sin depender del idioma del sistema (guía, 6.1). Afecta a TK-15 y TK-16.
- **DP-188 · Qué se ve y qué cuenta el indicador:** una tarjeta por mesa activa del Salón, por número, con las solicitudes de T06 cuyo `tableSessionId` es el de esa mesa, sin las de MercadoPago. El indicador es el conteo de lo que se ve, con una sola función (`estadoPagos` y `cantidadDeSolicitudes`): la pantalla y la insignia no pueden contar distinto. Una solicitud de una sesión que todavía no está en el Salón no se cuenta hasta que su mesa aparece. **Hueco del contrato:** HU-06.c2 pide las solicitudes de la más antigua a la más nueva, pero T06 llega sin orden (un `SCAN` de Redis) y no trae fecha; la app conserva el orden de llegada y, en la primera carga, el de T06. Se resuelve con el backend real (revisión adversarial del PR #34).
- **DP-189 · Los estados de "Pagos":** Salón en carga, error o sin mesas da carga, error o vacío. Con mesas, sin respuesta de T06 o con la última cortada da carga; con una T06 que falló sin datos y sin ser un corte (HTTP o cuerpo ilegible), error (`EstadoDeCobros.errorSinDatos`, que la primera T06 buena quita); con datos, con datos. Un corte después de un error vuelve a carga: el corte pone `errorSinDatos` en falso (revisión adversarial del PR #34). "Volver a cargar" llama a `RepositorioDeSalon.volverACargar()` y a `RepositorioDeCobros.volverACargar()`, que solo actúa con `errorSinDatos` y adelanta la T06: es una consulta que pide el mozo, no un reintento (0007).
- **DP-190 · "Confirmar pago" y "Eliminar" hasta TK-15:** se ven disponibles y tocarlos no hace nada. La solicitud sin comensal se dibuja entera en TK-14, como P-05: `person_off`, "Comensal sin identificar", la explicación de DS-26 y "Confirmar pago" deshabilitado. La regla de RF-25 como comportamiento (no mandar T12 sin comensal, HU-07.h5) es de TK-15. Afecta a TK-15.
- **DP-191 · La tarjeta de "Pagos", sin "N comensales" ni pie:** "N comensales" no va porque Salón no lee los comensales de T05 (DP-140) y la cabecera de comensales es de TK-10; el pie (lo pagado, lo pendiente y "Cerrar mesa") es de TK-16. Las dos diferencias con P-04, P-05 y P-12 se declaran en las capturas. Afecta a TK-10 y TK-16.
- **DP-192 · El vencimiento corto de HU-06.h4:** el script recrea solo la réplica con la variable del shell por encima de `local.env`, sin tocar el archivo: `REDIS_EXPIRATION_TIME=60 docker compose --env-file replica/entornos/local.env up -d --no-deps --wait replica` (`VENCIMIENTO_S`, 60 por defecto), y al terminar la recrea sin la variable. La solicitud tiene que dejar de verse antes de su vencimiento más 30 s. Son 60 s y no 20 s porque `PagosDispositivoTest` lee el vencimiento antes de instalar la app e iniciar sesión, que tarda más de 20 s.
- **DP-193 · Las pruebas de "Pagos" en el dispositivo:** `PagosDispositivoTest`, en el paquete `com.tabbie.waiter.pagos` de `androidTest/` y excluido de "todas las pruebas" como `ordenes`, lo corre `android/scripts/pagos-en-dispositivo.sh` con el protocolo de DP-149 (hace `down -v` con `local.env` antes de cada método). HU-06.h1 con 5 repeticiones y el método de relojes de DP-113; HU-06.h3 con el simulador como la tablet A (`eliminar-otra-tablet`, DP-162); HU-06.h5 sin red, por modo avión (DP-145); P-01 con Redis en pausa. La evidencia va en `docs/evidencias/tk-14/`, sin Logcat entero (DP-96).
- **DP-194 · Las capturas de "Pagos":** un `@Preview` por estado a 960 × 600 dp y otro, con el sufijo `Referencia`, a 1280 × 800 dp (DP-148). En el emulador, a 1280×800 y a 1920×1200: P-01, P-03, P-04, P-05, P-12 y las dos de HU-06.h3. P-02 solo como `@Preview`, porque un error que no es un corte no se provoca sin tocar la réplica.

## Decisiones tomadas en TK-10 (2026-12-14)

Fuente: decisión del humano sobre el change y el plan de `tk-10-tarjeta-y-cronometro`, y sobre los tests de tickets anteriores que el cambio rompía. El detalle de cada una está en el `design.md` del change (D1 a D10).

- **DP-195 · Qué lee la app de T05:** amplía DP-140 con el mismo criterio, todo con valores por defecto. De la mesa, `restaurant` con solo los tres umbrales; de la sesión, `amountPaid` (con `Monto`), `createdAt`, `requestingHelp` (un `null` es `false`) y `users[].name`; de cada pedido, `confirmedAt`. Nunca `email` ni el resto de `restaurant` (PA-5). Las fechas se leen con `OffsetDateTime.parse`, y una ilegible queda nula sin tirar la consulta; un `amountPaid` ilegible la tira, como `total`. El `toString()` de los comensales, en red y en Salón, no lleva los nombres (DP-84). Afecta a TK-15 y TK-16.
- **DP-196 · Los comensales:** la cantidad son todos los usuarios de la sesión; los nombres que se muestran son los que, recortados, no quedan vacíos y no tienen `@` (la regla de DP-186), en el orden de T05, y se filtran en Salón. "1 comensal · Ana", "N comensales · Ana, Beto" o, sin nombres para mostrar, "N comensales"; con cero usuarios, la fila no va. Cierra la parte de TK-10 de DP-191.
- **DP-197 · El cronómetro:** cuenta desde el `confirmedAt` más antiguo de los pedidos confirmados y en cocina, nunca de uno cancelado (HU-02.h3); sin ninguno, no hay píldora y la cabecera queda en el nivel 0. Segundos truncados; un tiempo negativo (la tablet atrasada) es "00:00" en el nivel 0. `mm:ss` hasta 59:59 y `h:mm:ss` desde una hora.
- **DP-198 · Los umbrales:** "superó" es estrictamente mayor (guía, 5.2): con 60 s, 60 s es el nivel 0 y 61 s el 1. Cada umbral se evalúa por separado y gana el más alto superado, así unos umbrales desordenados no hacen volver al amarillo. Los que faltan valen 300, 420 y 600 s (el valor por defecto de la columna); uno en 0 o negativo no cuenta.
- **DP-199 · La ocupación:** minutos truncados desde el `createdAt` de la sesión: "Ocupada hace menos de 1 min" con menos de 60 s o un tiempo negativo, "Ocupada hace 25 min" y, desde una hora, "Ocupada hace 1 h 05 min". Sin `createdAt`, la fila no va. Saldada o sin cronómetro, sigue.
- **DP-200 · Un solo tic por pantalla:** `SalonViewModel.ahora` (`StateFlow<Instant>`, `WhileSubscribed`) emite la hora del `Clock` al suscribirse y en cada cambio de segundo. `PantallaOrdenes` la recibe como lectura diferida, `ahora: () -> Instant?`, y solo la cabecera la lee: el color se aplica al dibujar, con una transición de 300 ms, y el pie no se recompone con el tic. El nivel 3 alterna de fase en los segundos impares, así todas las tarjetas parpadean juntas (DS-21). Cifras tabulares, para que la píldora no cambie de ancho.
- **DP-201 · La mesa saldada y los montos:** saldada si `amountPaid` (0 si falta) ≥ `total` − 0,01; con `total` nulo no está saldada, y con $ 0,00 sí. Saldada no tiene píldora y queda en el nivel 0 (HU-02.h4). La línea dice "Pagado $ X de $ Y", o "Sin consumo" con `total` nulo o en 0. Con `total` en $ 0,00 y algo pagado, la línea dice "Pagado $ X de $ 0,00" y no "Sin consumo": es un pedido pagado y después cancelado, porque el back no revierte `amountPaid` (contexto, C6), y el mozo tiene que verlo (revisión adversarial del PR #35, hallazgo 1). Con `total` nulo sigue "Sin consumo", porque es un dato que no llegó. Afecta a TK-16.
- **DP-202 · La tarjeta y los componentes nuevos:** `TarjetaDeMesa` suma `fondoDeCabecera: (() -> Color)?`, leído al dibujar, y `modificadorDeCabecera`, con valores por defecto que dejan "Pagos" como está. Nuevos en `comun/ui/componentes/`: `PildoraDeDemora` (con `NivelDeDemora`), `PildoraDeAyuda`, `DatoConIcono` y `LineaDePagado`, que TK-16 usa en "Pagos". Iconos nuevos: `group`, `schedule`, `hourglass_bottom`, `warning` y `support_agent`. Afecta a TK-16.
- **DP-203 · Los textos nuevos:** en `strings_ordenes.xml`, con `plurals`, y en la guía (6.3): los comensales sin nombres, "Ocupada hace menos de 1 min" y la descripción accesible de la píldora ("Demora de 4 minutos 12 segundos, en tiempo", "…, primer umbral superado", "…, segundo…", "…, tercer…"), con las horas solo desde una hora y los minutos y segundos siempre, también en cero.
- **DP-204 · Las pruebas en el dispositivo y las capturas:** `TarjetaDispositivoTest`, en el paquete `ordenes` de `androidTest/`, lo corre `android/scripts/tarjeta-en-dispositivo.sh` con el protocolo de DP-149 (hace `down -v` con `local.env` antes de cada método): c4, c5-h3 (unos 3 min 10 s, con los umbrales 60, 120 y 180 del restaurante 1), h4 (`cobro-otra-tablet --dejar-saldo 0`, con 30 s de tope) y h5. En c5-h3, ESC-2 corre justo antes de la prueba, con el gancho `ANTES_DE_CORRER` de `pruebas-en-dispositivo.sh`, porque instalar con Gradle tarda más que los 60 s del nivel 0. La evidencia y las capturas de O-05, O-08, O-09 y O-10, a 1280×800 y a 1920×1200, van en `docs/evidencias/tk-10/`. Las capturas de "Órdenes" y "Mandar a cocina" que dibujan tarjetas se vuelven a grabar con el OK del humano (DP-148). Los tests de TK-09 y TK-12 que comparaban una `MesaActiva` entera, prohibían los nombres de los comensales o listaban los textos exactos de la tarjeta se actualizaron con los datos nuevos, con el OK del humano y sin debilitar lo que comprueban. Los tests de color leen la imagen con Roborazzi, porque `captureToImage()` no termina en el Robolectric del proyecto.

## Decisiones tomadas en TK-15 (2026-12-14)

Fuente: decisión del humano sobre el change y el plan de `tk-15-confirmar-o-eliminar`, y sobre las capturas. El detalle de cada una está en el `design.md` del change (D1 a D11).

- **DP-205 · Un bloqueo por solicitud:** "Confirmar pago" y "Eliminar" usan la misma clave, `ClaveDeAccion("solicitud-de-cobro", <requestId>)`, así una no sale mientras la otra está en curso (DP-157, DP-167). El nombre de cada acción para el registro y para `ClienteDeAcciones` (`confirmar-pago`, `eliminar-solicitud`) es una propiedad propia de `Accion`, `nombre`, que por defecto es `clave.accion`: "Mandar a cocina" no cambia. `ReglasDeAcciones` llama a `ejecutar(accion.nombre, …)` y expone `nombresEnCurso`, qué acción tiene tomada cada clave, para que la tarjeta sepa qué botón dibujar en curso. `ClienteDeAcciones` no cambia. El ticket decía "la clave `confirmar-pago`": queda como nombre de la acción en el registro.
- **DP-206 · La revisión previa de "Confirmar pago":** una T06 propia, después del toque, con `RepositorioDeCobros.revisarSolicitudes()`, que devuelve lo que trajo esa T06 (o su falla) además de aplicarla al estado. La revisión no decide con el estado: si llega un evento mientras la T06 está en curso, la respuesta se descarta para el estado, que todavía tiene la solicitud, y la app cobraría dos veces. El evento que quita esa misma solicitud mientras la T06 está en curso sí la frena, aunque la T06 la traiga: se armó antes del borrado, y la réplica cobra sin solicitud (DP-157), así que se dice como "no está" (revisión adversarial del PR #36, hallazgo 2). Compara con lo que mostró el diálogo el `requestId`, el `userId`, `amount` y `noTipAmount` (como números, así `1500` y `1500.00` son iguales), `method` y `tableSessionId`. No está: aviso al pie de P-11. Está distinta o la T06 falla: aviso de error en la solicitud (DP-210). Sin sesión: no actúa, sin aviso. En el registro, `accion sin actuar` con `motivo` `ya-no-esta`, `cambio`, `revision-fallida` o `sin-sesion`. "Eliminar" no tiene revisión previa: T13 no cobra, y un 404 ya dice que no estaba.
- **DP-207 · El cuerpo de T12:** `CuerpoDeConfirmacion`, en `cobros/`, con `paymentRequestId`, `userId` como número, `amount` y `noTipAmount` como números JSON escritos desde el `BigDecimal` sin pasar por `Double`, `method` y `prepaid: false`, que va siempre aunque el cliente no escriba los valores por defecto. Sin `order`, `orderIds`, `lineItemIds` ni `sessionId` (DP-158); sin `noTipAmount` en la solicitud, la clave no va. `confirmarPago` y `eliminarSolicitud` de `ApiTabbie` devuelven `Unit`: la respuesta no se lee (O4).
- **DP-208 · Sin comensal, en la acción:** `ConfirmarPago` mira primero el comensal (DP-186); si no está identificado, no actúa, sin aviso y sin ninguna petición, ni la T06 (`motivo=sin-comensal`). El ViewModel tampoco abre el diálogo. La regla de RF-25 está en la acción, no solo en el botón deshabilitado (HU-07.h5).
- **DP-209 · El diálogo de "Confirmar pago":** vive en `AccionesDePagosViewModel`, con la solicitud y la mesa tomadas al tocar, y no se cierra si la solicitud desaparece de la pantalla: decide la revisión previa. Mientras la acción está en curso muestra "Confirmando…", y ni "Volver", ni el velo, ni Atrás lo cierran (guía 4.8); se cierra al pasar a "Actualizando…" o al terminar. Sin propina, "Propina" dice "$ 0,00" y "Total con propina" el `amount`. `PagosConectada` recibe el ViewModel de las acciones como parámetro opcional, y sin él los botones no hacen nada, para que monte sin Hilt en las pruebas locales.
- **DP-210 · La revisión previa que no deja confirmar, en la solicitud:** dos textos nuevos de la guía (6.3), avisos de error en la solicitud, que sigue en pantalla: "La solicitud cambió desde que la abriste, y no se confirmó ningún pago. Revísala y vuelve a intentar." y "No se pudo revisar la solicitud, y no se confirmó ningún pago. Puedes volver a intentar.".
- **DP-211 · El resultado de confirmar y de eliminar:** con lo que encontró la actualización, como DP-169, que es lo que trajo su T06 aunque un evento de otra solicitud llegue mientras está en curso (revisión adversarial del PR #36, hallazgo 1). "Confirmar pago" hecho es siempre éxito al pie: decir que falló invitaría a cobrar otra vez (M-2). No hecho: si la solicitud ya no está, el aviso al pie de P-10b; si sigue, P-10; si la actualización también falló, "No se pudo confirmar el pago, y no se pudo revisar si se registró. Revisa lo pagado de la mesa antes de volver a intentar." (texto nuevo de la guía, 6.3), porque no se sabe si se cobró. "Eliminar" no hecho, con el 404 incluido: si ya no está, el aviso de P-10b; si sigue o la actualización falló, el de la tarjeta, porque repetir un `DELETE` no cobra. Con comensal sin nombre, "Comensal sin nombre"; en el aviso de P-10b de una solicitud sin comensal, "Comensal sin identificar", porque la guía no tiene una variante.
- **DP-212 · Los estados de la tarjeta de solicitud y el reacomodo:** `TarjetaDeSolicitud` suma parámetros con valores por defecto que no cambian lo que ya dibuja. Con `confirmar-pago` en curso, "Confirmando…" y "Eliminar" deshabilitado; con `eliminar-solicitud` en curso, "Eliminando…" y "Confirmar pago" deshabilitado; al actualizar, "Actualizando…" en el botón de la acción. La grilla de "Pagos" no entrega toques durante 500 ms (DS-30) desde el cuadro que dibuja una solicitud o una mesa menos: un toque a los 499 ms no llega, a los 500 ms sí; otra que sale reinicia la pausa, y una que llega no pausa. "Pagos" dibuja el aviso al pie de `ReglasDeAcciones`, como "Órdenes".
- **DP-213 · `confirmar-otra-tablet`:** escenario del simulador, como `eliminar-otra-tablet` (DP-162), con el segundo mozo (DP-132): lee T06, elige la solicitud sin adivinar y manda T12 con el mismo cuerpo que la app (DP-207) a la sesión de la solicitud. Termina con 1 sin mandar T12 con ninguna solicitud o con varias, con una `--solicitud` de otra mesa o que no está en T06, o con una sin comensal; con 2, sin `--mesa` o con `--restaurante`. En stdout, un JSON con `escenario`, `restaurantId`, `mesa`, `tableSessionId`, `requestId` y `amountPaid` de la respuesta de T12. Su test corre al final de la suite del simulador, en la mesa 8 (DP-164).
- **DP-214 · Las pruebas en el dispositivo y las capturas:** `ConfirmarOEliminarDispositivoTest`, en el paquete `pagos` de `androidTest/` y excluido de "todas las pruebas", con `scripts/confirmar-en-dispositivo.sh` y el protocolo de DP-149 y DP-193. HU-07.h2 con `confirmar-otra-tablet` como la tablet A y un total de al menos el doble del monto, para que sin la revisión previa lo pagado suba dos veces y la prueba falle; HU-07.h1 con un `noTipAmount` mayor que el total, que T12 rechaza sin escribir (DP-138). Un `@Preview` por estado de P-05 a P-11 a 960 × 600 dp y con `Referencia` a 1280 × 800 dp; P-08b y P-10b solo como `@Preview`, porque un T12 sin respuesta que se registra no se provoca sin tocar la réplica. P-09 y P-10b de la maqueta muestran el pie de la tarjeta, que es de TK-16: es la diferencia declarada. "N comensales" entra en la cabecera de "Pagos", sin nombres, con la cantidad que trae TK-10 (DP-196), y cierra lo que quedaba de DP-191. `ConfirmarOEliminarDispositivoTest` falla en h2 si se quita la revisión previa: la app manda su T12 y la réplica lo cobra (comprobado a mano, sin commitear).

## Decisiones pendientes

Ninguna. Las que quedaban se cerraron con DP-36 a DP-44.
