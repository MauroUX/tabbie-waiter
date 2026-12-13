## Why

TK-12 ([issue #13](https://github.com/MauroUX/tabbie-waiter/issues/13), [ticket](../../../docs/backlog/tickets/TK-12-mandar-a-cocina.md)): "Órdenes" ya muestra los pedidos confirmados de cada mesa en "Pendientes" (TK-09), y `ClienteDeAcciones` ya manda una acción sin repetirla y actualiza mesas y solicitudes antes de terminar (TK-07). Falta la primera acción con pantalla: "Mandar a cocina" desde la tarjeta de la mesa (HU-04, RF-13). Con ella entran las reglas comunes de las acciones (0007): la revisión previa, el bloqueo y la actualización posterior, más el aviso de resultado de la guía (sección 4.10). Las tres quedan escritas una sola vez, para que las usen confirmar y eliminar una solicitud (TK-15) y cerrar una mesa (TK-16).

## What Changes

- **Las reglas comunes de las acciones (`comun/acciones/`, nuevo, DP-165):** `ReglasDeAcciones` toma la acción al tocar y bloquea su clave (la acción y su objetivo, como "mandar a cocina la mesa 4") hasta que termina (HU-04.h5). Después hace la revisión previa que le da la acción, manda las peticiones con `ClienteDeAcciones.ejecutar`, que no cambia, y deja el aviso de resultado. Las otras mesas siguen disponibles.
- **Dónde corre una acción (DP-166):** en un alcance de la app, no en el `viewModelScope` de una pantalla. Así no se corta si el mozo cambia de sección o si se cierra la actividad. Se corta solo si cambia la sesión (PA-2).
- **"Mandar a cocina" (`salon/`):**
  - el botón primario de lado a lado al pie de la tarjeta, solo en "Pendientes" y solo en las mesas con pedidos `confirmed`, sin confirmación (RNF-9);
  - la revisión previa con T05 (DP-168);
  - manda los pedidos que el mozo veía al tocar y que en la revisión siguen `confirmed` (DP-31);
  - un `PUT /orders/:id/send-to-kitchen` sin body por pedido (T08, C5), en serie y siguiendo aunque uno falle (DP-32);
  - el resultado por pedido, con lo que encontró la actualización (DP-169).
- **Los estados de la tarjeta durante el envío** (guía, sección 5.1):
  - disponible;
  - en curso ("Mandando…");
  - "Actualizando…" si algo falló;
  - terminada, con el aviso al pie;
  - a medias o fallida, con el aviso de error en la tarjeta;
  - pedido que llegó durante el envío, con el aviso de información;
  - nada para mandar, con el aviso al pie.
- **El aviso de resultado (`comun/ui/componentes/`, nuevo, DP-171):** `AvisoEnTarjeta` (error, éxito o información) y `AvisoAlPie`, con sus `@Preview` y sus capturas, listos para "Pagos".
- **T08 en `ApiTabbie`:** sin `@Body`, devuelve `Unit`: la app no lee la respuesta (DP-168).
- **Un punto de espera solo en la variante de depuración (DP-172):** frena la acción entre la revisión previa y el primer `PUT` mientras una prueba del dispositivo lo tiene armado. Así ESC-7 cancela el pedido después de la revisión, y la réplica lo rechaza (HU-04.h2).
- **Pruebas en el dispositivo (DP-173):** `MandarACocinaDispositivoTest` (HU-04.h2 con ESC-7 y HU-04.h5 con dos toques), con `android/scripts/cocina-en-dispositivo.sh` como la máquina; la evidencia va en `docs/evidencias/tk-12/`. HU-04.c1 en el dispositivo es el E2E del flujo principal, que no cambia (DP-107).
- **Registro de diagnóstico:**
  - la revisión previa, con los pedidos que se veían y los que se mandan;
  - cada envío y su resultado por pedido, por ID y sin cuerpos (PA-6);
  - lo que ya anota `ClienteDeAcciones`.
- **Textos** en `res/values/strings_ordenes.xml`, los de la guía (sección 6.3) y los dos del aviso al pie de un envío a medias que la guía no tenía (DP-170).
- **Documentación:**
  - DP-165 a DP-174 en su sección de `docs/backlog/tickets/README.md`;
  - `estructura.md` y `componentes.md`: dónde viven las reglas comunes;
  - la guía: los textos nuevos y el aviso al pie del envío a medias;
  - `android/CLAUDE.md`: la prueba nueva y su comando;
  - TK-15 y TK-16: cómo usan las reglas comunes.

## Capabilities

### New Capabilities

(Ninguna.)

### Modified Capabilities

- `ordenes`: entra "Mandar a cocina" (HU-04.c1, HU-04.h1, HU-04.h2, HU-04.h4 y HU-04.h5, este en parte).

## No-alcance

- **Cancelar pedidos** (HU-12) y la parte de HU-04.h5 que nombra la cancelación: ampliación.
- **El aviso de pedido confirmado y el contador que parpadea** (HU-03): ampliación.
- **Los cortes de punta a punta con Toxiproxy** (DP-20): ampliación.
- **`replica/` y `simulator/` no cambian:** T08 y ESC-7 son de TK-08.
- **`ClienteDeAcciones` no cambia.**
- **`sesion/`, `cobros/` y `MainActivity` no se tocan:** los cambian TK-11 y TK-14.
- **El E2E del flujo principal no cambia** (DP-107).
- **Lo que pone TK-10 en la tarjeta no entra:** la cabecera con el cronómetro y los comensales, y los montos. Los `@Preview` muestran solo lo que la tarjeta tiene hoy, como en TK-09 (DP-148).
