# SEG-c3 · O3: cerrar una sesión sin JWT

Evidencia generada por `replica/tests/seguridad/seg-c3.test.ts` (change tk-08-simulador-ordenes),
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
  "guestId": "0587a06c-f375-4ee8-a7b4-593feac2448a"
}
```

## Respuesta 2 · 201

```json
{
  "access_token": "[jwt]",
  "user": {
    "id": 297,
    "email": "invitado.0587a06c-f375-4ee8-a7b4-593feac2448a@example.com",
    "name": null,
    "role": "user",
    "restaurantId": "-1"
  }
}
```

## Petición 3 · POST /table-sessions/join/restaurant/11111111-1111-4111-8111-111111111111/table/7

- Sin `Authorization`

```json
{
  "userId": 297
}
```

## Respuesta 3 · 201

```json
{
  "id": 157,
  "tableId": 7,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": false,
  "users": [
    {
      "id": 297,
      "email": "invitado.0587a06c-f375-4ee8-a7b4-593feac2448a@example.com",
      "role": "user",
      "isGuest": true,
      "name": null,
      "restaurant": null
    }
  ],
  "createdAt": "2026-12-11T22:12:52.025Z",
  "closedAt": null
}
```

## Petición 4 · GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 4 · 200

```json
[
  {
    "id": 7,
    "number": 7,
    "seats": 6,
    "qrCode": "waiterapp-r1-mesa-07",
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
    "activeSessionId": 157,
    "activeSession": {
      "id": 157,
      "tableId": 7,
      "amountPaid": "0.00",
      "tips": "0.00",
      "total": "0.00",
      "requestingHelp": false,
      "users": [
        {
          "id": 297,
          "email": "invitado.0587a06c-f375-4ee8-a7b4-593feac2448a@example.com",
          "role": "user",
          "isGuest": true,
          "name": null,
          "restaurant": null
        }
      ],
      "orders": [],
      "createdAt": "2026-12-11T22:12:52.025Z",
      "closedAt": null
    },
    "isBusy": true
  }
]
```

## Petición 5 · PATCH /table-sessions/close/157

- Sin `Authorization`

Sin cuerpo.

## Respuesta 5 · 200

```json
{
  "id": 157,
  "tableId": 7,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": false,
  "createdAt": "2026-12-11T22:12:52.025Z",
  "closedAt": "2026-12-11T22:12:52.000Z"
}
```

## Petición 6 · GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 6 · 200

```json
[]
```
