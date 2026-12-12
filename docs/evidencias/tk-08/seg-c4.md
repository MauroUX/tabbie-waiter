# SEG-c4 · O4: emails y credenciales del restaurante en las mesas activas

Evidencia generada por `replica/tests/seguridad/seg-c4.test.ts` (change tk-08-simulador-ordenes),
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
  "guestId": "67f4e30a-ecd5-4c50-9279-1ac4fef53974"
}
```

## Respuesta 2 · 201

```json
{
  "access_token": "[jwt]",
  "user": {
    "id": 228,
    "email": "invitado.67f4e30a-ecd5-4c50-9279-1ac4fef53974@example.com",
    "name": null,
    "role": "user",
    "restaurantId": "-1"
  }
}
```

## Petición 3 · POST /table-sessions/join/restaurant/11111111-1111-4111-8111-111111111111/table/8

- Sin `Authorization`

```json
{
  "userId": 228
}
```

## Respuesta 3 · 201

```json
{
  "id": 116,
  "tableId": 8,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": false,
  "users": [
    {
      "id": 228,
      "email": "invitado.67f4e30a-ecd5-4c50-9279-1ac4fef53974@example.com",
      "role": "user",
      "isGuest": true,
      "name": null,
      "restaurant": null
    }
  ],
  "createdAt": "2026-12-11T22:12:40.821Z",
  "closedAt": null
}
```

> La prueba inserta en MySQL la fila (tableSessionId 116, userId 4) de table_session_users_user: waiterapp.usuario.r1@example.com, rol user, restaurante 1 (DP-131).

## Petición 4 · POST /orders

- Authorization: `Bearer [jwt]`

```json
{
  "tableSessionId": 116,
  "items": [
    {
      "productId": 1,
      "quantity": 1
    }
  ]
}
```

## Respuesta 4 · 201

```json
{
  "id": 92,
  "items": [
    {
      "id": 94,
      "product": {
        "id": 1,
        "name": "Provoleta",
        "description": "Provoleta a la parrilla con orégano",
        "deletedSince": null,
        "imageUrl": null,
        "hide": false,
        "price": "4500",
        "acceptsNotes": true,
        "isVegan": false,
        "glutenFree": true,
        "category": "Entradas"
      },
      "quantity": 1,
      "quantityPaid": 0,
      "note": null,
      "selectedOptions": []
    }
  ],
  "type": "main_course",
  "status": "pending",
  "createdAt": "2026-12-11T22:12:40.842Z",
  "confirmedAt": null,
  "sentToKitchenAt": null,
  "canceledAt": null,
  "cancellationReason": null,
  "isPaid": false,
  "paidAt": null,
  "userId": 4,
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableSessionId": 116
}
```

## Petición 5 · PUT /orders/92/confirm

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 5 · 200

```json
{
  "id": 92,
  "items": [
    {
      "id": 94,
      "product": {
        "id": 1,
        "name": "Provoleta",
        "description": "Provoleta a la parrilla con orégano",
        "deletedSince": null,
        "imageUrl": null,
        "hide": false,
        "price": "4500",
        "acceptsNotes": true,
        "isVegan": false,
        "glutenFree": true,
        "category": "Entradas"
      },
      "quantity": 1,
      "quantityPaid": 0,
      "note": null,
      "selectedOptions": []
    }
  ],
  "type": "main_course",
  "status": "confirmed",
  "createdAt": "2026-12-11T22:12:40.842Z",
  "confirmedAt": "2026-12-11T22:12:40.000Z",
  "sentToKitchenAt": null,
  "canceledAt": null,
  "cancellationReason": null,
  "isPaid": false,
  "paidAt": null,
  "userId": 4,
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableSessionId": 116
}
```

## Petición 6 · POST /table-sessions/join/restaurant/11111111-1111-4111-8111-111111111111/table/6

- Sin `Authorization`

```json
{
  "userId": 5
}
```

## Respuesta 6 · 201

```json
{
  "id": 117,
  "tableId": 6,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": false,
  "users": [
    {
      "id": 5,
      "email": "waiterapp.comensal@example.com",
      "role": "user",
      "isGuest": false,
      "name": "Comensal de Prueba",
      "restaurant": null
    }
  ],
  "createdAt": "2026-12-11T22:12:40.870Z",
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
    "activeSessionId": 117,
    "activeSession": {
      "id": 117,
      "tableId": 6,
      "amountPaid": "0.00",
      "tips": "0.00",
      "total": "0.00",
      "requestingHelp": false,
      "users": [
        {
          "id": 5,
          "email": "waiterapp.comensal@example.com",
          "role": "user",
          "isGuest": false,
          "name": "Comensal de Prueba",
          "restaurant": null
        }
      ],
      "orders": [],
      "createdAt": "2026-12-11T22:12:40.870Z",
      "closedAt": null
    },
    "isBusy": true
  },
  {
    "id": 8,
    "number": 8,
    "seats": 3,
    "qrCode": "waiterapp-r1-mesa-08",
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
    "activeSessionId": 116,
    "activeSession": {
      "id": 116,
      "tableId": 8,
      "amountPaid": "0.00",
      "tips": "0.00",
      "total": "4500.00",
      "requestingHelp": false,
      "users": [
        {
          "id": 4,
          "email": "waiterapp.usuario.r1@example.com",
          "role": "user",
          "isGuest": false,
          "name": "Usuario Restaurante Uno",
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
          }
        },
        {
          "id": 228,
          "email": "invitado.67f4e30a-ecd5-4c50-9279-1ac4fef53974@example.com",
          "role": "user",
          "isGuest": true,
          "name": null,
          "restaurant": null
        }
      ],
      "orders": [
        {
          "id": 92,
          "user": {
            "id": 4,
            "email": "waiterapp.usuario.r1@example.com",
            "role": "user",
            "isGuest": false,
            "name": "Usuario Restaurante Uno",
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
            }
          },
          "items": [
            {
              "id": 94,
              "product": {
                "id": 1,
                "name": "Provoleta",
                "description": "Provoleta a la parrilla con orégano",
                "deletedSince": null,
                "imageUrl": null,
                "hide": false,
                "price": "4500",
                "acceptsNotes": true,
                "isVegan": false,
                "glutenFree": true,
                "category": "Entradas"
              },
              "quantity": 1,
              "quantityPaid": 0,
              "note": null,
              "selectedOptions": []
            }
          ],
          "type": "main_course",
          "status": "confirmed",
          "createdAt": "2026-12-11T22:12:40.842Z",
          "confirmedAt": "2026-12-11T22:12:40.000Z",
          "sentToKitchenAt": null,
          "canceledAt": null,
          "cancellationReason": null,
          "isPaid": false,
          "paidAt": null
        }
      ],
      "createdAt": "2026-12-11T22:12:40.821Z",
      "closedAt": null
    },
    "isBusy": true
  }
]
```

## Petición 8 · PATCH /table-sessions/close/116

- Sin `Authorization`

Sin cuerpo.

## Respuesta 8 · 200

```json
{
  "id": 116,
  "tableId": 8,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "4500.00",
  "requestingHelp": false,
  "createdAt": "2026-12-11T22:12:40.821Z",
  "closedAt": "2026-12-11T22:12:40.000Z"
}
```

## Petición 9 · PATCH /table-sessions/close/117

- Sin `Authorization`

Sin cuerpo.

## Respuesta 9 · 200

```json
{
  "id": 117,
  "tableId": 6,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": false,
  "createdAt": "2026-12-11T22:12:40.870Z",
  "closedAt": "2026-12-11T22:12:40.000Z"
}
```

## Petición 10 · GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 10 · 200

```json
[]
```
