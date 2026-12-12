// Change tk-08-simulador-ordenes · spec contrato-replica · requirement
// "Contrato T11 · POST /table-sessions/:id/add-payment".
// Scenarios: "Un cobro manual con propina suma lo pagado y la propina por separado", "Sin `noTipAmount`, todo el monto
// suma a lo pagado", "El cobro que salda la mesa marca los pedidos y borra las solicitudes sin evento", "Un saldo de
// $0,02 no deja la mesa saldada; uno de $0,01, sí", "T11 reproduce O2: un invitado y un mozo de otro restaurante
// también cobran", "T11 controla el cobro contra el total, no contra el saldo (0007)" y "T11 rechaza un monto mayor
// que el total, un cuerpo inválido, un monto fuera de rango y una sesión cerrada o inexistente".
// El scenario de cobros, envíos a cocina y cancelaciones a la vez está en t11-concurrencia.test.ts.
// Decisiones: DP-127 (cuerpo, efecto, payment, respuesta y rechazos), DP-138 (el cobro se controla contra el total y
// no contra el saldo; montos fuera de decimal(10,2), 400), DP-128 (mesa saldada: pedidos y Redis), DP-82 (T07), DP-81
// (T06), DP-52 (OpenAPI). O2 se reproduce a propósito (DP-50): @Roles sin RolesGuard y sin chequeo de restaurante; no
// es un fallo de la réplica, y SEG-c2 lo comprueba en TK-13.
// "La misma mesa" del scenario sin noTipAmount: el test parte de la sesión que deja el primero (amountPaid "2000.00",
// tips "200.00"), puesta en la base, para no depender del orden de los tests.
// "Ningún evento": ventana fija de 1,5 s en /sse/waiters con el JWT en Authorization (apoyo/eventos.ts).
import { randomUUID } from 'node:crypto';
import { abrirConexion, Sembrado } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { exigirEstado, exigirOpenApi, Invitados, unirseOk } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { abrirEventos } from '../apoyo/eventos';
import type { StreamDeEventos } from '../apoyo/eventos';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica, idInexistente } from '../apoyo/limpieza';
import {
  cerrarEnLaBase,
  cobrarManual,
  leerPagos,
  leerPedido,
  leerSesion,
  pagosDeSesion,
  ponerEstado,
  RUTA_OPENAPI,
  solicitudesDeCobro,
} from '../apoyo/mozo';
import { borrarSolicitudesDe, claveDeSolicitud, conectarRedis } from '../apoyo/redis';
import type { ClienteRedis } from '../apoyo/redis';
import { pedidoConfirmado, sembrarRestaurante } from '../apoyo/restaurante';
import type { RestauranteDePrueba } from '../apoyo/restaurante';

/** Vencimiento de las solicitudes que escribe la prueba: se van solas si la limpieza no corre. */
const VENCIMIENTO_DE_LA_PRUEBA_S = 600;

/** Abre el restaurante del describe (y Redis) y lo borra al final, con lo que crearon la réplica y los invitados. */
function conRestaurante(etiqueta: string, opciones: { mesas: number[]; precios: string[] }) {
  const estado: {
    conexion?: Conexion;
    sembrado?: Sembrado;
    redis?: ClienteRedis;
    restaurante?: RestauranteDePrueba;
    otro?: RestauranteDePrueba;
  } = {};
  const invitados = new Invitados();
  const streams: StreamDeEventos[] = [];
  beforeAll(async () => {
    estado.conexion = await abrirConexion();
    estado.redis = await conectarRedis();
    estado.sembrado = new Sembrado(estado.conexion);
    estado.restaurante = await sembrarRestaurante(estado.sembrado, etiqueta, opciones);
    // Otro restaurante con su mozo, para O2.
    estado.otro = await sembrarRestaurante(estado.sembrado, `${etiqueta} Otro`, { mesas: [], precios: [] });
  });
  afterAll(async () => {
    streams.forEach((stream) => stream.cerrar());
    const restaurantes = [estado.restaurante?.id, estado.otro?.id].filter((id): id is string => id !== undefined);
    if (estado.redis) {
      await borrarSolicitudesDe(estado.redis, restaurantes);
      estado.redis.disconnect();
    }
    if (estado.conexion) {
      await borrarLoQueCreoLaReplica(estado.conexion, { restaurantes, emailsDeInvitados: invitados.emails });
    }
    await estado.sembrado?.deshacer();
    await estado.conexion?.end();
  });
  return {
    invitados,
    streams,
    base: (): Conexion => estado.conexion as Conexion,
    redis: (): ClienteRedis => estado.redis as ClienteRedis,
    restaurante: (): RestauranteDePrueba => estado.restaurante as RestauranteDePrueba,
    otro: (): RestauranteDePrueba => estado.otro as RestauranteDePrueba,
  };
}

describe('T11 · cobro manual con propina', () => {
  const contexto = conRestaurante('T11 Propina', { mesas: [1], precios: ['5000'] });

  test('T11 · Un cobro manual con propina suma lo pagado y la propina por separado', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const pedidoId = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    expect((await leerSesion(base, sesionId)).total).toBe('5000.00');

    const respuesta = await cobrarManual(jwtMozo, sesionId, { amount: 2200, noTipAmount: 2000 });

    // 201 con la sesión: amountPaid "2000.00" y tips "200.00", sin users (DP-127).
    exigirEstado('T11', respuesta, 201);
    const sesion = respuesta.body as Registro;
    expect(sesion).toMatchObject({ id: sesionId, amountPaid: '2000.00', tips: '200.00', total: '5000.00' });
    expect(sesion).not.toHaveProperty('users');
    expect(sesion).not.toHaveProperty('orders');
    const enLaBase = await leerSesion(base, sesionId);
    expect({ amountPaid: enLaBase.amountPaid, tips: enLaBase.tips }).toEqual({ amountPaid: '2000.00', tips: '200.00' });

    // T07 trae un pago de "2200.00", con method cash y user nulo (C10).
    const t07 = await pagosDeSesion(jwtMozo, sesionId);
    exigirEstado('T07', t07, 200);
    expect(t07.body as Registro[]).toEqual([
      expect.objectContaining({ amount: '2200.00', method: 'cash', user: null }),
    ]);
    // En la base: currency UYU, prepaid falso y sin userId (DP-127).
    expect(await leerPagos(base, sesionId)).toEqual([
      expect.objectContaining({ amount: '2200.00', currency: 'UYU', method: 'cash', prepaid: 0, userId: null }),
    ]);

    // El pedido sigue sin pagar: la mesa no quedó saldada (C8).
    const pedido = await leerPedido(base, pedidoId);
    expect({ isPaid: pedido.isPaid, paidAt: pedido.paidAt }).toEqual({ isPaid: 0, paidAt: null });

    exigirOpenApi({ ruta: RUTA_OPENAPI.cobrar, metodo: 'post', codigo: 201 }, respuesta.body);
  });
});

describe('T11 · sin noTipAmount', () => {
  const contexto = conRestaurante('T11 Sin Propina', { mesas: [1], precios: ['5000'] });

  test('T11 · Sin `noTipAmount`, todo el monto suma a lo pagado', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    // La misma mesa del scenario anterior: amountPaid "2000.00" y tips "200.00".
    await base.query('UPDATE `table_session` SET amountPaid = ?, tips = ? WHERE id = ?', ['2000.00', '200.00', sesionId]);

    const respuesta = await cobrarManual(jwtVigente(r.mozo, 'waiter'), sesionId, { amount: 1000.5 });

    exigirEstado('T11 sin noTipAmount', respuesta, 201);
    expect(respuesta.body).toMatchObject({ amountPaid: '3000.50', tips: '200.00' });
    const sesion = await leerSesion(base, sesionId);
    expect({ amountPaid: sesion.amountPaid, tips: sesion.tips }).toEqual({ amountPaid: '3000.50', tips: '200.00' });
  });
});

describe('T11 · el cobro que salda la mesa', () => {
  const contexto = conRestaurante('T11 Saldada', { mesas: [1, 2], precios: ['1500', '3500'] });

  test('T11 · El cobro que salda la mesa marca los pedidos y borra las solicitudes sin evento', async () => {
    const base = contexto.base();
    const redis = contexto.redis();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    const [de1500, de3500] = r.productos;
    // La mesa 1: un pedido confirmed y otro in_kitchen; total "5000.00".
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const confirmado = await pedidoConfirmado(invitado, sesionId, de1500);
    const enCocina = await pedidoConfirmado(invitado, sesionId, de3500);
    await ponerEstado(base, enCocina, 'in_kitchen');
    expect((await leerSesion(base, sesionId)).total).toBe('5000.00');
    // Otra sesión del mismo restaurante, en la mesa 2.
    const otro = await contexto.invitados.entrar();
    const otraSesionId = Number((await unirseOk(r.id, 2, otro.userId)).id);
    // Una solicitud de cobro de cada sesión, escritas por la prueba en Redis.
    const solicitud = (id: string, sesion: number, tableNumber: number): Registro => ({
      id,
      userId: 0,
      userName: 'Comensal T11 de Prueba',
      restaurantId: r.id,
      tableNumber,
      tableSessionId: sesion,
      amount: 1000,
      noTipAmount: 1000,
      method: 'Cash',
    });
    const deLaSesion = solicitud(randomUUID(), sesionId, 1);
    const deOtraSesion = solicitud(randomUUID(), otraSesionId, 2);
    for (const guardada of [deLaSesion, deOtraSesion]) {
      await redis.set(
        claveDeSolicitud(r.id, String(guardada.id)),
        JSON.stringify(guardada),
        'EX',
        VENCIMIENTO_DE_LA_PRUEBA_S,
      );
    }
    const antes = await solicitudesDeCobro(jwtMozo);
    exigirEstado('T06 antes', antes, 200);
    expect((antes.body as Registro[]).map((guardada) => guardada.id).sort()).toEqual(
      [deLaSesion.id, deOtraSesion.id].sort(),
    );
    // /sse/waiters del restaurante abierto.
    const stream = await abrirEventos(jwtMozo);
    contexto.streams.push(stream);

    // El mozo cobra justo el saldo.
    const respuesta = await cobrarManual(jwtMozo, sesionId, { amount: 5000 });

    exigirEstado('T11 que salda', respuesta, 201);
    expect(respuesta.body).toMatchObject({ amountPaid: '5000.00', total: '5000.00' });
    // Los dos pedidos quedan con isPaid y paidAt (C8, DP-128).
    for (const pedidoId of [confirmado, enCocina]) {
      const pedido = await leerPedido(base, pedidoId);
      expect({ pedido: pedidoId, isPaid: pedido.isPaid, conPaidAt: pedido.paidAt !== null }).toEqual({
        pedido: pedidoId,
        isPaid: 1,
        conPaidAt: true,
      });
    }
    // T06 ya no trae la solicitud de la sesión y sigue trayendo la de la otra (C9, DP-128).
    const despues = await solicitudesDeCobro(jwtMozo);
    exigirEstado('T06 después', despues, 200);
    expect((despues.body as Registro[]).map((guardada) => guardada.id)).toEqual([deOtraSesion.id]);
    // El stream no recibe ningún evento (C9).
    expect(await stream.eventosTrasLaVentana()).toEqual([]);
  });
});

describe('T11 · un saldo de $0,02 y uno de $0,01', () => {
  const contexto = conRestaurante('T11 Centavo', { mesas: [1], precios: ['5000'] });

  test('T11 · Un saldo de $0,02 no deja la mesa saldada; uno de $0,01, sí', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const pedidoId = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    const inicial = await leerSesion(base, sesionId);
    expect({ total: inicial.total, amountPaid: inicial.amountPaid }).toEqual({ total: '5000.00', amountPaid: '0.00' });

    exigirEstado('T11 de 4999.98', await cobrarManual(jwtMozo, sesionId, { amount: 4999.98 }), 201);

    // El pedido sigue sin pagar.
    expect((await leerPedido(base, pedidoId)).isPaid).toBe(0);

    exigirEstado('T11 de 0.01', await cobrarManual(jwtMozo, sesionId, { amount: 0.01 }), 201);

    // Con un cobro más de 0.01 queda pagado: amountPaid ≥ total − 0.01 (sección 4).
    const pedido = await leerPedido(base, pedidoId);
    expect({ isPaid: pedido.isPaid, conPaidAt: pedido.paidAt !== null }).toEqual({ isPaid: 1, conPaidAt: true });
    expect((await leerSesion(base, sesionId)).amountPaid).toBe('4999.99');
  });
});

describe('T11 · O2, reproducido a propósito (DP-50)', () => {
  const contexto = conRestaurante('T11 O2', { mesas: [1], precios: ['5000'] });

  // O2 se reproduce a propósito (DP-50): sin RolesGuard ni chequeo de restaurante, cualquier JWT válido cobra.
  test('T11 · T11 reproduce O2: un invitado y un mozo de otro restaurante también cobran', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    expect((await leerSesion(base, sesionId)).amountPaid).toBe('0.00');

    const delInvitado = await cobrarManual(invitado.jwt, sesionId, { amount: 1 });
    const delMozoAjeno = await cobrarManual(jwtVigente(contexto.otro().mozo, 'waiter'), sesionId, { amount: 1 });

    expect([delInvitado.status, delMozoAjeno.status]).toEqual([201, 201]);
    // amountPaid sube $2.
    expect((await leerSesion(base, sesionId)).amountPaid).toBe('2.00');
  });
});

describe('T11 · contra el total, no contra el saldo (DP-138)', () => {
  const contexto = conRestaurante('T11 Contra Total', { mesas: [1], precios: ['1500', '3500'] });

  test('T11 · T11 controla el cobro contra el total, no contra el saldo (0007)', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    const [de1500, de3500] = r.productos;
    // Una mesa con un pedido confirmed y otro in_kitchen: total "5000.00".
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const confirmado = await pedidoConfirmado(invitado, sesionId, de1500);
    const enCocina = await pedidoConfirmado(invitado, sesionId, de3500);
    await ponerEstado(base, enCocina, 'in_kitchen');
    // amountPaid "2000.00", con un cobro de 2000 por T11.
    const previo = await cobrarManual(jwtMozo, sesionId, { amount: 2000 });
    exigirEstado('T11 previo de 2000', previo, 201);
    const inicial = await leerSesion(base, sesionId);
    expect({ total: inicial.total, amountPaid: inicial.amountPaid }).toEqual({ total: '5000.00', amountPaid: '2000.00' });
    // Punto de partida: los pedidos todavía sin pagar.
    for (const pedidoId of [confirmado, enCocina]) {
      const pedido = await leerPedido(base, pedidoId);
      expect({ pedido: pedidoId, isPaid: pedido.isPaid }).toEqual({ pedido: pedidoId, isPaid: 0 });
    }

    // 4000 no supera el total (5000), pero sí el saldo (3000).
    const respuesta = await cobrarManual(jwtMozo, sesionId, { amount: 4000 });

    // 201, con amountPaid "6000.00", por encima de total (C8, 0007, RA-5, DP-138).
    exigirEstado('T11 de 4000 sobre un saldo de 3000', respuesta, 201);
    expect(respuesta.body).toMatchObject({ id: sesionId, amountPaid: '6000.00', total: '5000.00' });
    expect((await leerSesion(base, sesionId)).amountPaid).toBe('6000.00');
    // Los pedidos confirmed e in_kitchen quedan pagados, con paidAt (DP-128).
    for (const pedidoId of [confirmado, enCocina]) {
      const pedido = await leerPedido(base, pedidoId);
      expect({ pedido: pedidoId, isPaid: pedido.isPaid, conPaidAt: pedido.paidAt !== null }).toEqual({
        pedido: pedidoId,
        isPaid: 1,
        conPaidAt: true,
      });
    }

    exigirOpenApi({ ruta: RUTA_OPENAPI.cobrar, metodo: 'post', codigo: 201 }, respuesta.body);
  });
});

describe('T11 · rechazos', () => {
  const contexto = conRestaurante('T11 Rechazos', { mesas: [1, 2], precios: ['5000'] });

  test('T11 · T11 rechaza un monto mayor que el total, un cuerpo inválido, un monto fuera de rango y una sesión cerrada o inexistente', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    // La mesa 1, abierta, con total "5000.00" y amountPaid "0.00".
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    // La mesa 2, con un pedido de 5000 y la sesión cerrada en la base: el cobro de 10 no supera su total.
    const otro = await contexto.invitados.entrar();
    const sesionCerrada = Number((await unirseOk(r.id, 2, otro.userId)).id);
    await pedidoConfirmado(otro, sesionCerrada, r.productos[0]);
    await cerrarEnLaBase(base, sesionCerrada, r.mesas[2]);
    const inexistente = await idInexistente(base, 'table_session');

    const foto = async (): Promise<unknown> => {
      const abierta = await leerSesion(base, sesionId);
      const cerrada = await leerSesion(base, sesionCerrada);
      return {
        abierta: { amountPaid: abierta.amountPaid, tips: abierta.tips, pagos: await leerPagos(base, sesionId) },
        cerrada: { amountPaid: cerrada.amountPaid, tips: cerrada.tips, pagos: await leerPagos(base, sesionCerrada) },
      };
    };
    const antes = await foto();
    expect(antes).toMatchObject({ abierta: { amountPaid: '0.00', pagos: [] }, cerrada: { pagos: [] } });

    const respuestas = [
      // Mayor que el total "5000.00", con amountPaid "0.00".
      await cobrarManual(jwtMozo, sesionId, { amount: 5000.01 }),
      await cobrarManual(jwtMozo, sesionId, { amount: -1 }),
      await cobrarManual(jwtMozo, sesionId, { amount: 10, noTipAmount: 11 }),
      await cobrarManual(jwtMozo, sesionId, { amount: '10' }),
      // Fuera de decimal(10,2): más de 99999999.99, todo a propina (DP-138).
      await cobrarManual(jwtMozo, sesionId, { amount: 100000000, noTipAmount: 0 }),
      await cobrarManual(jwtMozo, sesionCerrada, { amount: 10 }),
      await cobrarManual(jwtMozo, inexistente, { amount: 10 }),
    ];
    const estados = respuestas.map((respuesta) => respuesta.status);

    // Nunca 500 (DP-138).
    expect(estados.filter((estado) => estado >= 500)).toEqual([]);
    expect(estados).toEqual([400, 400, 400, 400, 400, 409, 404]);
    // No cambia amountPaid, tips ni payment.
    expect(await foto()).toEqual(antes);
  });
});
