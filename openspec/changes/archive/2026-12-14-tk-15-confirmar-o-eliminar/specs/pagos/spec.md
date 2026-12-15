## MODIFIED Requirements

### Requirement: HU-06.c2 · Ítem de una solicitud presencial

Cada solicitud presencial SHALL verse como un ítem dentro de la tarjeta de su mesa, con el `testTag` `solicitud-<requestId>`, de la más antigua a la más nueva (guía, sección 5.5): el nombre del comensal (`userName`); el monto sin propina (`noTipAmount`, o `amount` si no viene), con el formato `$ 1.500,00` (guía, sección 6.1); "Propina $ 150,00" solo si `amount − noTipAmount` es mayor que cero; la etiqueta del medio de pago ("Efectivo" para `Cash`, "POS" para `POS`, comparados sin mayúsculas, y el valor tal cual para otro); y los botones "Confirmar pago" y "Eliminar". Lo que hacen "Confirmar pago" y "Eliminar" lo dice la capacidad `confirmar-o-eliminar` (TK-15). Una solicitud de MercadoPago (`method` `Mercadopago`, sin distinguir mayúsculas, o `requestId` que empieza con `mp-`) MUST NOT verse (DP-38).

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#camino-feliz-1) (DP-08).

> **HU-06.c2 · Ítem de una solicitud presencial**
>
> - **Dado** que el mozo está en "Pagos"
> - **Cuando** un comensal pide pagar en persona $1500
> - **Entonces** en la tarjeta de su mesa aparece un ítem con el nombre del comensal, $1500 y el tipo de pago que eligió
> - **Y** el ítem tiene los botones "Confirmar pago" y "Eliminar"

#### Scenario: HU-06.c2 · Una solicitud de $1500 por POS aparece en su mesa con el nombre, el monto, el tipo de pago y los dos botones

- **GIVEN** que el mozo está en "Pagos" con la mesa 1 activa
- **WHEN** un comensal de la mesa 1 pide pagar en persona $1500 por POS, con $150 de propina (`amount` 1650, `noTipAmount` 1500)
- **THEN** en `pagos-mesa-1` aparece un ítem con el nombre del comensal, "$ 1.500,00", "Propina $ 150,00" y "POS"
- **AND** el ítem tiene los botones "Confirmar pago" y "Eliminar"
- **AND** una solicitud con `method` `Mercadopago`, y otra con `requestId` `mp-…` y `method` `POS`, no aparecen en la tarjeta
- **AND** una solicitud sin propina (`amount` = `noTipAmount`) no muestra la línea de la propina
- Se prueba en la suite y en el dispositivo, con ESC-5 en la mesa 1 (`--monto 1500 --propina 150 --metodo POS`). Las de MercadoPago, solo en la suite: el simulador no las crea (DP-38).
