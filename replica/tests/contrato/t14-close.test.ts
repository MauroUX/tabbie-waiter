// Change tk-08-simulador-ordenes · spec contrato-replica · requirement "Contrato T14 · PATCH /table-sessions/close/:id".
// Scenarios: "T14 cierra la sesión, libera la mesa y borra sus solicitudes", "Volver a cerrar una sesión cerrada libera
// la mesa aunque tenga otra sesión activa (C13)" y "T14 rechaza un id inválido o inexistente".
// Decisiones: DP-129 (efecto, respuesta y rechazos), DP-128 (las solicitudes de la sesión en Redis), DP-81 (T06),
// DP-52 (OpenAPI). O3 se reproduce a propósito (DP-50): T14 no tiene guard y se llama sin Authorization. C13 también:
// volver a cerrar una sesión cerrada libera la mesa aunque tenga otra sesión activa.
// "La sesión cerrada del scenario anterior" de C13: el test cierra su propia sesión vieja en la base, con un closedAt
// literal, para no depender del orden de los tests y para ver que T14 lo reescribe.
import { randomUUID } from 'node:crypto';
import { abrirConexion, Sembrado } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { exigirEstado, exigirOpenApi, Invitados, mesasActivas, unirseOk } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica, idInexistente } from '../apoyo/limpieza';
import {
  cerrarEnLaBase,
  cerrarSesion,
  FECHA_SIN_FRACCION,
  INSTANTE_VIEJO_ISO,
  leerMesa,
  leerMesas,
  leerSesion,
  RUTA_OPENAPI,
  solicitudesDeCobro,
} from '../apoyo/mozo';
import { borrarSolicitudesDe, claveDeSolicitud, conectarRedis } from '../apoyo/redis';
import type { ClienteRedis } from '../apoyo/redis';
import { sembrarRestaurante } from '../apoyo/restaurante';
import type { RestauranteDePrueba } from '../apoyo/restaurante';

/** Vencimiento de las solicitudes que escribe la prueba: se van solas si la limpieza no corre. */
const VENCIMIENTO_DE_LA_PRUEBA_S = 600;

/** Abre el restaurante del describe (y Redis) y lo borra al final, con lo que crearon la réplica y los invitados. */
function conRestaurante(etiqueta: string, mesas: number[]) {
  const estado: { conexion?: Conexion; sembrado?: Sembrado; redis?: ClienteRedis; restaurante?: RestauranteDePrueba } =
    {};
  const invitados = new Invitados();
  beforeAll(async () => {
    estado.conexion = await abrirConexion();
    estado.redis = await conectarRedis();
    estado.sembrado = new Sembrado(estado.conexion);
    estado.restaurante = await sembrarRestaurante(estado.sembrado, etiqueta, { mesas, precios: [] });
  });
  afterAll(async () => {
    if (estado.redis && estado.restaurante) {
      await borrarSolicitudesDe(estado.redis, [estado.restaurante.id]);
    }
    estado.redis?.disconnect();
    if (estado.conexion && estado.restaurante) {
      await borrarLoQueCreoLaReplica(estado.conexion, {
        restaurantes: [estado.restaurante.id],
        emailsDeInvitados: invitados.emails,
      });
    }
    await estado.sembrado?.deshacer();
    await estado.conexion?.end();
  });
  return {
    invitados,
    base: (): Conexion => estado.conexion as Conexion,
    redis: (): ClienteRedis => estado.redis as ClienteRedis,
    restaurante: (): RestauranteDePrueba => estado.restaurante as RestauranteDePrueba,
  };
}

describe('T14 · cierra, libera y borra las solicitudes', () => {
  const contexto = conRestaurante('T14 Cierre', [1]);

  test('T14 · T14 cierra la sesión, libera la mesa y borra sus solicitudes', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    // Una solicitud de cobro de esa sesión, escrita por la prueba en Redis.
    const solicitud = {
      id: randomUUID(),
      userId: invitado.userId,
      userName: 'Comensal T14 de Prueba',
      restaurantId: r.id,
      tableNumber: 1,
      tableSessionId: sesionId,
      amount: 1000,
      noTipAmount: 1000,
      method: 'Cash',
    };
    await contexto
      .redis()
      .set(claveDeSolicitud(r.id, solicitud.id), JSON.stringify(solicitud), 'EX', VENCIMIENTO_DE_LA_PRUEBA_S);
    const antes = await solicitudesDeCobro(jwtMozo);
    exigirEstado('T06 antes', antes, 200);
    expect((antes.body as Registro[]).map((guardada) => guardada.id)).toEqual([solicitud.id]);
    expect((await mesasActivas(jwtMozo, r.id)).map((mesa) => mesa.id)).toEqual([r.mesas[1]]);

    // Sin Authorization (O3).
    const respuesta = await cerrarSesion(sesionId);

    // 200 con la sesión y closedAt, sin users ni orders (DP-129).
    exigirEstado('T14', respuesta, 200);
    const sesion = respuesta.body as Registro;
    expect(sesion).toMatchObject({ id: sesionId, tableId: r.mesas[1] });
    expect(sesion.closedAt).toMatch(FECHA_SIN_FRACCION);
    expect(sesion).not.toHaveProperty('users');
    expect(sesion).not.toHaveProperty('orders');
    expect((await leerSesion(base, sesionId)).closedAt).toBe(sesion.closedAt);

    // La mesa queda libre, T05 ya no la trae y T06 ya no trae la solicitud (C9).
    expect(await leerMesa(base, r.mesas[1])).toEqual({ id: r.mesas[1], isBusy: 0, activeSessionId: null });
    expect(await mesasActivas(jwtMozo, r.id)).toEqual([]);
    const despues = await solicitudesDeCobro(jwtMozo);
    exigirEstado('T06 después', despues, 200);
    expect(despues.body).toEqual([]);

    exigirOpenApi({ ruta: RUTA_OPENAPI.cerrar, metodo: 'patch', codigo: 200 }, respuesta.body);
  });
});

describe('T14 · C13, reproducido a propósito (DP-50)', () => {
  const contexto = conRestaurante('T14 C13', [1]);

  test('T14 · Volver a cerrar una sesión cerrada libera la mesa aunque tenga otra sesión activa (C13)', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const mesaId = r.mesas[1];
    // La sesión vieja, cerrada con un closedAt literal y la mesa libre.
    const primero = await contexto.invitados.entrar();
    const sesionVieja = Number((await unirseOk(r.id, 1, primero.userId)).id);
    await cerrarEnLaBase(base, sesionVieja, mesaId);
    expect((await leerSesion(base, sesionVieja)).closedAt).toBe(INSTANTE_VIEJO_ISO);
    // Un invitado vuelve a ocupar la misma mesa, con una sesión nueva.
    const segundo = await contexto.invitados.entrar();
    const sesionNueva = Number((await unirseOk(r.id, 1, segundo.userId)).id);
    expect(sesionNueva).not.toBe(sesionVieja);
    expect(await leerMesa(base, mesaId)).toEqual({ id: mesaId, isBusy: 1, activeSessionId: sesionNueva });

    const respuesta = await cerrarSesion(sesionVieja);

    // 200, y reescribe el closedAt de la sesión vieja.
    exigirEstado('T14 de una sesión cerrada', respuesta, 200);
    const reescrito = (await leerSesion(base, sesionVieja)).closedAt;
    expect({ conClosedAt: reescrito !== null, igualAlViejo: reescrito === INSTANTE_VIEJO_ISO }).toEqual({
      conClosedAt: true,
      igualAlViejo: false,
    });
    // La mesa queda libre aunque la sesión nueva sigue con closedAt nulo (C13, DP-50).
    expect(await leerMesa(base, mesaId)).toEqual({ id: mesaId, isBusy: 0, activeSessionId: null });
    expect((await leerSesion(base, sesionNueva)).closedAt).toBeNull();
  });
});

describe('T14 · rechazos', () => {
  const contexto = conRestaurante('T14 Rechazos', [1, 2]);

  test('T14 · T14 rechaza un id inválido o inexistente', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    // Una mesa ocupada, para ver que ninguna mesa cambia.
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const inexistente = await idInexistente(base, 'table_session');
    const mesasAntes = await leerMesas(base, r.id);
    expect(mesasAntes.filter((mesa) => mesa.isBusy === 1).map((mesa) => mesa.activeSessionId)).toEqual([sesionId]);

    const invalido = await cerrarSesion('abc');
    const noExiste = await cerrarSesion(inexistente);

    expect([invalido.status, noExiste.status]).toEqual([400, 404]);
    expect(await leerMesas(base, r.id)).toEqual(mesasAntes);
    expect((await leerSesion(base, sesionId)).closedAt).toBeNull();
  });
});
