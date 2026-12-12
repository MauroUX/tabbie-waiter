// Change tk-08-simulador-ordenes · spec contrato-replica · requirement "Contrato T08 · PUT /orders/:id/send-to-kitchen".
// Scenarios: "El mozo manda a cocina un pedido confirmado", "Un pedido `pending` pasa a cocina sin recalcular el total
// (C5)" y "T08 rechaza un pedido cancelado, ya en cocina, inexistente o de otro restaurante".
// Decisiones: DP-125 (guards, restaurante, estados, respuesta y rechazos), DP-75 (forma del pedido), DP-77 (total),
// DP-52 (OpenAPI). C5 se reproduce a propósito (DP-50): un `pending` pasa a cocina sin recalcular el total.
// Cada describe siembra su restaurante, su mozo, sus mesas y sus productos; los estados `in_kitchen` y `canceled` de
// partida se ponen en la base con fechas literales, sin depender de T08 ni de T09.
import { abrirConexion, Sembrado } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { exigirEstado, exigirOpenApi, Invitados, mesasActivas, unirseOk } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica, idInexistente } from '../apoyo/limpieza';
import {
  FECHA_SIN_FRACCION,
  leerPedido,
  leerSesion,
  mandarACocina,
  ponerEstado,
  RUTA_OPENAPI,
} from '../apoyo/mozo';
import { pedidoConfirmado, pedidoPendiente, sembrarRestaurante } from '../apoyo/restaurante';
import type { RestauranteDePrueba } from '../apoyo/restaurante';

describe('T08 · el mozo manda a cocina un pedido confirmado', () => {
  let conexion: Conexion | undefined;
  let sembrado: Sembrado | undefined;
  let restaurante: RestauranteDePrueba | undefined;
  const invitados = new Invitados();

  beforeAll(async () => {
    conexion = await abrirConexion();
    sembrado = new Sembrado(conexion);
    restaurante = await sembrarRestaurante(sembrado, 'T08 Cocina', { mesas: [1], precios: ['1500'] });
  });

  afterAll(async () => {
    if (conexion && restaurante) {
      await borrarLoQueCreoLaReplica(conexion, { restaurantes: [restaurante.id], emailsDeInvitados: invitados.emails });
    }
    await sembrado?.deshacer();
    await conexion?.end();
  });

  test('T08 · El mozo manda a cocina un pedido confirmado', async () => {
    const base = conexion as Conexion;
    const r = restaurante as RestauranteDePrueba;
    const invitado = await invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const pedidoId = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    expect((await leerSesion(base, sesionId)).total).toBe('1500.00');
    const jwtMozo = jwtVigente(r.mozo, 'waiter');

    const respuesta = await mandarACocina(jwtMozo, pedidoId);

    // 200 con el pedido en in_kitchen y sentToKitchenAt, en la forma de POST /orders (DP-75, DP-125).
    exigirEstado('T08', respuesta, 200);
    const pedido = respuesta.body as Registro;
    expect(pedido).toMatchObject({
      id: pedidoId,
      status: 'in_kitchen',
      userId: invitado.userId,
      restaurantId: r.id,
      tableSessionId: sesionId,
    });
    expect(pedido).not.toHaveProperty('user');
    expect(pedido.sentToKitchenAt).toMatch(FECHA_SIN_FRACCION);
    expect((pedido.items as Registro[]).map((item) => item.product?.id)).toEqual([r.productos[0]]);
    const enLaBase = await leerPedido(base, pedidoId);
    expect({ status: enLaBase.status, sentToKitchenAt: enLaBase.sentToKitchenAt }).toEqual({
      status: 'in_kitchen',
      sentToKitchenAt: pedido.sentToKitchenAt,
    });

    // total de la sesión no cambia, y T05 muestra el pedido en in_kitchen.
    expect((await leerSesion(base, sesionId)).total).toBe('1500.00');
    const [mesa] = await mesasActivas(jwtMozo, r.id);
    expect((mesa.activeSession.orders as Registro[]).map((orden) => [orden.id, orden.status])).toEqual([
      [pedidoId, 'in_kitchen'],
    ]);

    // La respuesta valida contra la entrada de T08 en el OpenAPI.
    exigirOpenApi({ ruta: RUTA_OPENAPI.mandarACocina, metodo: 'put', codigo: 200 }, respuesta.body);
  });
});

describe('T08 · un pending pasa a cocina sin recalcular (C5)', () => {
  let conexion: Conexion | undefined;
  let sembrado: Sembrado | undefined;
  let restaurante: RestauranteDePrueba | undefined;
  const invitados = new Invitados();

  beforeAll(async () => {
    conexion = await abrirConexion();
    sembrado = new Sembrado(conexion);
    restaurante = await sembrarRestaurante(sembrado, 'T08 Pending', { mesas: [1], precios: ['1500', '4500'] });
  });

  afterAll(async () => {
    if (conexion && restaurante) {
      await borrarLoQueCreoLaReplica(conexion, { restaurantes: [restaurante.id], emailsDeInvitados: invitados.emails });
    }
    await sembrado?.deshacer();
    await conexion?.end();
  });

  test('T08 · Un pedido `pending` pasa a cocina sin recalcular el total (C5)', async () => {
    const base = conexion as Conexion;
    const r = restaurante as RestauranteDePrueba;
    const [de1500, de4500] = r.productos;
    const invitado = await invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    // Un pedido confirmed de 1500 y otro pending de 4500: total "1500.00".
    await pedidoConfirmado(invitado, sesionId, de1500);
    const pendiente = await pedidoPendiente(invitado, sesionId, de4500);
    expect((await leerSesion(base, sesionId)).total).toBe('1500.00');
    expect((await leerPedido(base, pendiente)).status).toBe('pending');

    const respuesta = await mandarACocina(jwtVigente(r.mozo, 'waiter'), pendiente);

    exigirEstado('T08 de un pending', respuesta, 200);
    expect(respuesta.body).toMatchObject({ id: pendiente, status: 'in_kitchen' });
    expect((await leerPedido(base, pendiente)).status).toBe('in_kitchen');
    // total sigue en "1500.00": se reproduce a propósito que el contexto no recalcula (C5, DP-50).
    expect((await leerSesion(base, sesionId)).total).toBe('1500.00');
  });
});

describe('T08 · rechazos', () => {
  let conexion: Conexion | undefined;
  let sembrado: Sembrado | undefined;
  let restaurante: RestauranteDePrueba | undefined;
  let otroRestaurante: RestauranteDePrueba | undefined;
  const invitados = new Invitados();

  beforeAll(async () => {
    conexion = await abrirConexion();
    sembrado = new Sembrado(conexion);
    restaurante = await sembrarRestaurante(sembrado, 'T08 Rechazos', { mesas: [1], precios: ['1500'] });
    otroRestaurante = await sembrarRestaurante(sembrado, 'T08 Rechazos Otro', { mesas: [1], precios: ['2000'] });
  });

  afterAll(async () => {
    if (conexion && restaurante && otroRestaurante) {
      await borrarLoQueCreoLaReplica(conexion, {
        restaurantes: [restaurante.id, otroRestaurante.id],
        emailsDeInvitados: invitados.emails,
      });
    }
    await sembrado?.deshacer();
    await conexion?.end();
  });

  test('T08 · T08 rechaza un pedido cancelado, ya en cocina, inexistente o de otro restaurante', async () => {
    const base = conexion as Conexion;
    const r = restaurante as RestauranteDePrueba;
    const otro = otroRestaurante as RestauranteDePrueba;

    // En la mesa 1 del restaurante: un pedido canceled, uno in_kitchen y uno confirmed.
    const invitado = await invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const cancelado = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    await ponerEstado(base, cancelado, 'canceled');
    const enCocina = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    await ponerEstado(base, enCocina, 'in_kitchen');
    const confirmado = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    // En el otro restaurante: un pedido confirmed.
    const ajeno = await invitados.entrar();
    const sesionAjena = Number((await unirseOk(otro.id, 1, ajeno.userId)).id);
    const deOtroRestaurante = await pedidoConfirmado(ajeno, sesionAjena, otro.productos[0]);
    const inexistente = await idInexistente(base, 'order');

    const pedidos = [cancelado, enCocina, confirmado, deOtroRestaurante];
    const antes = await Promise.all(pedidos.map((id) => leerPedido(base, id)));
    expect(antes.map(({ status }) => status)).toEqual(['canceled', 'in_kitchen', 'confirmed', 'confirmed']);

    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    const respuestas = [
      await mandarACocina(jwtMozo, cancelado),
      await mandarACocina(jwtMozo, enCocina),
      await mandarACocina(jwtMozo, inexistente),
      await mandarACocina(jwtMozo, 'abc'),
      await mandarACocina(jwtMozo, deOtroRestaurante),
      // El invitado de la mesa, rol user, fuera de admin, backoffice y waiter.
      await mandarACocina(invitado.jwt, confirmado),
    ];

    expect(respuestas.map((respuesta) => respuesta.status)).toEqual([409, 409, 404, 400, 403, 403]);
    // Ningún pedido cambia.
    expect(await Promise.all(pedidos.map((id) => leerPedido(base, id)))).toEqual(antes);
  });
});
