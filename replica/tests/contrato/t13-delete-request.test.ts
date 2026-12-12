// Change tk-13-simulador-pagos · spec contrato-replica · requirement
// "Contrato T13 · `DELETE /payments/in-person-requests/:requestId` y el evento `in-person-payment-request-deleted`".
// Scenarios: "El mozo elimina una solicitud de su restaurante, T06 deja de traerla y el evento llega por
// `/sse/waiters`", "La misma solicitud eliminada dos veces: la segunda vez, 404 y ningún evento" y "T13 rechaza sin
// JWT, con un rol sin acceso, sin restaurante y con una solicitud de otro restaurante".
// Decisiones: DP-159 (guards J + R con admin, waiter y backoffice; búsqueda solo en la clave del restaurante del
// usuario, con un solo DEL; 200 con {requestId, restaurantId}; 404 y ningún evento si no borró nada; 403 sin
// restaurante, como T06 por DP-81), DP-160 (el evento y su data), DP-52 (OpenAPI: la respuesta, con la entrada de T13,
// y el data del evento, con el esquema de componente EventoSolicitudEliminada).
// Restaurantes, mozos y mesas los inserta cada describe (apoyo/pagos.ts, `conRestaurante`); el segundo mozo y el admin
// sin restaurante, el beforeAll del describe que los usa. Las solicitudes de cobro se crean por
// `POST /payments/in-person-request`, y los streams se abren después, para que T17 no se mezcle.
// "Ningún evento": ventana fija de 1,5 s en /sse/waiters (apoyo/eventos.ts).
import { randomUUID } from 'node:crypto';
import { exigirEstado, exigirOpenApi, unirseOk } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { erroresContraEsquema } from '../apoyo/esquemas';
import { abrirEventos } from '../apoyo/eventos';
import type { EventoRecibido } from '../apoyo/eventos';
import { jwtVigente } from '../apoyo/jwt';
import {
  conRestaurante,
  eliminarSolicitud,
  EVENTO_SOLICITUD_ELIMINADA,
  idsOrdenados,
  pedirCobroOk,
  RUTA_OPENAPI_TK13,
  solicitudesOk,
} from '../apoyo/pagos';
import { claveDeSolicitud } from '../apoyo/redis';

/** Una solicitud de cobro de la mesa, por POST /payments/in-person-request, con el JWT del invitado. */
async function solicitudDeLaMesa(
  invitado: { userId: number; jwt: string },
  restaurantId: string,
  tableNumber: number,
  tableSessionId: number,
  monto: number,
): Promise<string> {
  const solicitud = await pedirCobroOk(invitado.jwt, {
    userId: invitado.userId,
    userName: 'Invitado T13 de Prueba',
    restaurantId,
    tableNumber,
    tableSessionId,
    amount: monto,
    noTipAmount: monto,
    method: 'Cash',
  });
  return String(solicitud.id);
}

const esEliminada = (evento: EventoRecibido): boolean => evento.tipo === EVENTO_SOLICITUD_ELIMINADA;

describe('T13 · el mozo elimina una solicitud de su restaurante', () => {
  const contexto = conRestaurante('T13 Eliminar', { mesas: [1], precios: [] });

  test('T13 · El mozo elimina una solicitud de su restaurante, T06 deja de traerla y el evento llega por `/sse/waiters`', async () => {
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    // Dos solicitudes de cobro de la mesa 1 en Redis.
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const una = await solicitudDeLaMesa(invitado, r.id, 1, sesionId, 1000);
    const otra = await solicitudDeLaMesa(invitado, r.id, 1, sesionId, 2000);
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual([una, otra].sort());
    // /sse/waiters del restaurante abierto.
    const stream = await abrirEventos(jwtMozo);
    contexto.streams.push(stream);

    const respuesta = await eliminarSolicitud(jwtMozo, una);

    // 200 con {requestId, restaurantId} (DP-159).
    exigirEstado('T13', respuesta, 200);
    expect(respuesta.body).toEqual({ requestId: una, restaurantId: r.id });
    // El stream recibe in-person-payment-request-deleted con data {requestId, restaurantId} (C9, DP-160).
    const evento = await stream.esperar(
      (recibido) => esEliminada(recibido) && (recibido.data as Registro | undefined)?.requestId === una,
    );
    expect(evento.data).toEqual({ requestId: una, restaurantId: r.id });
    // T06 ya no trae esa solicitud y sigue trayendo la otra.
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual([otra]);
    // La respuesta y el data del evento validan contra sus entradas en docs/api/openapi.yaml.
    exigirOpenApi({ ruta: RUTA_OPENAPI_TK13.eliminarSolicitud, metodo: 'delete', codigo: 200 }, respuesta.body);
    expect(erroresContraEsquema('EventoSolicitudEliminada', evento.data)).toEqual([]);
  });
});

describe('T13 · la misma solicitud eliminada dos veces', () => {
  const contexto = conRestaurante('T13 Dos Veces', { mesas: [1], precios: [] });
  /** El segundo mozo del restaurante. */
  let segundoMozo = 0;

  beforeAll(async () => {
    segundoMozo = await contexto.sembrado().insertar('user', {
      email: `mozo-t13-dos-veces-${randomUUID()}@example.com`,
      role: 'waiter',
      isGuest: 0,
      name: 'Segundo Mozo T13 de Prueba',
      restaurantId: contexto.restaurante().id,
    });
  });

  test('T13 · La misma solicitud eliminada dos veces: la segunda vez, 404 y ningún evento', async () => {
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    // Una solicitud de cobro del restaurante del mozo.
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const solicitud = await solicitudDeLaMesa(invitado, r.id, 1, sesionId, 1000);
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual([solicitud]);
    const stream = await abrirEventos(jwtMozo);
    contexto.streams.push(stream);

    // Dos mozos del restaurante la eliminan a la vez.
    const respuestas = await Promise.all([
      eliminarSolicitud(jwtMozo, solicitud),
      eliminarSolicitud(jwtVigente(segundoMozo, 'waiter'), solicitud),
    ]);

    // Una responde 200 y la otra 404, y el stream recibe un solo in-person-payment-request-deleted (DP-159).
    expect(respuestas.map((respuesta) => respuesta.status).sort()).toEqual([200, 404]);
    const eventos = await stream.eventosTrasLaVentana();
    expect(eventos.filter(esEliminada).map((evento) => evento.data)).toEqual([
      { requestId: solicitud, restaurantId: r.id },
    ]);
  });
});

describe('T13 · rechazos', () => {
  const contexto = conRestaurante('T13 Rechazos', { mesas: [1], precios: [] });
  /** Un usuario `admin` sin restaurante. */
  let adminSinRestaurante = 0;

  beforeAll(async () => {
    adminSinRestaurante = await contexto.sembrado().insertar('user', {
      email: `admin-t13-sin-restaurante-${randomUUID()}@example.com`,
      role: 'admin',
      isGuest: 0,
      name: 'Admin Sin Restaurante T13 de Prueba',
      restaurantId: null,
    });
  });

  test('T13 · T13 rechaza sin JWT, con un rol sin acceso, sin restaurante y con una solicitud de otro restaurante', async () => {
    const redis = contexto.redis();
    const a = contexto.restaurante();
    const b = contexto.otro();
    const jwtMozoA = jwtVigente(a.mozo, 'waiter');
    const jwtMozoB = jwtVigente(b.mozo, 'waiter');
    // Una solicitud de cobro del restaurante A.
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(a.id, 1, invitado.userId)).id);
    const solicitud = await solicitudDeLaMesa(invitado, a.id, 1, sesionId, 1000);
    expect(idsOrdenados(await solicitudesOk(jwtMozoA))).toEqual([solicitud]);
    // Un id que no existe en el restaurante A: un uuid nuevo, comprobado contra Redis.
    const inexistente = randomUUID();
    expect(await redis.exists(claveDeSolicitud(a.id, inexistente))).toBe(0);
    // /sse/waiters abierto en A y en B.
    const streamA = await abrirEventos(jwtMozoA);
    const streamB = await abrirEventos(jwtMozoB);
    contexto.streams.push(streamA, streamB);

    const respuestas = [
      await eliminarSolicitud(undefined, solicitud),
      // El invitado tiene rol user (DP-72).
      await eliminarSolicitud(invitado.jwt, solicitud),
      await eliminarSolicitud(jwtVigente(adminSinRestaurante, 'admin'), solicitud),
      await eliminarSolicitud(jwtMozoB, solicitud),
      await eliminarSolicitud(jwtMozoA, inexistente),
    ];

    // 401, 403, 403, 404 y 404 (fila T13, DP-81, DP-159).
    expect(respuestas.map((respuesta) => respuesta.status)).toEqual([401, 403, 403, 404, 404]);
    // La solicitud sigue en T06 del mozo de A, y ningún stream recibe un evento.
    expect(idsOrdenados(await solicitudesOk(jwtMozoA))).toEqual([solicitud]);
    expect(await streamA.eventosTrasLaVentana()).toEqual([]);
    expect(streamB.eventos).toEqual([]);
  });
});
