# TK-13 · Corrida de punta a punta

Corrida del 2026-12-12 (change `tk-13-simulador-pagos`, tarea 4.2), contra la réplica con `local.env` (Firebase activado) y sus datos iniciales recién cargados (`down -v` y `up --wait`).

Cada comando corre así: `docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build simulador <argumentos>`. Abajo van solo los argumentos, el código de salida y la línea JSON de stdout (o la de stderr, si terminó con 1). `eliminar-otra-tablet` y `cerrar-otra-tablet` inician sesión de verdad como `waiterapp.mozo2.r1@example.com`, con Firebase y T01 (DP-132), sin `JWT_OTRA_TABLET`.

T05 y T06 se consultan con el JWT del primer mozo del restaurante 1, firmado dentro del contenedor de pruebas (DP-15). Abajo va un resumen de las respuestas, sin `userName` (dato sensible, DP-84).

## 1. ESC-5 · Un comensal pide cobrar $2000 más $200 de propina, en efectivo

`esc-5 --mesa 3 --monto 2000 --propina 200 --metodo Cash` → código 0

```json
{"escenario":"esc-5","restaurantId":"11111111-1111-4111-8111-111111111111","mesa":3,"tableSessionId":1,"comensales":[{"userId":6,"guestId":"cdb83074-3530-41dc-93f4-b66c58825ccf"}],"orderIds":[],"requestId":"37cdbe38-bc9a-48e1-acb6-c785fae29d0a"}
```

## 2. ESC-6 · Otro comensal pide cobrar $1500 sin comensal identificado

`esc-6 --mesa 3 --monto 1500 --metodo POS` → código 0

```json
{"escenario":"esc-6","restaurantId":"11111111-1111-4111-8111-111111111111","mesa":3,"tableSessionId":1,"comensales":[{"userId":7,"guestId":"d40f86c1-147c-4c24-834f-b301e5df33c8"}],"orderIds":[],"requestId":"95bc4691-f228-4e4d-ad8e-164a08a56164"}
```

## 3. T05 y T06 · Lo que ve el mozo

T05 responde 200 y trae la mesa 3 ocupada (sesión 1). T06 responde 200 y trae las dos solicitudes. La de ESC-6 trae `userId: "guest"` (C11, HU-06.h7 y HU-07.h5, en parte):

```json
[
  { "id": "95bc4691-f228-4e4d-ad8e-164a08a56164", "userId": "guest", "tableSessionId": 1, "amount": 1500, "noTipAmount": 1500, "method": "POS" },
  { "id": "37cdbe38-bc9a-48e1-acb6-c785fae29d0a", "userId": 6, "tableSessionId": 1, "amount": 2200, "noTipAmount": 2000, "method": "Cash" }
]
```

## 4. La otra tablet no elige entre dos solicitudes

`eliminar-otra-tablet --mesa 3` → código 1, sin `DELETE`:

```text
eliminar-otra-tablet: la mesa 3 tiene 2 solicitudes de cobro (95bc4691-f228-4e4d-ad8e-164a08a56164, 37cdbe38-bc9a-48e1-acb6-c785fae29d0a): elegí una con --solicitud <id>
```

## 5. La otra tablet elimina la solicitud de ESC-6

`eliminar-otra-tablet --mesa 3 --solicitud 95bc4691-f228-4e4d-ad8e-164a08a56164` → código 0

```json
{"escenario":"eliminar-otra-tablet","restaurantId":"11111111-1111-4111-8111-111111111111","mesa":3,"tableSessionId":null,"requestId":"95bc4691-f228-4e4d-ad8e-164a08a56164"}
```

Después, T06 trae solo la solicitud de ESC-5 (HU-06.h3, en parte), y T05 sigue trayendo la mesa 3 sin cambios:

```json
[
  { "id": "37cdbe38-bc9a-48e1-acb6-c785fae29d0a", "userId": 6, "tableSessionId": 1, "amount": 2200, "noTipAmount": 2000, "method": "Cash" }
]
```

## 6. La otra tablet cierra la mesa

`cerrar-otra-tablet --mesa 3` → código 0

```json
{"escenario":"cerrar-otra-tablet","restaurantId":"11111111-1111-4111-8111-111111111111","mesa":3,"tableSessionId":1,"closedAt":"2026-12-12T22:50:24.000Z"}
```

Después, T05 responde 200 sin mesas ocupadas, y T06 responde 200 sin ninguna solicitud de la mesa 3. El cierre borró la solicitud de ESC-5 sin evento (C9, HU-06.h4, en parte).

## 7. El registro del turno

Las líneas de `eliminar-otra-tablet` y `cerrar-otra-tablet` llevan `comensal: null` y `mozo: {"userId": 2}`:

| Escenario | Petición | Estado | Dato |
|---|---|---|---|
| eliminar-otra-tablet (paso 4) | `POST accounts:signInWithPassword (Firebase Auth)` | 200 | |
| | `POST /auth/login` | 201 | |
| | `GET /payments/in-person-requests` | 200 | |
| eliminar-otra-tablet (paso 5) | `POST accounts:signInWithPassword (Firebase Auth)` | 200 | |
| | `POST /auth/login` | 201 | |
| | `DELETE /payments/in-person-requests/:requestId` | 200 | `requestId` 95bc4691-… |
| cerrar-otra-tablet | `POST accounts:signInWithPassword (Firebase Auth)` | 200 | |
| | `POST /auth/login` | 201 | |
| | `GET /restaurants/:id/tables/active` | 200 | |
| | `PATCH /table-sessions/close/:id` | 200 | `tableSessionId` 1 |

Ni el registro ni la salida tienen un JWT (`eyJ`), un encabezado `Authorization`, una URL con `key=` ni un email.
