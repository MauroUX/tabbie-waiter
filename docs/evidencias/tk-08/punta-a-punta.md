# TK-08 · Corrida de punta a punta

Corrida del 2026-12-11 (change `tk-08-simulador-ordenes`, tarea 4.3), contra la réplica con `local.env` (Firebase activado) y sus datos iniciales recién cargados (`down -v` y `up --wait`).

Antes de la corrida, la prueba local del segundo mozo (`simulator/test/cobro-local.test.ts`, con `PRUEBAS_LOCALES=1`) pasó sobre la misma base, en la mesa 1. Esa prueba comprueba también que una contraseña equivocada termina con 1 y no deja ver la contraseña ni la API key.

Cada comando corre así: `docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build simulador <argumentos>`. Abajo van solo los argumentos, el código de salida y la línea JSON de stdout. El cobro de otra tablet inicia sesión de verdad como `waiterapp.mozo2.r1@example.com`, con Firebase y T01 (DP-132), sin `JWT_OTRA_TABLET`.

## 1. ESC-1 · Dos comensales ocupan la mesa 2

`esc-1 --mesa 2 --comensales 2` → código 0

```json
{"escenario":"esc-1","restaurantId":"11111111-1111-4111-8111-111111111111","mesa":2,"tableSessionId":2,"comensales":[{"userId":7,"guestId":"3e4b915c-06ea-4130-ae86-1c81c81d5374"},{"userId":8,"guestId":"06b9831b-2b16-4336-86ca-97d73886c5bb"}],"orderIds":[],"requestId":null}
```

## 2. ESC-2 · El primer comensal confirma un pedido de $5000 (productos 6 y 8: $1500 + $3500)

`esc-2 --mesa 2 --invitado 3e4b915c-06ea-4130-ae86-1c81c81d5374 --productos 6,8` → código 0

```json
{"escenario":"esc-2","restaurantId":"11111111-1111-4111-8111-111111111111","mesa":2,"tableSessionId":2,"comensales":[{"userId":7,"guestId":"3e4b915c-06ea-4130-ae86-1c81c81d5374"}],"orderIds":[2],"requestId":null}
```

## 3. ESC-4 · El mismo comensal pide ayuda

`esc-4 --mesa 2 --invitado 3e4b915c-06ea-4130-ae86-1c81c81d5374` → código 0

```json
{"escenario":"esc-4","restaurantId":"11111111-1111-4111-8111-111111111111","mesa":2,"tableSessionId":2,"comensales":[{"userId":7,"guestId":"3e4b915c-06ea-4130-ae86-1c81c81d5374"}],"orderIds":[],"requestId":null}
```

## 4. Cobro de otra tablet · Deja $2000 pagados

`cobro-otra-tablet --mesa 2 --dejar-pagado 2000` → código 0

```json
{"escenario":"cobro-otra-tablet","restaurantId":"11111111-1111-4111-8111-111111111111","mesa":2,"tableSessionId":2,"cobro":{"amount":2000,"amountPaidAntes":"0.00","amountPaidDespues":"2000.00","total":"5000.00"}}
```

Las cuatro líneas del registro del turno de este cobro (Firebase `accounts:signInWithPassword`, `POST /auth/login`, T05 y T11) llevan `comensal: null` y `mozo: {"userId": 2}`. Ni el registro ni la salida tienen un JWT (`eyJ`) o una URL con `key=`.

## 5. T05 · Lo que ve el mozo

`GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active`, con el JWT del primer mozo del restaurante 1, firmado dentro del contenedor de pruebas (DP-15). La respuesta es HTTP 200; abajo, un resumen de la mesa 2:

```json
{
  "mesa": 2,
  "tableSessionId": 2,
  "comensales": 2,
  "requestingHelp": true,
  "total": "5000.00",
  "amountPaid": "2000.00",
  "tips": "0.00",
  "pedidos": [
    { "id": 2, "status": "confirmed", "isPaid": false }
  ]
}
```

La mesa tiene 2 comensales, el pedido de ayuda, $5000 de total y $2000 pagados con el cobro de otra tablet (HU-02.c4, en parte).
