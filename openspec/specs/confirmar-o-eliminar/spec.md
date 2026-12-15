# confirmar-o-eliminar Specification

## Purpose

Confirmar y eliminar una solicitud de cobro presencial desde "Pagos": confirmar, con el diálogo de RNF-9 y una revisión previa que no deja cobrar dos veces la misma solicitud; eliminar, sin confirmación; y, en las dos, sin repetir la acción y diciendo el resultado con lo que encontró la actualización.

## Requirements

### Requirement: HU-07.c1 · Diálogo de confirmación

Tocar "Confirmar pago" en una solicitud presencial con comensal identificado SHALL abrir el diálogo "¿Confirmar el pago de la mesa N?" (DS-31), con los pares "Comensal" (el nombre, o "Comensal sin nombre"), "Monto" (`noTipAmount`, o `amount` si no viene), "Propina" (`amount − noTipAmount`, o `$ 0,00`), "Total con propina" (`amount`) y "Tipo de pago" ("Efectivo", "POS" o el valor tal cual), con el formato de la guía (6.1), la línea "A lo pagado de la mesa se suma el monto, sin la propina." y los botones "Volver" y "Confirmar pago" (guía, 4.8 y 6.3; P-07). Abrir el diálogo MUST NOT mandar ninguna petición. El diálogo SHALL mostrar los datos de la solicitud tal como estaba al tocar, aunque después cambie o deje de verse: lo que pasa con ella lo decide la revisión previa al confirmar.

Criterio heredado, copiado tal cual de [HU-07](../../../../../docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md#camino-feliz) (DP-08).

> **HU-07.c1 · Diálogo de confirmación**
>
> - **Dado** que una solicitud presencial identifica al comensal
> - **Cuando** el mozo aprieta "Confirmar pago" en su ítem
> - **Entonces** aparece un diálogo de confirmación con el comensal, el monto, la propina y el tipo de pago de la solicitud

#### Scenario: HU-07.c1 · "Confirmar pago" abre el diálogo con el comensal, el monto, la propina, el total y el tipo de pago, sin mandar nada

- **GIVEN** que la mesa 1 tiene una solicitud de Gonzalo (`userId` 12) con `amount` 1650, `noTipAmount` 1500 y `method` `POS`
- **WHEN** el mozo toca "Confirmar pago" en su ítem
- **THEN** aparece el diálogo "¿Confirmar el pago de la mesa 1?" con "Comensal" Gonzalo, "Monto" `$ 1.500,00`, "Propina" `$ 150,00`, "Total con propina" `$ 1.650,00` y "Tipo de pago" POS, la línea de DS-31, "Volver" y "Confirmar pago"
- **AND** no salió ninguna petición a `/pay` ni a T06
- **AND** si la solicitud deja de verse con el diálogo abierto (un evento o una T06), el diálogo sigue con los mismos datos
- Se prueba en la suite (el ViewModel, el diálogo con Compose UI test y MockWebServer) y en el dispositivo, con ESC-5 en la mesa 1 (`--monto 1500 --propina 150 --metodo POS`).

### Requirement: HU-07.c2 · Confirmar el pago

Confirmar en el diálogo SHALL lanzar la acción de confirmar con los datos que mostró el diálogo. La acción SHALL hacer primero una revisión previa con T06 y, solo si la solicitud sigue con el mismo comensal, monto, propina, tipo de pago y sesión, mandar un solo `POST /table-sessions/<sesión de la solicitud>/pay` con `paymentRequestId`, `userId` (número), `amount`, `noTipAmount` (números, sin pasar por punto flotante), `method` y `prepaid` falso, sin `order`, `orderIds`, `lineItemIds` ni `sessionId` (DP-155, DP-158). Mientras corre, el diálogo SHALL mostrar "Confirmando…" con "Volver" deshabilitado, y ni el velo ni "Atrás" lo cierran; detrás, "Confirmar pago" en curso y "Eliminar" deshabilitado (P-08). Después SHALL actualizar mesas y solicitudes y, si salió bien, cerrar el diálogo, dejar de ver la solicitud y avisar al pie "Pago de <comensal> confirmado en la mesa N." (P-09). En el lote 1, "el ítem queda marcado como pagado" es que la solicitud deja de verse (DP-38).

Criterio heredado, copiado tal cual de [HU-07](../../../../../docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md#camino-feliz) (DP-08). **En el lote 1:** "el ítem queda marcado como pagado" se comprueba con HU-13; acá, que lo pagado de la mesa sube y que la solicitud deja de verse (DP-38).

> **HU-07.c2 · Confirmar el pago**
>
> - **Dado** que el diálogo de confirmación está abierto
> - **Cuando** el mozo confirma
> - **Entonces** el ítem queda marcado como pagado
> - **Y** lo pagado de la mesa sube en el monto de la solicitud sin la propina

#### Scenario: HU-07.c2 · Confirmar manda un solo T12 con los campos de DP-155, la solicitud deja de verse y lo pagado sube en 1500

- **GIVEN** el diálogo abierto para la solicitud de Gonzalo de la mesa 1 (`amount` 1650, `noTipAmount` 1500, `POS`), con lo pagado de la mesa en P
- **WHEN** el mozo toca "Confirmar pago" en el diálogo
- **THEN** sale una T06 y después un solo `POST /table-sessions/<sesión>/pay` con `{"paymentRequestId": "<id>", "userId": 12, "amount": 1650, "noTipAmount": 1500, "method": "POS", "prepaid": false}` y nada más
- **AND** el diálogo muestra "Confirmando…" con "Volver" deshabilitado mientras la acción corre
- **AND** después de la actualización, la solicitud ya no está en `pagos-mesa-1`, el indicador baja en uno, lo pagado de la mesa es P + 1500 y el aviso al pie dice "Pago de Gonzalo confirmado en la mesa 1."
- **AND** el registro de diagnóstico tiene una sola línea `accion enviada` con `accion=confirmar-pago`
- Se prueba en la suite (MockWebServer) y en el dispositivo, con ESC-1, pedidos de ESC-2 y ESC-5 en la mesa 1; lo pagado, en el estado del Salón y en la tarjeta de "Órdenes" (después del rebase sobre TK-10).

### Requirement: HU-07.c3 · Eliminar una solicitud

Tocar "Eliminar" en cualquier solicitud de "Pagos" SHALL mandar un solo `DELETE /payments/in-person-requests/<requestId>`, sin diálogo ni otra confirmación (RNF-9, guía 4.3). Mientras corre, "Eliminar" SHALL mostrar "Eliminando…" y "Confirmar pago" quedar deshabilitado (P-06). Después SHALL actualizar mesas y solicitudes; si la solicitud ya no está, SHALL dejar de verse, el indicador bajar en uno y avisar al pie "Solicitud de <comensal> eliminada en la mesa N." o, sin comensal, "Solicitud sin comensal eliminada en la mesa N." (P-06b).

Criterio heredado, copiado tal cual de [HU-07](../../../../../docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md#camino-feliz) (DP-08).

> **HU-07.c3 · Eliminar una solicitud**
>
> - **Dado** que una solicitud no corresponde
> - **Cuando** el mozo aprieta "Eliminar"
> - **Entonces** la solicitud desaparece de la tarjeta de su mesa
> - **Y** el número de "Pagos" baja en uno
> - **Y** la app no pide confirmación antes de eliminarla

#### Scenario: HU-07.c3 · "Eliminar" manda un solo T13 sin diálogo, la solicitud desaparece y el indicador baja en uno

- **GIVEN** que la mesa 2 tiene una solicitud de Carla y el indicador sobre "Pagos" está en N
- **WHEN** el mozo toca "Eliminar" en su ítem
- **THEN** no aparece ningún diálogo, y sale un solo `DELETE /payments/in-person-requests/<id>`
- **AND** mientras corre, el ítem muestra "Eliminando…" y "Confirmar pago" deshabilitado
- **AND** después de la actualización, la solicitud ya no está en `pagos-mesa-2`, el indicador está en N − 1 y el aviso al pie dice "Solicitud de Carla eliminada en la mesa 2."
- **AND** con una solicitud sin comensal (ESC-6), el aviso dice "Solicitud sin comensal eliminada en la mesa 2."
- Se prueba en la suite y en el dispositivo, con ESC-5 y ESC-6 en la mesa 2.

### Requirement: HU-07.h1 · Confirmar o eliminar falla

Si la petición de confirmar o de eliminar termina rechazada, sin respuesta (10 s) o fallida (DP-151), la app MUST NOT repetirla, ni ella ni el cliente HTTP (RNF-6, DP-150). Hasta que termina la actualización de mesas y solicitudes, el diálogo SHALL estar cerrado y el botón de la acción seguir en curso con "Actualizando…", con el otro botón deshabilitado (P-08b). Después, el resultado SHALL decirse con lo que encontró la actualización (como DP-169), que es lo que trajo su propia T06, aunque un evento llegue mientras está en curso (DP-211):

- **La solicitud ya no está:** aviso al pie "La solicitud de <comensal> en la mesa N ya no está. Revisa lo pagado de la mesa." (P-10b). Si el cobro se había registrado, lo pagado subió y "Confirmar pago" ya no se ve.
- **La solicitud sigue:** aviso de error dentro de la solicitud, arriba de "Confirmar pago", que vuelve a estar disponible: "No se pudo confirmar el pago, y la solicitud sigue pendiente. Puedes volver a intentar." o "No se pudo eliminar la solicitud, y sigue en la mesa. Puedes volver a intentar." (P-10). Queda hasta la próxima acción sobre esa solicitud.
- **La actualización falló:** al confirmar, aviso de error dentro de la solicitud "No se pudo confirmar el pago, y no se pudo revisar si se registró. Revisa lo pagado de la mesa antes de volver a intentar." (DP-211); al eliminar, el de "La solicitud sigue".

Un `DELETE` con 404 (DP-159) es un rechazo: se dice igual, con lo que encontró la actualización.

Criterio heredado, copiado tal cual de [HU-07](../../../../../docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md#huecos) (DP-08).

> **HU-07.h1 · Confirmar o eliminar falla** (RNF-6, M-2)
>
> - **Dado** que el mozo confirmó un pago o eliminó una solicitud
> - **Cuando** la acción falla o no responde
> - **Entonces** la app no la repite sola
> - **Y** actualiza las solicitudes antes de dejar intentarla de nuevo
> - **Y** si el cobro se había registrado, el ítem aparece como pagado y ya no tiene "Confirmar pago"

#### Scenario: HU-07.h1 · Un T12 o un T13 que falla o no responde sale una sola vez, se actualiza antes de volver a habilitar y el aviso dice lo que encontró la actualización

- **GIVEN** la solicitud de Gonzalo de la mesa 1, confirmada desde el diálogo o eliminada
- **WHEN** la petición termina con 500, con un corte de la conexión o sin respuesta a los 10 s
- **THEN** MockWebServer recibió una sola petición de la acción, y ninguna más después
- **AND** el diálogo se cerró y el botón de la acción muestra "Actualizando…", con el otro deshabilitado, hasta que T05 y T06 de la actualización responden
- **AND** si la T06 de la actualización ya no trae la solicitud, el aviso al pie dice "La solicitud de Gonzalo en la mesa 1 ya no está. Revisa lo pagado de la mesa." y "Confirmar pago" no se ve (P-10b)
- **AND** si la trae, el aviso de error está dentro de la solicitud y "Confirmar pago" vuelve a estar disponible (P-10)
- **AND** si la actualización no responde, el aviso de error de DP-211 está dentro de la solicitud, al confirmar, y el de eliminar sigue siendo "No se pudo eliminar…"
- **AND** un `DELETE` que responde 404 se dice igual, con lo que encontró la actualización
- **AND** si llega el evento de otra solicitud mientras la T06 de la actualización está en curso, y esa T06 ya no trae la solicitud, el aviso es igual el de P-10b, al confirmar y al eliminar
- Se prueba en la suite (MockWebServer, en tiempo virtual) y, en el dispositivo, el rechazo de T12 con una solicitud cuyo `noTipAmount` supera el total de la mesa (400, DP-138), que deja la solicitud (P-10).

### Requirement: HU-07.h2 · Con dos tablets: la misma solicitud se confirma en las dos

La revisión previa de confirmar SHALL ser una T06 propia, que sale después del toque, y SHALL decidir con lo que trajo esa T06, aunque llegue mientras está en curso un evento que agrega o quita otra solicitud. Si mientras está en curso llega el evento que quita esa misma solicitud, la acción MUST NOT mandar T12 aunque la T06 la traiga, y SHALL avisar como si no estuviera (P-11), con `motivo=ya-no-esta` (DP-206). Si la T06 no trae la solicitud, la acción MUST NOT mandar T12 y SHALL avisar al pie "La solicitud de <comensal> en la mesa N ya no está. No se confirmó ningún pago." (P-11); si la trae con otro comensal, monto, propina, tipo de pago o sesión que los del diálogo, MUST NOT mandar T12 y SHALL avisar dentro de la solicitud "La solicitud cambió desde que la abriste, y no se confirmó ningún pago. Revísala y vuelve a intentar." (DP-210); si la T06 falla, MUST NOT mandar T12 y SHALL avisar dentro de la solicitud "No se pudo revisar la solicitud, y no se confirmó ningún pago. Puedes volver a intentar." (DP-210). Confirmar y eliminar la misma solicitud SHALL bloquearse entre sí: con una de las dos en curso, la otra MUST NOT salir.

Criterio heredado, copiado tal cual de [HU-07](../../../../../docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md#huecos) (DP-08).

> **HU-07.h2 · Con dos tablets: la misma solicitud se confirma en las dos** (M-2, RNF-2, README: comportamientos entre tablets y riesgos aceptados)
>
> - **Dado** que las tablets A y B muestran la misma solicitud
> - **Cuando** la tablet A la confirma y, antes de que la tablet B se actualice, el mozo de la tablet B también la confirma
> - **Entonces** la tablet B actualiza las solicitudes antes de confirmar
> - **Y** como la solicitud ya no está, no la confirma
> - **Y** avisa que la solicitud ya no está
> - **Y** queda un solo cobro registrado

#### Scenario: HU-07.h2 · Con la solicitud confirmada en otra tablet mientras el diálogo está abierto, la app revisa T06, no manda T12, avisa que ya no está y lo pagado sube una sola vez

- **GIVEN** la solicitud de Gonzalo de la mesa 1 en la pantalla, con lo pagado de la mesa en P y el total de la mesa de al menos el doble de su `noTipAmount`
- **AND** el diálogo de confirmación abierto en la app (la tablet B)
- **WHEN** la tablet A la confirma (`simulador confirmar-otra-tablet --mesa 1`), y después el mozo de la app toca "Confirmar pago" en el diálogo
- **THEN** la app manda una T06 y ningún `POST …/pay`
- **AND** el aviso al pie dice "La solicitud de Gonzalo en la mesa 1 ya no está. No se confirmó ningún pago." y la solicitud ya no está en la tarjeta (P-11)
- **AND** lo pagado de la mesa es P + `noTipAmount`: subió una sola vez
- **AND** el registro de diagnóstico tiene `accion sin actuar` con `motivo=ya-no-esta` y ninguna `accion enviada` de esa acción
- Se prueba en la suite (MockWebServer: la T06 de la revisión sin la solicitud; la T06 con la solicitud cambiada; la T06 que falla; un evento de otra solicitud que llega durante la T06; el evento que quita esa misma solicitud durante la T06, que trae la solicitud vieja, sin ningún T12; confirmar y eliminar lanzados a la vez, en los dos órdenes, con una sola petición) y en el dispositivo con `confirmar-otra-tablet`. Sin la revisión previa, la prueba del dispositivo falla: lo pagado sube dos veces.

### Requirement: HU-07.h4 · Cancelar el diálogo

"Volver", el velo y "Atrás" SHALL cerrar el diálogo de confirmación sin mandar ninguna petición, y la solicitud SHALL seguir en la lista como estaba.

Criterio heredado, copiado tal cual de [HU-07](../../../../../docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md#huecos) (DP-08).

> **HU-07.h4 · Cancelar el diálogo** (RNF-9)
>
> - **Dado** que el diálogo de confirmación está abierto
> - **Cuando** el mozo lo cancela
> - **Entonces** no se registra ningún cobro
> - **Y** la solicitud sigue en la lista, sin cambios

#### Scenario: HU-07.h4 · "Volver", el velo o "Atrás" cierran el diálogo sin ninguna petición, y la solicitud sigue igual

- **GIVEN** el diálogo abierto para la solicitud de Gonzalo de la mesa 1, con lo pagado de la mesa en P
- **WHEN** el mozo toca "Volver", o toca el velo, o aprieta "Atrás"
- **THEN** el diálogo se cierra y no salió ninguna petición (ni T06 de revisión ni `/pay`)
- **AND** la solicitud sigue en `pagos-mesa-1` con el mismo nombre, monto, propina y tipo de pago, y "Confirmar pago" disponible
- **AND** lo pagado de la mesa sigue en P
- Se prueba en la suite (Compose UI test con MockWebServer) y en el dispositivo, con "Volver".

### Requirement: HU-07.h5 · Solicitud sin comensal identificado

Con una solicitud sin comensal identificado (DP-186), "Confirmar pago" SHALL estar deshabilitado con la explicación de DS-26 (P-05), y la acción de confirmar, aunque se la lance por fuera del botón, MUST NOT mandar ninguna petición (ni la T06 de la revisión ni T12): C11 escribe lo pagado antes de rechazar (DP-156). "Eliminar" SHALL seguir disponible.

Criterio heredado, copiado tal cual de [HU-07](../../../../../docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md#huecos) (DP-08).

> **HU-07.h5 · Solicitud sin comensal identificado** (RF-25, C11, README)
>
> - **Dado** que una solicitud no identifica al comensal
> - **Cuando** el mozo intenta confirmarla
> - **Entonces** la app no la confirma
> - **Y** le explica que registre el monto como cobro manual y después elimine la solicitud
> - **Y** lo pagado de la mesa no cambia

#### Scenario: HU-07.h5 · Con `userId` "guest", "Confirmar pago" está deshabilitado, la acción no manda ninguna petición y lo pagado no cambia

- **GIVEN** que la mesa 3 tiene una solicitud de ESC-6 (`userId` "guest") y lo pagado de la mesa está en P
- **WHEN** el mozo toca "Confirmar pago" en su ítem, y la acción de confirmar se lanza directo sobre esa solicitud
- **THEN** no se abre el diálogo, el ítem muestra la explicación "No se puede confirmar sin comensal. Registra el monto como cobro manual y después elimina esta solicitud." y "Eliminar" sigue disponible
- **AND** MockWebServer no recibió ninguna petición a `/pay` ni a T06, y el registro tiene `accion sin actuar` con `motivo=sin-comensal`
- **AND** lo pagado de la mesa sigue en P
- Se prueba en la suite (MockWebServer, con `"guest"`, `"0"`, `"-1"` y ausente, y el control positivo `"12"`) y en el dispositivo, con ESC-6 en la mesa 3.
