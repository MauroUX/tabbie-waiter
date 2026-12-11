## Context

Ver proposal.md ("Why"). Hoy `RepositorioDeSalon` no guarda nada, `SalonViewModel` consulta T05 una vez al entrar, y `ClienteHttp` le pone 10 s de espera a todo lo que no es una consulta. Restricciones:

- **0006 y DP-25:** una conexión de eventos, T05 cada 5 s, T06 y T07 cada 15 s. La conexión no tiene heartbeat: el silencio no es un error.
- **DP-26 y DP-27:** un solo cliente, sin reintentos, 4 s para las consultas.
- **0005 y PA-6:** el estado vive en memoria, y al registro no llega nada sensible.
- **DP-101:** la contraseña entra solo por `pruebas-en-dispositivo.sh`, y la sesión vive en memoria: si la app se cierra, hay que volver a iniciar sesión.

## Goals / Non-Goals

**Goals:** que los eventos y las consultas alimenten un solo estado, con un orden que no dependa de la suerte, y medir WS-c2 y WS-c3 de forma que los números se puedan repetir.

**Non-Goals:** la reconexión, el aviso y todo lo de proposal.md, "No-alcance".

## Decisions

Van como DP en `docs/backlog/tickets/README.md`. El contrato de cada pieza, los bordes y los tests son del plan.

### D1 · El stream sale del mismo cliente, sin tope de espera (DP-108)

`cliente.newBuilder()` con `callTimeout` y `readTimeout` en 0. Comparte con el cliente base las conexiones, el despachador, el interceptor que pone el JWT y la falta de reintentos: no es otro cliente armado aparte. La conexión conserva sus 10 s para abrirse.

**Descartado:** un interceptor que cambie la espera por llamada. El `callTimeout` no se puede cambiar así (DP-100).

### D2 · El estado vive en los repositorios, y la sesión lo arranca y lo frena (DP-109)

`RepositorioDeSalon` y `RepositorioDeCobros` son únicos en la app y exponen su estado como `StateFlow`. Una pieza de la aplicación observa la sesión: cuando la hay, abre los eventos y arranca las consultas; cuando se va, los cancela y vacía el estado. Los ViewModels solo leen.

**Descartado:** que las arranque el ViewModel. Las de Cobros no tienen pantalla hasta TK-14, y el contador de "Órdenes" tiene que andar con otra pantalla a la vista.

### D3 · Una consulta a la vez por tipo, y el evento gana (DP-110)

- T05 y T06 tienen, cada una, a lo sumo una consulta en curso.
- Un evento que llega durante la consulta periódica la cancela. Con un pedido sale otra T05, con origen "evento". Con una solicitud, el cambio se aplica en el momento y sale otra T06; si todavía no respondió ninguna, solo sale la T06, para no mostrar una lista parcial.
- Si el evento llega durante una consulta que ya pidió otro evento, esa termina y después sale una más. Así una ráfaga no la cancela sin fin.
- **Lo que queda:** si la consulta periódica trae el pedido antes de que llegue su evento, el origen es "consulta" y así se anota. Son milisegundos: la réplica emite apenas confirma. Si pasa en la medición, esa repetición no cumple y la ve el humano.
- **T06 no trae orden:** lo que ya estaba conserva su lugar y lo nuevo va al final, así un cambio de orden no se anota como un cambio.

**Descartado:** numerar las consultas y tirar las viejas. Evita pisar lo nuevo, pero no resuelve el origen.

### D4 · Lo que falla, sin TK-06 (DP-111)

- **Consulta fallida con datos:** conserva lo último, lo anota y espera a la siguiente. **Sin datos todavía:** la pantalla muestra el error o "sin conexión", como hoy, y la próxima consulta la puede recuperar sola.
- **Conexión de eventos caída o rechazada:** se anota y no se reabre. Desde ahí, los cambios llegan por la consulta.

### D5 · T07 va de a una mesa por vez (DP-112)

OkHttp admite 5 peticiones a la vez por host, y la conexión de eventos ocupa una para siempre. Con T07 en paralelo, seis mesas llenan el cupo, T05 espera en la cola y sus 4 s vencen sin haber salido: un corte falso. En serie, el máximo es cuatro, y queda una para las acciones de TK-07.

### D6 · La medición (DP-113)

- **Relojes:** se comparan el del emulador, el de la máquina y el del contenedor, antes y después de cada repetición. La demora se corrige con esa diferencia y se le suma la incertidumbre de la comparación: lo que no se sabe cuenta en contra.
- **Coordinación:** una prueba en el dispositivo inicia sesión y deja la app abierta. Desde la máquina, un script espera a que se abra la conexión, corre los escenarios de a uno, con una pausa variable antes de cada uno, y cruza los dos registros por el ID.
- **Sin descartes:** si una repetición pasa de 2 s o no llegó por evento, el script lo dice y termina en error, con la tabla completa.

### D7 · Una conexión sin uso dura 4 s en la app (DP-114)

La réplica (Node) cierra a los 5 s una conexión sin uso, y OkHttp la guardaba 5 minutos. Con una consulta cada 5 s, a veces reusaba una recién cerrada, y fallaba como un corte. Lo encontró la primera tanda de la medición.

**Descartado:** dejar que OkHttp reintente. Repetiría también las acciones (DP-27).

## Risks / Trade-offs

- [Una caída de la conexión a mitad de la medición no se recupera hasta TK-06] → Las repeticiones que siguen salen con origen "consulta" y la tanda falla a la vista. Se vuelve a medir entera, con el OK del humano.
- [El reloj del contenedor se corrige de golpe cada unos 30 s] → El script espera a esa corrección antes de cada repetición. La comparación de antes y la de después tienen que coincidir: si no, la repetición no vale, la tanda falla y se informa.
- [La réplica no emite `in-person-payment-request-deleted` hasta TK-13] → Se prueba con MockWebServer, y proposal.md lo dice.
- [Cambian tests congelados de TK-04] → Solo los que dicen lo contrario de este ticket; cada uno va en el plan, con su motivo.
