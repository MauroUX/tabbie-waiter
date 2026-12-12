# SEG-c2 · O2: los cobros aceptan cualquier JWT, de cualquier restaurante

Evidencia generada por `replica/tests/seguridad/seg-c2.test.ts` (change tk-13-simulador-pagos),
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
  "guestId": "d0de5ea2-9065-4801-9dcf-4acc41f82c9c"
}
```

## Respuesta 2 · 201

```json
{
  "access_token": "[jwt]",
  "user": {
    "id": 97,
    "email": "invitado.d0de5ea2-9065-4801-9dcf-4acc41f82c9c@example.com",
    "name": null,
    "role": "user",
    "restaurantId": "-1"
  }
}
```

## Petición 3 · POST /table-sessions/join/restaurant/11111111-1111-4111-8111-111111111111/table/5

- Sin `Authorization`

```json
{
  "userId": 97
}
```

## Respuesta 3 · 201

```json
{
  "id": 43,
  "tableId": 5,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": false,
  "users": [
    {
      "id": 97,
      "email": "invitado.d0de5ea2-9065-4801-9dcf-4acc41f82c9c@example.com",
      "role": "user",
      "isGuest": true,
      "name": null,
      "restaurant": null
    }
  ],
  "createdAt": "2026-12-12T22:42:17.228Z",
  "closedAt": null
}
```

## Petición 4 · POST /orders

- Authorization: `Bearer [jwt]`

```json
{
  "tableSessionId": 43,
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
  "id": 45,
  "items": [
    {
      "id": 46,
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
  "createdAt": "2026-12-12T22:42:17.242Z",
  "confirmedAt": null,
  "sentToKitchenAt": null,
  "canceledAt": null,
  "cancellationReason": null,
  "isPaid": false,
  "paidAt": null,
  "userId": 97,
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableSessionId": 43
}
```

## Petición 5 · PUT /orders/45/confirm

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 5 · 200

```json
{
  "id": 45,
  "items": [
    {
      "id": 46,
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
  "createdAt": "2026-12-12T22:42:17.242Z",
  "confirmedAt": "2026-12-12T22:42:17.000Z",
  "sentToKitchenAt": null,
  "canceledAt": null,
  "cancellationReason": null,
  "isPaid": false,
  "paidAt": null,
  "userId": 97,
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableSessionId": 43
}
```

## Petición 6 · POST /payments/in-person-request

- Authorization: `Bearer [jwt]`

```json
{
  "userId": 97,
  "userName": "Invitado d0de5ea2",
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableNumber": 5,
  "tableSessionId": 43,
  "amount": 1000,
  "noTipAmount": 1000,
  "method": "POS"
}
```

## Respuesta 6 · 201

```json
{
  "userId": 97,
  "userName": "Invitado d0de5ea2",
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableNumber": 5,
  "tableSessionId": 43,
  "amount": 1000,
  "noTipAmount": 1000,
  "method": "POS",
  "id": "ea3cef3b-14f4-411a-a5c6-2e7b7e52df6b"
}
```

## Petición 7 · GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 7 · 200

```json
[
  {
    "id": 5,
    "number": 5,
    "seats": 4,
    "qrCode": "waiterapp-r1-mesa-05",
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
    "activeSessionId": 43,
    "activeSession": {
      "id": 43,
      "tableId": 5,
      "amountPaid": "0.00",
      "tips": "0.00",
      "total": "4500.00",
      "requestingHelp": false,
      "users": [
        {
          "id": 97,
          "email": "invitado.d0de5ea2-9065-4801-9dcf-4acc41f82c9c@example.com",
          "role": "user",
          "isGuest": true,
          "name": null,
          "restaurant": null
        }
      ],
      "orders": [
        {
          "id": 45,
          "user": {
            "id": 97,
            "email": "invitado.d0de5ea2-9065-4801-9dcf-4acc41f82c9c@example.com",
            "role": "user",
            "isGuest": true,
            "name": null,
            "restaurant": null
          },
          "items": [
            {
              "id": 46,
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
          "createdAt": "2026-12-12T22:42:17.242Z",
          "confirmedAt": "2026-12-12T22:42:17.000Z",
          "sentToKitchenAt": null,
          "canceledAt": null,
          "cancellationReason": null,
          "isPaid": false,
          "paidAt": null
        }
      ],
      "createdAt": "2026-12-12T22:42:17.228Z",
      "closedAt": null
    },
    "isBusy": true
  }
]
```

## Petición 8 · GET /payments/in-person-requests

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 8 · 200

```json
[
  {
    "userId": 97,
    "userName": "Invitado d0de5ea2",
    "restaurantId": "11111111-1111-4111-8111-111111111111",
    "tableNumber": 5,
    "tableSessionId": 43,
    "amount": 1000,
    "noTipAmount": 1000,
    "method": "POS",
    "id": "ea3cef3b-14f4-411a-a5c6-2e7b7e52df6b"
  }
]
```

## Petición 9 · POST /auth/guest

- Sin `Authorization`

```json
{
  "guestId": "b811f738-d43d-4c33-9966-39c90e422a0f"
}
```

## Respuesta 9 · 201

```json
{
  "access_token": "[jwt]",
  "user": {
    "id": 98,
    "email": "invitado.b811f738-d43d-4c33-9966-39c90e422a0f@example.com",
    "name": null,
    "role": "user",
    "restaurantId": "-1"
  }
}
```

## Petición 10 · GET /table-sessions/43/payments

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 10 · 200

```json
[]
```

## Petición 11 · POST /table-sessions/43/add-payment

- Authorization: `Bearer [jwt]`

```json
{
  "amount": 1
}
```

## Respuesta 11 · 201

```json
{
  "id": 43,
  "tableId": 5,
  "amountPaid": "1.00",
  "tips": "0.00",
  "total": "4500.00",
  "requestingHelp": false,
  "createdAt": "2026-12-12T22:42:17.228Z",
  "closedAt": null
}
```

## Petición 12 · POST /table-sessions/43/pay

- Authorization: `Bearer [jwt]`

```json
{
  "paymentRequestId": "ea3cef3b-14f4-411a-a5c6-2e7b7e52df6b",
  "sessionId": 43,
  "userId": 97,
  "amount": 1000,
  "noTipAmount": 1000,
  "method": "POS",
  "prepaid": false
}
```

## Respuesta 12 · 201

```json
{
  "id": 43,
  "tableId": 5,
  "amountPaid": "1001.00",
  "tips": "0.00",
  "total": "4500.00",
  "requestingHelp": false,
  "createdAt": "2026-12-12T22:42:17.228Z",
  "closedAt": null
}
```

## Petición 13 · GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 13 · 200

```json
[
  {
    "id": 5,
    "number": 5,
    "seats": 4,
    "qrCode": "waiterapp-r1-mesa-05",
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
    "activeSessionId": 43,
    "activeSession": {
      "id": 43,
      "tableId": 5,
      "amountPaid": "1001.00",
      "tips": "0.00",
      "total": "4500.00",
      "requestingHelp": false,
      "users": [
        {
          "id": 97,
          "email": "invitado.d0de5ea2-9065-4801-9dcf-4acc41f82c9c@example.com",
          "role": "user",
          "isGuest": true,
          "name": null,
          "restaurant": null
        }
      ],
      "orders": [
        {
          "id": 45,
          "user": {
            "id": 97,
            "email": "invitado.d0de5ea2-9065-4801-9dcf-4acc41f82c9c@example.com",
            "role": "user",
            "isGuest": true,
            "name": null,
            "restaurant": null
          },
          "items": [
            {
              "id": 46,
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
          "createdAt": "2026-12-12T22:42:17.242Z",
          "confirmedAt": "2026-12-12T22:42:17.000Z",
          "sentToKitchenAt": null,
          "canceledAt": null,
          "cancellationReason": null,
          "isPaid": false,
          "paidAt": null
        }
      ],
      "createdAt": "2026-12-12T22:42:17.228Z",
      "closedAt": null
    },
    "isBusy": true
  }
]
```

## Petición 14 · GET /table-sessions/43/payments

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 14 · 200

```json
[
  {
    "id": 17,
    "sessionId": 43,
    "amount": "1.00",
    "currency": "UYU",
    "method": "cash",
    "createdAt": "2026-12-12T22:42:17.299Z",
    "prepaid": false,
    "userId": null,
    "user": null
  },
  {
    "id": 18,
    "sessionId": 43,
    "amount": "1000.00",
    "currency": "UYU",
    "method": "POS",
    "createdAt": "2026-12-12T22:42:17.310Z",
    "prepaid": false,
    "userId": 97,
    "user": {
      "id": 97,
      "email": "invitado.d0de5ea2-9065-4801-9dcf-4acc41f82c9c@example.com",
      "role": "user",
      "isGuest": true,
      "name": null,
      "restaurant": null
    }
  }
]
```

## Petición 15 · POST /table-sessions/43/add-payment

- Authorization: `Bearer [jwt]`

```json
{
  "amount": 1
}
```

## Respuesta 15 · 201

```json
{
  "id": 43,
  "tableId": 5,
  "amountPaid": "1002.00",
  "tips": "0.00",
  "total": "4500.00",
  "requestingHelp": false,
  "createdAt": "2026-12-12T22:42:17.228Z",
  "closedAt": null
}
```
