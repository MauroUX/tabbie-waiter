// Change tk-08-simulador-ordenes · spec contrato-replica · requirement "Contrato T09 · PUT /orders/:id/cancel".
// Scenarios: "El invitado de la mesa cancela su pedido confirmado y el total baja", "El mozo cancela un pedido en cocina
// con `reason` en la raíz del body", "Cancelar no revierte lo pagado" y "T09 rechaza lo que el rol o el estado no
// permiten".
// Decisiones: DP-126 (roles en el servicio, reason y sus textos por defecto, efecto, respuesta y rechazos), DP-19
// (reason en la raíz), DP-75 (forma del pedido), DP-77 (total), DP-127 y DP-128 (la mesa saldada por T11), DP-52.
// Cada describe siembra su restaurante, su mozo, sus mesas y sus productos; los estados `in_kitchen` y `canceled` de
// partida se ponen en la base con fechas literales, sin depender de T08 ni de T09.
import { abrirConexion, Sembrado } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { exigirEstado, exigirOpenApi, Invitados, mesasActivas, unirseOk } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica, idInexistente } from '../apoyo/limpieza';
import {
  cancelarPedido,
  cobrarManual,
  FECHA_SIN_FRACCION,
  leerPedido,
  leerSesion,
  ponerEstado,
  RUTA_OPENAPI,
} from '../apoyo/mozo';
import { pedidoConfirmado, sembrarRestaurante } from '../apoyo/restaurante';
import type { RestauranteDePrueba } from '../apoyo/restaurante';

const MOTIVO_DEL_CLIENTE = 'Cancelado por el cliente';
const MOTIVO_DEL_RESTAURANTE = 'El restaurante ha cancelado el pedido';

/** Abre el restaurante del describe y lo borra al final, con lo que crearon la réplica y los invitados. */
function conRestaurante(etiqueta: string, opciones: { mesas: number[]; precios: string[] }) {
  const estado: { conexion?: Conexion; sembrado?: Sembrado; restaurante?: RestauranteDePrueba } = {};
  const invitados = new Invitados();
  beforeAll(async () => {
    estado.conexion = await abrirConexion();
    estado.sembrado = new Sembrado(estado.conexion);
    estado.restaurante = await sembrarRestaurante(estado.sembrado, etiqueta, opciones);
  });
  afterAll(async () => {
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
    restaurante: (): RestauranteDePrueba => estado.restaurante as RestauranteDePrueba,
  };
}

describe('T09 · el invitado cancela su pedido confirmado', () => {
  const contexto = conRestaurante('T09 Invitado', { mesas: [1], precios: ['4500', '1500'] });

  test('T09 · El invitado de la mesa cancela su pedido confirmado y el total baja', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const [de4500, de1500] = r.productos;
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    await pedidoConfirmado(invitado, sesionId, de4500);
    const aCancelar = await pedidoConfirmado(invitado, sesionId, de1500);
    expect((await leerSesion(base, sesionId)).total).toBe('6000.00');

    const respuesta = await cancelarPedido(invitado.jwt, aCancelar);

    // 200 con el pedido en canceled, canceledAt y el motivo del comensal (DP-126), en la forma de DP-75.
    exigirEstado('T09 del invitado', respuesta, 200);
    const pedido = respuesta.body as Registro;
    expect(pedido).toMatchObject({
      id: aCancelar,
      status: 'canceled',
      cancellationReason: MOTIVO_DEL_CLIENTE,
      tableSessionId: sesionId,
      userId: invitado.userId,
      restaurantId: r.id,
    });
    expect(pedido).not.toHaveProperty('user');
    expect(pedido.canceledAt).toMatch(FECHA_SIN_FRACCION);
    const enLaBase = await leerPedido(base, aCancelar);
    expect({
      status: enLaBase.status,
      canceledAt: enLaBase.canceledAt,
      cancellationReason: enLaBase.cancellationReason,
    }).toEqual({ status: 'canceled', canceledAt: pedido.canceledAt, cancellationReason: MOTIVO_DEL_CLIENTE });

    // La sesión queda con total "4500.00" (DP-77), y T05 sigue trayendo el pedido, en canceled (C3).
    expect((await leerSesion(base, sesionId)).total).toBe('4500.00');
    const [mesa] = await mesasActivas(jwtVigente(r.mozo, 'waiter'), r.id);
    expect(mesa.activeSession.total).toBe('4500.00');
    const enT05 = (mesa.activeSession.orders as Registro[]).filter((orden) => orden.id === aCancelar);
    expect(enT05.map((orden) => orden.status)).toEqual(['canceled']);

    exigirOpenApi({ ruta: RUTA_OPENAPI.cancelar, metodo: 'put', codigo: 200 }, respuesta.body);
  });
});

describe('T09 · el mozo cancela con reason en la raíz', () => {
  const contexto = conRestaurante('T09 Mozo', { mesas: [1, 2], precios: ['2500'] });

  test('T09 · El mozo cancela un pedido en cocina con `reason` en la raíz del body', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    // Un pedido in_kitchen en la mesa 1 y uno confirmed en la mesa 2.
    const enMesa1 = await contexto.invitados.entrar();
    const sesion1 = Number((await unirseOk(r.id, 1, enMesa1.userId)).id);
    const enCocina = await pedidoConfirmado(enMesa1, sesion1, r.productos[0]);
    await ponerEstado(base, enCocina, 'in_kitchen');
    const enMesa2 = await contexto.invitados.entrar();
    const sesion2 = Number((await unirseOk(r.id, 2, enMesa2.userId)).id);
    const confirmado = await pedidoConfirmado(enMesa2, sesion2, r.productos[0]);
    const jwtMozo = jwtVigente(r.mozo, 'waiter');

    const conMotivo = await cancelarPedido(jwtMozo, enCocina, { reason: 'Cancelada por el restaurante' });
    const sinBody = await cancelarPedido(jwtMozo, confirmado);

    expect([conMotivo.status, sinBody.status]).toEqual([200, 200]);
    expect(conMotivo.body).toMatchObject({ status: 'canceled', cancellationReason: 'Cancelada por el restaurante' });
    expect(sinBody.body).toMatchObject({ status: 'canceled', cancellationReason: MOTIVO_DEL_RESTAURANTE });
    expect({
      enCocina: (await leerPedido(base, enCocina)).cancellationReason,
      confirmado: (await leerPedido(base, confirmado)).cancellationReason,
    }).toEqual({ enCocina: 'Cancelada por el restaurante', confirmado: MOTIVO_DEL_RESTAURANTE });
  });
});

describe('T09 · cancelar no revierte lo pagado', () => {
  const contexto = conRestaurante('T09 Pagado', { mesas: [1], precios: ['1500'] });

  test('T09 · Cancelar no revierte lo pagado', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const pedidoId = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    // Dado: la mesa saldada por T11, con su pedido confirmed marcado isPaid.
    exigirEstado('T11 que salda la mesa', await cobrarManual(jwtMozo, sesionId, { amount: 1500 }), 201);
    const pagado = await leerPedido(base, pedidoId);
    expect({ status: pagado.status, isPaid: pagado.isPaid, conPaidAt: pagado.paidAt !== null }).toEqual({
      status: 'confirmed',
      isPaid: 1,
      conPaidAt: true,
    });
    expect((await leerSesion(base, sesionId)).amountPaid).toBe('1500.00');

    const respuesta = await cancelarPedido(jwtMozo, pedidoId);

    exigirEstado('T09 del pedido pagado', respuesta, 200);
    // total baja a "0.00"; el pedido sigue con isPaid y paidAt, y amountPaid no cambia (C6).
    const sesion = await leerSesion(base, sesionId);
    expect({ total: sesion.total, amountPaid: sesion.amountPaid }).toEqual({ total: '0.00', amountPaid: '1500.00' });
    const cancelado = await leerPedido(base, pedidoId);
    expect({ status: cancelado.status, isPaid: cancelado.isPaid, paidAt: cancelado.paidAt }).toEqual({
      status: 'canceled',
      isPaid: 1,
      paidAt: pagado.paidAt,
    });
  });
});

describe('T09 · rechazos', () => {
  const contexto = conRestaurante('T09 Rechazos', { mesas: [1, 2], precios: ['1500'] });

  test('T09 · T09 rechaza lo que el rol o el estado no permiten', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const producto = r.productos[0];
    // El invitado, en la mesa 1: un pedido in_kitchen, uno canceled y uno confirmed.
    const invitado = await contexto.invitados.entrar();
    const sesionPropia = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const enCocina = await pedidoConfirmado(invitado, sesionPropia, producto);
    await ponerEstado(base, enCocina, 'in_kitchen');
    const cancelado = await pedidoConfirmado(invitado, sesionPropia, producto);
    await ponerEstado(base, cancelado, 'canceled');
    const confirmado = await pedidoConfirmado(invitado, sesionPropia, producto);
    // Otro comensal, en la mesa 2: un pedido confirmed de una sesión a la que el invitado no se unió.
    const otro = await contexto.invitados.entrar();
    const sesionAjena = Number((await unirseOk(r.id, 2, otro.userId)).id);
    const deOtraSesion = await pedidoConfirmado(otro, sesionAjena, producto);
    const inexistente = await idInexistente(base, 'order');

    const pedidos = [enCocina, cancelado, confirmado, deOtraSesion];
    const foto = async (): Promise<unknown> => ({
      pedidos: await Promise.all(pedidos.map((id) => leerPedido(base, id))),
      totalPropio: (await leerSesion(base, sesionPropia)).total,
      totalAjeno: (await leerSesion(base, sesionAjena)).total,
    });
    const antes = await foto();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');

    const respuestas = [
      await cancelarPedido(invitado.jwt, enCocina),
      await cancelarPedido(invitado.jwt, deOtraSesion),
      await cancelarPedido(invitado.jwt, cancelado),
      await cancelarPedido(jwtMozo, cancelado),
      await cancelarPedido(jwtMozo, inexistente),
      await cancelarPedido(jwtMozo, confirmado, { reason: 5 }),
    ];

    expect(respuestas.map((respuesta) => respuesta.status)).toEqual([409, 403, 409, 409, 404, 400]);
    // Ningún pedido ni total cambia.
    expect(await foto()).toEqual(antes);
  });
});
