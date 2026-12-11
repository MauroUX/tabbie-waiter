## Why

TK-06 ([issue #7](https://github.com/MauroUX/tabbie-waiter/issues/7), [ticket](../../../docs/backlog/tickets/TK-06-aviso-y-reconexion.md)): hoy la app no sabe que perdió la comunicación. Una consulta que falla espera a la siguiente, y la conexión de eventos que se cae se anota y no se reabre (DP-111). RNF-4 pide que el mozo vea un aviso cuando pasan más de 5 s sin comunicación, que un corte corto no lo muestre, y que la app se recupere sola. Este cambio trae el Monitor de conexión y la reconexión, probados con MockWebServer (DP-04).

## What Changes

- **Monitor de conexión (nuevo, `comun/red/`):** el sondeo es la consulta periódica de las mesas (T05), que pasa de cada 5 s a cada 1 s. El Monitor muestra el aviso a los 6,5 s de la última respuesta del sondeo y lo quita con la primera respuesta que llega después. Cualquier respuesta HTTP cuenta como comunicación, también un 401 o un 500; un corte es no recibir respuesta. Cambia DP-25.
- **Una consulta que falla no muestra el aviso.** El alcance del ticket dice lo contrario, pero un corte de 3 s lo mostraría, y WS-c6 lo prohíbe. Mandan los criterios.
- **Recuperación:** al quitar el aviso, la T05 que llegó se anota como "actualización al reconectar"; Cobros corta la T06 y la ronda de T07 que estén colgadas y las saca en el momento; la conexión de eventos se reabre en el momento. Nada espera a una consulta colgada ni al próximo turno de 15 s. Solo consulta: ninguna acción que cambia datos.
- **Eventos, la reconexión:** cuando el Monitor muestra el aviso, cierra la conexión aunque no haya dado error, y no la reabre mientras dure. Se reabre apenas vuelve la comunicación. Si se cae sola con comunicación, la reabre con espera creciente: 0,5 s, 1 s, 2 s y 4 s de tope. Con un 401 no la reabre (la renovación es de la ampliación). Una apertura que no responde en 4 s cuenta como caída.
- **Registro de diagnóstico:** la aparición y la desaparición del aviso; el cierre de la conexión de eventos por el corte, la espera y la reapertura; y un origen nuevo, `reconexion`, con el que mesas, solicitudes y cobros se anotan siempre, aunque no hayan cambiado.
- **Salón:** se va `EstadoSalon.SinConexion`, que era provisorio (DP-111). Sin datos y sin comunicación, la pantalla sigue en "cargando" y el aviso del Monitor aparece arriba. "Volver a cargar" queda solo para el error.
- **`salon/Salon.kt`** se parte en un commit aparte, sin cambiar nada: modelos y estado, repositorio, ViewModel y pantalla.
- **Pruebas:** la lógica y los bordes con tiempo virtual en la suite de siempre, más dos pruebas cortas de punta a punta con MockWebServer. Las repeticiones de WS-c5, WS-c6, WS-c7 y WS-c9 en tiempo real, con las dos formas de corte, van en una clase aparte que no corre en la CI. La tabla y los registros quedan en `docs/evidencias/tk-06/`.
- **Documentación:** DP-115 a DP-123 en `docs/backlog/tickets/README.md`, y DP-25, DP-111, `componentes.md`, `walking-skeleton.md`, los tickets TK-06 y TK-09 y `android/CLAUDE.md` al día.

## Capabilities

### New Capabilities

(Ninguna.)

### Modified Capabilities

- `app-base`: WS-c1 cambia el intervalo de T05 (de 5 s a 1 s, DP-115), y entran WS-c5, WS-c6, WS-c7 y WS-c9.

## No-alcance

- El aviso con diseño, en la navegación principal: TK-09 (HU-02.h6). El de este cambio es el componente `AvisoSinConexion` que ya existe, arriba de la pantalla sin diseño del Salón.
- Los cortes de punta a punta con Toxiproxy (WS-c8): ampliación (DP-04).
- La renovación del JWT, la que falla por la red (que también cuenta como corte) y reabrir la conexión de eventos después de un 401: ampliación.
- Lo emitido durante un corte (WS-c8): la actualización al reconectar lo trae, pero no se mide acá.
- `replica/` y `simulator/` no se tocan.
