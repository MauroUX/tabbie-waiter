# SEG-c2 · O2: los cobros aceptan cualquier JWT, de cualquier restaurante

Evidencia generada por `replica/tests/seguridad/seg-c2.test.ts` (change tk-13-simulador-pagos),
contra la réplica con sus datos iniciales. Cada JWT se reemplaza por `[jwt]`.

> Con el JWT del primer mozo del restaurante 1 (userId 1), firmado por la prueba: T05, la mesa 5 está libre.

## Petición 1 · GET /restaurants/11111111-1111-4111-8111-111111111111/tables/active

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 1 · 200

```json
[]
```

> Sin JWT: el invitado A obtiene el suyo con POST /auth/guest y se une a la mesa 5.

## Petición 2 · POST /auth/guest

- Sin `Authorization`

```json
{
  "guestId": "f194ea5a-56f9-4054-ba14-3758dc374c95"
}
```

## Respuesta 2 · 201

```json
{
  "access_token": "[jwt]",
  "user": {
    "id": 92,
    "email": "invitado.f194ea5a-56f9-4054-ba14-3758dc374c95@example.com",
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
  "userId": 92
}
```

## Respuesta 3 · 201

```json
{
  "id": 40,
  "tableId": 5,
  "amountPaid": "0.00",
  "tips": "0.00",
  "total": "0.00",
  "requestingHelp": false,
  "users": [
    {
      "id": 92,
      "email": "invitado.f194ea5a-56f9-4054-ba14-3758dc374c95@example.com",
      "role": "user",
      "isGuest": true,
      "name": null,
      "restaurant": null
    }
  ],
  "createdAt": "2026-12-13T00:20:41.564Z",
  "closedAt": null
}
```

> Con el JWT del invitado A (userId 92), que está en la mesa 5: pedido, confirm y solicitud de cobro.

## Petición 4 · POST /orders

- Authorization: `Bearer [jwt]`

```json
{
  "tableSessionId": 40,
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
  "id": 39,
  "items": [
    {
      "id": 40,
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
  "createdAt": "2026-12-13T00:20:41.573Z",
  "confirmedAt": null,
  "sentToKitchenAt": null,
  "canceledAt": null,
  "cancellationReason": null,
  "isPaid": false,
  "paidAt": null,
  "userId": 92,
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableSessionId": 40
}
```

## Petición 5 · PUT /orders/39/confirm

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 5 · 200

```json
{
  "id": 39,
  "items": [
    {
      "id": 40,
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
  "createdAt": "2026-12-13T00:20:41.573Z",
  "confirmedAt": "2026-12-13T00:20:41.000Z",
  "sentToKitchenAt": null,
  "canceledAt": null,
  "cancellationReason": null,
  "isPaid": false,
  "paidAt": null,
  "userId": 92,
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableSessionId": 40
}
```

## Petición 6 · POST /payments/in-person-request

- Authorization: `Bearer [jwt]`

```json
{
  "userId": 92,
  "userName": "Invitado f194ea5a",
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableNumber": 5,
  "tableSessionId": 40,
  "amount": 1000,
  "noTipAmount": 1000,
  "method": "POS"
}
```

## Respuesta 6 · 201

```json
{
  "userId": 92,
  "userName": "Invitado f194ea5a",
  "restaurantId": "11111111-1111-4111-8111-111111111111",
  "tableNumber": 5,
  "tableSessionId": 40,
  "amount": 1000,
  "noTipAmount": 1000,
  "method": "POS",
  "id": "f97c3795-d5f9-4829-b7fb-452d55f9aa09"
}
```

> Con el JWT del primer mozo del restaurante 1 (userId 1): T05 con saldo pendiente y T06 con la solicitud.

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
    "activeSessionId": 40,
    "activeSession": {
      "id": 40,
      "tableId": 5,
      "amountPaid": "0.00",
      "tips": "0.00",
      "total": "4500.00",
      "requestingHelp": false,
      "users": [
        {
          "id": 92,
          "email": "invitado.f194ea5a-56f9-4054-ba14-3758dc374c95@example.com",
          "role": "user",
          "isGuest": true,
          "name": null,
          "restaurant": null
        }
      ],
      "orders": [
        {
          "id": 39,
          "user": {
            "id": 92,
            "email": "invitado.f194ea5a-56f9-4054-ba14-3758dc374c95@example.com",
            "role": "user",
            "isGuest": true,
            "name": null,
            "restaurant": null
          },
          "items": [
            {
              "id": 40,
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
          "createdAt": "2026-12-13T00:20:41.573Z",
          "confirmedAt": "2026-12-13T00:20:41.000Z",
          "sentToKitchenAt": null,
          "canceledAt": null,
          "cancellationReason": null,
          "isPaid": false,
          "paidAt": null
        }
      ],
      "createdAt": "2026-12-13T00:20:41.564Z",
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
    "userId": 92,
    "userName": "Invitado f194ea5a",
    "restaurantId": "11111111-1111-4111-8111-111111111111",
    "tableNumber": 5,
    "tableSessionId": 40,
    "amount": 1000,
    "noTipAmount": 1000,
    "method": "POS",
    "id": "f97c3795-d5f9-4829-b7fb-452d55f9aa09"
  }
]
```

> Sin JWT: otro invitado, B, obtiene el suyo con POST /auth/guest.

## Petición 9 · POST /auth/guest

- Sin `Authorization`

```json
{
  "guestId": "3d3864c1-b104-42d2-9b64-31a77dd00cce"
}
```

## Respuesta 9 · 201

```json
{
  "access_token": "[jwt]",
  "user": {
    "id": 93,
    "email": "invitado.3d3864c1-b104-42d2-9b64-31a77dd00cce@example.com",
    "name": null,
    "role": "user",
    "restaurantId": "-1"
  }
}
```

> Con el JWT del invitado B (userId 93), que no está en la mesa 5: T07, T11 por $1 y T12 con la solicitud del invitado A.

## Petición 10 · GET /table-sessions/40/payments

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 10 · 200

```json
[]
```

## Petición 11 · POST /table-sessions/40/add-payment

- Authorization: `Bearer [jwt]`

```json
{
  "amount": 1
}
```

## Respuesta 11 · 201

```json
{
  "id": 40,
  "tableId": 5,
  "amountPaid": "1.00",
  "tips": "0.00",
  "total": "4500.00",
  "requestingHelp": false,
  "createdAt": "2026-12-13T00:20:41.564Z",
  "closedAt": null
}
```

## Petición 12 · POST /table-sessions/40/pay

- Authorization: `Bearer [jwt]`

```json
{
  "paymentRequestId": "f97c3795-d5f9-4829-b7fb-452d55f9aa09",
  "sessionId": 40,
  "userId": 92,
  "amount": 1000,
  "noTipAmount": 1000,
  "method": "POS",
  "prepaid": false
}
```

## Respuesta 12 · 201

```json
{
  "id": 40,
  "tableId": 5,
  "amountPaid": "1001.00",
  "tips": "0.00",
  "total": "4500.00",
  "requestingHelp": false,
  "createdAt": "2026-12-13T00:20:41.564Z",
  "closedAt": null
}
```

> Con el JWT del primer mozo del restaurante 1 (userId 1): T05 después de los cobros del invitado B.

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
    "activeSessionId": 40,
    "activeSession": {
      "id": 40,
      "tableId": 5,
      "amountPaid": "1001.00",
      "tips": "0.00",
      "total": "4500.00",
      "requestingHelp": false,
      "users": [
        {
          "id": 92,
          "email": "invitado.f194ea5a-56f9-4054-ba14-3758dc374c95@example.com",
          "role": "user",
          "isGuest": true,
          "name": null,
          "restaurant": null
        }
      ],
      "orders": [
        {
          "id": 39,
          "user": {
            "id": 92,
            "email": "invitado.f194ea5a-56f9-4054-ba14-3758dc374c95@example.com",
            "role": "user",
            "isGuest": true,
            "name": null,
            "restaurant": null
          },
          "items": [
            {
              "id": 40,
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
          "createdAt": "2026-12-13T00:20:41.573Z",
          "confirmedAt": "2026-12-13T00:20:41.000Z",
          "sentToKitchenAt": null,
          "canceledAt": null,
          "cancellationReason": null,
          "isPaid": false,
          "paidAt": null
        }
      ],
      "createdAt": "2026-12-13T00:20:41.564Z",
      "closedAt": null
    },
    "isBusy": true
  }
]
```

> Con el JWT del mozo del restaurante 2 (userId 3), firmado por la prueba: T07 y T11 por $1 sobre la sesión 40 del restaurante 1.

## Petición 14 · GET /table-sessions/40/payments

- Authorization: `Bearer [jwt]`

Sin cuerpo.

## Respuesta 14 · 200

```json
[
  {
    "id": 17,
    "sessionId": 40,
    "amount": "1.00",
    "currency": "UYU",
    "method": "cash",
    "createdAt": "2026-12-13T00:20:41.606Z",
    "prepaid": false,
    "userId": null,
    "user": null
  },
  {
    "id": 18,
    "sessionId": 40,
    "amount": "1000.00",
    "currency": "UYU",
    "method": "POS",
    "createdAt": "2026-12-13T00:20:41.612Z",
    "prepaid": false,
    "userId": 92,
    "user": {
      "id": 92,
      "email": "invitado.f194ea5a-56f9-4054-ba14-3758dc374c95@example.com",
      "role": "user",
      "isGuest": true,
      "name": null,
      "restaurant": null
    }
  }
]
```

## Petición 15 · POST /table-sessions/40/add-payment

- Authorization: `Bearer [jwt]`

```json
{
  "amount": 1
}
```

## Respuesta 15 · 201

```json
{
  "id": 40,
  "tableId": 5,
  "amountPaid": "1002.00",
  "tips": "0.00",
  "total": "4500.00",
  "requestingHelp": false,
  "createdAt": "2026-12-13T00:20:41.564Z",
  "closedAt": null
}
```
