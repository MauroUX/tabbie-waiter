# SEG-c1 · O1: la ayuda no se apaga

Evidencia generada por `replica/tests/seguridad/seg-c1.test.ts` (change tk-08-simulador-ordenes),
contra la réplica con sus datos iniciales. Cada JWT se reemplaza por `[jwt]`.

## Petición 1 · GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 1 · 200

```json
[]
```

## Petición 2 · POST /auth/guest

- Sin `Authorization`

```json
{
  "guestId": "f3500637-3bd5-48e7-b99d-37e4fc893c2e"
}
```

## Respuesta 2 · 201

```json
{
  "access_token": "[jwt]",
  "user": {
    "id": 294,
    "email": "invitado.f3500637-3bd5-48e7-b99d-37e4fc893c2e@example.com",
    "name": null,
    "role": "user",
    "restaurantId": "-1"
  }
}
```

## Petición 3 · POST /table-sessions/join/restaurant/11111111-1111-4111-8111-111111111111/table/6

- Sin `Authorization`

```json
{
  "userId": 294
}
```

## Respuesta 3 · 201

```json
{
  "id": 155,
  "tableId": 6,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": false,
  "users": [
    {
      "id": 294,
      "email": "invitado.f3500637-3bd5-48e7-b99d-37e4fc893c2e@example.com",
      "role": "user",
      "isGuest": true,
      "name": null,
      "restaurant": null
    }
  ],
  "createdAt": "2026-12-11T22:12:51.259Z",
  "closedAt": null
}
```

## Petición 4 · PUT /table-sessions/155/request-help

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 4 · 200

```json
{
  "id": 155,
  "tableId": 6,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": true,
  "createdAt": "2026-12-11T22:12:51.259Z",
  "closedAt": null
}
```

## Petición 5 · GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 5 · 200

```json
[
  {
    "id": 6,
    "number": 6,
    "seats": 6,
    "qrCode": "waiterapp-r1-mesa-06",
    "restaurant": {
      "id": "11111111-1111-4111-8111-111111111111",
      "name": "La Parrilla de Prueba",
      "address": "Calle Falsa 123, Ciudad de Ejemplo",
      "phone": "+00 000 000 0001",
      "mercadoPagoToken": "FALSO-NO-ES-MERCADOPAGO-token-r1",
      "mercadoPagoRefreshToken": "FALSO-NO-ES-MERCADOPAGO-refresh-r1",
      "mercadoPagoUserId": null,
      "isActive": true,
      "specialtySubtitle": null,
      "imageUrl": null,
      "logoUrl": null,
      "paymentStyle": "after-order",
      "yellowTicketSeconds": 60,
      "redTicketSeconds": 120,
      "redPulseTicketSeconds": 180
    },
    "activeSessionId": 155,
    "activeSession": {
      "id": 155,
      "tableId": 6,
      "amountPaid": "0.00",
      "tips": "0.00",
      "total": "0.00",
      "requestingHelp": true,
      "users": [
        {
          "id": 294,
          "email": "invitado.f3500637-3bd5-48e7-b99d-37e4fc893c2e@example.com",
          "role": "user",
          "isGuest": true,
          "name": null,
          "restaurant": null
        }
      ],
      "orders": [],
      "createdAt": "2026-12-11T22:12:51.259Z",
      "closedAt": null
    },
    "isBusy": true
  }
]
```

## Petición 6 · PUT /table-sessions/155/request-help

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 6 · 200

```json
{
  "id": 155,
  "tableId": 6,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": true,
  "createdAt": "2026-12-11T22:12:51.259Z",
  "closedAt": null
}
```

## Petición 7 · GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 7 · 200

```json
[
  {
    "id": 6,
    "number": 6,
    "seats": 6,
    "qrCode": "waiterapp-r1-mesa-06",
    "restaurant": {
      "id": "11111111-1111-4111-8111-111111111111",
      "name": "La Parrilla de Prueba",
      "address": "Calle Falsa 123, Ciudad de Ejemplo",
      "phone": "+00 000 000 0001",
      "mercadoPagoToken": "FALSO-NO-ES-MERCADOPAGO-token-r1",
      "mercadoPagoRefreshToken": "FALSO-NO-ES-MERCADOPAGO-refresh-r1",
      "mercadoPagoUserId": null,
      "isActive": true,
      "specialtySubtitle": null,
      "imageUrl": null,
      "logoUrl": null,
      "paymentStyle": "after-order",
      "yellowTicketSeconds": 60,
      "redTicketSeconds": 120,
      "redPulseTicketSeconds": 180
    },
    "activeSessionId": 155,
    "activeSession": {
      "id": 155,
      "tableId": 6,
      "amountPaid": "0.00",
      "tips": "0.00",
      "total": "0.00",
      "requestingHelp": true,
      "users": [
        {
          "id": 294,
          "email": "invitado.f3500637-3bd5-48e7-b99d-37e4fc893c2e@example.com",
          "role": "user",
          "isGuest": true,
          "name": null,
          "restaurant": null
        }
      ],
      "orders": [],
      "createdAt": "2026-12-11T22:12:51.259Z",
      "closedAt": null
    },
    "isBusy": true
  }
]
```
