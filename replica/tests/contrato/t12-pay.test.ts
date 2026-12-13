// Change tk-13-simulador-pagos · spec contrato-replica · requirement "Contrato T12 · `POST /table-sessions/:id/pay`".
// Scenarios: "Confirmar una solicitud suma lo pagado y la propina, guarda el pago con su comensal y su método, y borra la
// solicitud sin evento", "El pago que salda la mesa marca los pedidos y borra las solicitudes de la sesión, salvo con
// `prepaid`", "Una solicitud que ya no está se cobra igual (RA-5)", "C11 · con `userId: \"guest\"`, T12 escribe los
// montos y responde 400", "C11 · aunque el monto cubra el total, T12 con `userId: \"guest\"` no marca los pedidos ni
// borra las solicitudes de la sesión", "T12 reproduce O2: un invitado y un mozo de otro restaurante también confirman" y "T12
// rechaza un cuerpo inválido, un monto mayor que el total, un usuario inexistente y una sesión cerrada o inexistente".
// El scenario de confirmaciones, cobros, envíos a cocina y cancelaciones a la vez está en t12-concurrencia.test.ts.
// Decisiones: DP-155 (guards, cuerpo, efecto, payment, respuesta, tope contra el total y rechazos; `prepaid` decide si
// se borran las otras solicitudes de la sesión), DP-156 (C11 a propósito: escribe los montos, no inserta el payment, no
// marca pedidos ni borra la solicitud, y responde 400), DP-157 (una solicitud que ya no está se cobra igual: RA-5,
// 0007), DP-158 (sessionId, order, orderIds y lineItemIds se aceptan y no se usan), DP-128 (mesa saldada), DP-138
// (montos fuera de decimal(10,2), 400), DP-82 (T07), DP-81 (T06), DP-52 (OpenAPI). O2 y C11 se reproducen a propósito
// (DP-50): no son fallos de la réplica.
// Restaurantes, mozos, mesas y productos los inserta cada describe (apoyo/pagos.ts, `conRestaurante`). Las solicitudes
// de cobro se crean por `POST /payments/in-person-request`, como las manda el comensal (ESC-5, ESC-6).
// "Una solicitud que otra tablet ya eliminó": la prueba borra su clave de Redis directo, que es el efecto de T13
// (DP-159), para no depender de T13 en este archivo.
// "Ningún evento": ventana fija de 1,5 s en /sse/waiters, abierto después de crear las solicitudes (apoyo/eventos.ts).
import { abrirEventos } from '../apoyo/eventos';
import { exigirEstado, exigirOpenApi, unirseOk } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { idDeUsuarioInexistente } from '../apoyo/base';
import { jwtVigente } from '../apoyo/jwt';
import { idInexistente } from '../apoyo/limpieza';
import { cerrarEnLaBase, leerPagos, leerPedido, leerSesion, pagosDeSesion } from '../apoyo/mozo';
import {
  confirmarPago,
  conRestaurante,
  idsOrdenados,
  pedirCobroOk,
  RUTA_OPENAPI_TK13,
  sinIndefinidos,
  solicitudesOk,
} from '../apoyo/pagos';
import { claveDeSolicitud, clavesDeSolicitudesDe } from '../apoyo/redis';
import { pedidoConfirmado } from '../apoyo/restaurante';

/** El cuerpo de una solicitud de cobro del comensal, como lo manda ESC-5 (o ESC-6 con `userId: "guest"`). */
function solicitudDeCobro(datos: {
  userId: number | string;
  restaurantId: string;
  tableNumber: number;
  tableSessionId: number;
  amount: number;
  noTipAmount: number;
  method: string;
}): Registro {
  return { userName: 'Invitado T12 de Prueba', ...datos };
}

describe('T12 · confirmar una solicitud', () => {
  const contexto = conRestaurante('T12 Confirmar', { mesas: [1], precios: ['5000'] });

  test('T12 · Confirmar una solicitud suma lo pagado y la propina, guarda el pago con su comensal y su método, y borra la solicitud sin evento', async () => {
    const base = contexto.base();
    const redis = contexto.redis();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    // Un invitado unido a la mesa 1, con un pedido confirmed de 5000.
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const pedidoId = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    expect((await leerSesion(base, sesionId)).total).toBe('5000.00');
    // El invitado pidió cobrar 2200 (2000 sin propina) por POS.
    const solicitud = await pedirCobroOk(
      invitado.jwt,
      solicitudDeCobro({
        userId: invitado.userId,
        restaurantId: r.id,
        tableNumber: 1,
        tableSessionId: sesionId,
        amount: 2200,
        noTipAmount: 2000,
        method: 'POS',
      }),
    );
    const requestId = String(solicitud.id);
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual([requestId]);
    // /sse/waiters del restaurante abierto.
    const stream = await abrirEventos(jwtMozo);
    contexto.streams.push(stream);

    const respuesta = await confirmarPago(jwtMozo, sesionId, {
      paymentRequestId: requestId,
      sessionId: sesionId,
      userId: invitado.userId,
      amount: 2200,
      noTipAmount: 2000,
      method: 'POS',
      prepaid: false,
    });

    // 201 con la sesión: amountPaid "2000.00" y tips "200.00", sin users (DP-155).
    exigirEstado('T12', respuesta, 201);
    const sesion = respuesta.body as Registro;
    expect(sesion).toMatchObject({ id: sesionId, amountPaid: '2000.00', tips: '200.00', total: '5000.00' });
    expect(sesion).not.toHaveProperty('users');
    expect(sesion).not.toHaveProperty('orders');
    const enLaBase = await leerSesion(base, sesionId);
    expect({ amountPaid: enLaBase.amountPaid, tips: enLaBase.tips }).toEqual({ amountPaid: '2000.00', tips: '200.00' });

    // T07 trae un pago de "2200.00", con method POS, prepaid falso y user con el id del invitado (C10).
    const t07 = await pagosDeSesion(jwtMozo, sesionId);
    exigirEstado('T07', t07, 200);
    expect(t07.body as Registro[]).toEqual([
      expect.objectContaining({
        amount: '2200.00',
        method: 'POS',
        prepaid: false,
        user: expect.objectContaining({ id: invitado.userId }),
      }),
    ]);
    // En la base: currency UYU y el userId del cuerpo (DP-155).
    expect(await leerPagos(base, sesionId)).toEqual([
      expect.objectContaining({ amount: '2200.00', currency: 'UYU', method: 'POS', prepaid: 0, userId: invitado.userId }),
    ]);

    // T06 ya no trae la solicitud (ni Redis su clave), el pedido sigue sin pagar y el stream no recibe ningún evento (C9).
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual([]);
    expect(await redis.exists(claveDeSolicitud(r.id, requestId))).toBe(0);
    const pedido = await leerPedido(base, pedidoId);
    expect({ isPaid: pedido.isPaid, paidAt: pedido.paidAt }).toEqual({ isPaid: 0, paidAt: null });
    expect(await stream.eventosTrasLaVentana()).toEqual([]);

    // La respuesta valida contra la entrada de T12 en docs/api/openapi.yaml.
    exigirOpenApi({ ruta: RUTA_OPENAPI_TK13.pagar, metodo: 'post', codigo: 201 }, respuesta.body);
  });
});

describe('T12 · el pago que salda la mesa', () => {
  const contexto = conRestaurante('T12 Saldada', { mesas: [1, 2, 3], precios: ['5000'] });

  test('T12 · El pago que salda la mesa marca los pedidos y borra las solicitudes de la sesión, salvo con `prepaid`', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    // Dos mesas con un pedido confirmed de 5000 cada una.
    const deLaPrimera = await contexto.invitados.entrar();
    const primera = Number((await unirseOk(r.id, 1, deLaPrimera.userId)).id);
    const pedidoPrimera = await pedidoConfirmado(deLaPrimera, primera, r.productos[0]);
    const deLaSegunda = await contexto.invitados.entrar();
    const segunda = Number((await unirseOk(r.id, 2, deLaSegunda.userId)).id);
    const pedidoSegunda = await pedidoConfirmado(deLaSegunda, segunda, r.productos[0]);
    // Otra sesión del mismo restaurante, en la mesa 3.
    const deLaOtra = await contexto.invitados.entrar();
    const otra = Number((await unirseOk(r.id, 3, deLaOtra.userId)).id);
    // En cada una de las dos sesiones, dos solicitudes: una por el saldo y otra de 1000; y una de la otra sesión.
    const pedir = (invitado: { userId: number; jwt: string }, mesa: number, sesion: number, monto: number) =>
      pedirCobroOk(
        invitado.jwt,
        solicitudDeCobro({
          userId: invitado.userId,
          restaurantId: r.id,
          tableNumber: mesa,
          tableSessionId: sesion,
          amount: monto,
          noTipAmount: monto,
          method: 'Cash',
        }),
      );
    const saldoPrimera = await pedir(deLaPrimera, 1, primera, 5000);
    const restoPrimera = await pedir(deLaPrimera, 1, primera, 1000);
    const saldoSegunda = await pedir(deLaSegunda, 2, segunda, 5000);
    const restoSegunda = await pedir(deLaSegunda, 2, segunda, 1000);
    const deOtraSesion = await pedir(deLaOtra, 3, otra, 1000);
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual(
      idsOrdenados([saldoPrimera, restoPrimera, saldoSegunda, restoSegunda, deOtraSesion]),
    );
    const stream = await abrirEventos(jwtMozo);
    contexto.streams.push(stream);

    // En la primera mesa, por el saldo con prepaid false; en la segunda, por el saldo con prepaid true.
    const sinPrepago = await confirmarPago(jwtMozo, primera, {
      paymentRequestId: String(saldoPrimera.id),
      sessionId: primera,
      userId: deLaPrimera.userId,
      amount: 5000,
      noTipAmount: 5000,
      method: 'Cash',
      prepaid: false,
    });
    const conPrepago = await confirmarPago(jwtMozo, segunda, {
      paymentRequestId: String(saldoSegunda.id),
      sessionId: segunda,
      userId: deLaSegunda.userId,
      amount: 5000,
      noTipAmount: 5000,
      method: 'Cash',
      prepaid: true,
    });

    // Las dos responden 201 y los pedidos de las dos mesas quedan con isPaid y paidAt (DP-128).
    exigirEstado('T12 con prepaid false', sinPrepago, 201);
    exigirEstado('T12 con prepaid true', conPrepago, 201);
    for (const pedidoId of [pedidoPrimera, pedidoSegunda]) {
      const pedido = await leerPedido(base, pedidoId);
      expect({ pedido: pedidoId, isPaid: pedido.isPaid, conPaidAt: pedido.paidAt !== null }).toEqual({
        pedido: pedidoId,
        isPaid: 1,
        conPaidAt: true,
      });
    }
    // T06: ninguna de la primera sesión; de la segunda, la que no se confirmó; y la de la otra sesión (3.3, DP-155).
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual(idsOrdenados([restoSegunda, deOtraSesion]));
    // El stream no recibe ningún evento (C9).
    expect(await stream.eventosTrasLaVentana()).toEqual([]);
  });
});

describe('T12 · una solicitud que ya no está (RA-5)', () => {
  const contexto = conRestaurante('T12 Ya No Esta', { mesas: [1], precios: ['5000'] });

  test('T12 · Una solicitud que ya no está se cobra igual (RA-5)', async () => {
    const base = contexto.base();
    const redis = contexto.redis();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    // Una mesa con saldo pendiente (total 5000, nada pagado) y una solicitud de 1000.
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    const solicitud = await pedirCobroOk(
      invitado.jwt,
      solicitudDeCobro({
        userId: invitado.userId,
        restaurantId: r.id,
        tableNumber: 1,
        tableSessionId: sesionId,
        amount: 1000,
        noTipAmount: 1000,
        method: 'Cash',
      }),
    );
    const requestId = String(solicitud.id);
    // Otra tablet ya la eliminó: su clave ya no está en Redis y T06 no la trae.
    expect(await redis.del(claveDeSolicitud(r.id, requestId))).toBe(1);
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual([]);
    const inicial = await leerSesion(base, sesionId);
    expect({ total: inicial.total, amountPaid: inicial.amountPaid }).toEqual({ total: '5000.00', amountPaid: '0.00' });

    const respuesta = await confirmarPago(jwtMozo, sesionId, {
      paymentRequestId: requestId,
      sessionId: sesionId,
      userId: invitado.userId,
      amount: 1000,
      noTipAmount: 1000,
      method: 'Cash',
      prepaid: false,
    });

    // 201, amountPaid sube y T07 trae el pago: confirmar no revisa que la solicitud siga existiendo (RA-5, DP-157).
    exigirEstado('T12 de una solicitud que ya no está', respuesta, 201);
    expect(respuesta.body).toMatchObject({ id: sesionId, amountPaid: '1000.00' });
    expect((await leerSesion(base, sesionId)).amountPaid).toBe('1000.00');
    const t07 = await pagosDeSesion(jwtMozo, sesionId);
    exigirEstado('T07', t07, 200);
    expect(t07.body as Registro[]).toEqual([
      expect.objectContaining({ amount: '1000.00', user: expect.objectContaining({ id: invitado.userId }) }),
    ]);
  });
});

describe('T12 · C11, reproducido a propósito (DP-50)', () => {
  const contexto = conRestaurante('T12 C11', { mesas: [1], precios: ['5000'] });

  // C11 se reproduce a propósito (DP-50, DP-156): los montos se escriben antes de validar userId.
  test('T12 · C11 · con `userId: "guest"`, T12 escribe los montos y responde 400', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    // Una mesa con un pedido confirmed de 5000 y una solicitud con userId "guest" (como la de ESC-6).
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const pedidoId = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    const solicitud = await pedirCobroOk(
      invitado.jwt,
      solicitudDeCobro({
        userId: 'guest',
        restaurantId: r.id,
        tableNumber: 1,
        tableSessionId: sesionId,
        amount: 1100,
        noTipAmount: 1000,
        method: 'Cash',
      }),
    );
    const requestId = String(solicitud.id);
    const t07Antes = await pagosDeSesion(jwtMozo, sesionId);
    exigirEstado('T07 antes', t07Antes, 200);
    expect(t07Antes.body).toEqual([]);
    const inicial = await leerSesion(base, sesionId);
    expect({ amountPaid: inicial.amountPaid, tips: inicial.tips }).toEqual({ amountPaid: '0.00', tips: '0.00' });

    const respuesta = await confirmarPago(jwtMozo, sesionId, {
      paymentRequestId: requestId,
      sessionId: sesionId,
      userId: 'guest',
      amount: 1100,
      noTipAmount: 1000,
      method: 'Cash',
      prepaid: false,
    });

    // 400.
    exigirEstado('T12 con userId "guest"', respuesta, 400);
    // La sesión queda con amountPaid "1000.00" y tips "100.00" (C11, DP-156).
    const despues = await leerSesion(base, sesionId);
    expect({ amountPaid: despues.amountPaid, tips: despues.tips }).toEqual({ amountPaid: '1000.00', tips: '100.00' });
    // T07 no trae ningún pago nuevo, la solicitud sigue en T06 y el pedido sigue sin pagar (DP-156).
    const t07 = await pagosDeSesion(jwtMozo, sesionId);
    exigirEstado('T07 después', t07, 200);
    expect(t07.body).toEqual([]);
    expect(await leerPagos(base, sesionId)).toEqual([]);
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual([requestId]);
    const pedido = await leerPedido(base, pedidoId);
    expect({ isPaid: pedido.isPaid, paidAt: pedido.paidAt }).toEqual({ isPaid: 0, paidAt: null });
  });
});

describe('T12 · C11 con un monto que cubre el total, reproducido a propósito (DP-50)', () => {
  // Restaurante propio: T06 trae todas las solicitudes del restaurante, y la del otro test de C11 quedaría en la lista.
  const contexto = conRestaurante('T12 C11 Total', { mesas: [1], precios: ['5000'] });

  // C11 se reproduce a propósito (DP-50, DP-156): escribe los montos, pero no salda la mesa ni borra solicitudes.
  test('T12 · C11 · aunque el monto cubra el total, T12 con `userId: "guest"` no marca los pedidos ni borra las solicitudes de la sesión', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    // Una mesa con un pedido confirmed de 5000.
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    const pedidoId = await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    expect((await leerSesion(base, sesionId)).total).toBe('5000.00');
    // Una solicitud con userId "guest" (como la de ESC-6) por el total, y otra de la misma sesión con el userId numérico.
    const deGuest = await pedirCobroOk(
      invitado.jwt,
      solicitudDeCobro({
        userId: 'guest',
        restaurantId: r.id,
        tableNumber: 1,
        tableSessionId: sesionId,
        amount: 5500,
        noTipAmount: 5000,
        method: 'Cash',
      }),
    );
    const otra = await pedirCobroOk(
      invitado.jwt,
      solicitudDeCobro({
        userId: invitado.userId,
        restaurantId: r.id,
        tableNumber: 1,
        tableSessionId: sesionId,
        amount: 1000,
        noTipAmount: 1000,
        method: 'Cash',
      }),
    );
    const requestId = String(deGuest.id);
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual(idsOrdenados([deGuest, otra]));
    const t07Antes = await pagosDeSesion(jwtMozo, sesionId);
    exigirEstado('T07 antes', t07Antes, 200);
    expect(t07Antes.body).toEqual([]);
    const inicial = await leerSesion(base, sesionId);
    expect({ amountPaid: inicial.amountPaid, tips: inicial.tips }).toEqual({ amountPaid: '0.00', tips: '0.00' });

    const respuesta = await confirmarPago(jwtMozo, sesionId, {
      paymentRequestId: requestId,
      sessionId: sesionId,
      userId: 'guest',
      amount: 5500,
      noTipAmount: 5000,
      method: 'Cash',
      prepaid: false,
    });

    // 400.
    exigirEstado('T12 con userId "guest" por el total', respuesta, 400);
    // La sesión queda con amountPaid "5000.00" y tips "500.00" (C11, DP-156).
    const despues = await leerSesion(base, sesionId);
    expect({ amountPaid: despues.amountPaid, tips: despues.tips }).toEqual({ amountPaid: '5000.00', tips: '500.00' });
    // El pedido sigue sin pagar: en el camino de C11 no se salda la mesa (DP-156).
    const pedido = await leerPedido(base, pedidoId);
    expect({ isPaid: pedido.isPaid, paidAt: pedido.paidAt }).toEqual({ isPaid: 0, paidAt: null });
    // T07 no trae ningún pago, ni hay payment en la base.
    const t07 = await pagosDeSesion(jwtMozo, sesionId);
    exigirEstado('T07 después', t07, 200);
    expect(t07.body).toEqual([]);
    expect(await leerPagos(base, sesionId)).toEqual([]);
    // T06 sigue trayendo las dos solicitudes: en el camino de C11 no se borra ninguna (DP-156).
    expect(idsOrdenados(await solicitudesOk(jwtMozo))).toEqual(idsOrdenados([deGuest, otra]));
  });
});

describe('T12 · O2, reproducido a propósito (DP-50)', () => {
  const contexto = conRestaurante('T12 O2', { mesas: [1], precios: ['5000'] });

  // O2 se reproduce a propósito (DP-50): @Roles sin RolesGuard y sin chequeo de restaurante; SEG-c2 lo comprueba.
  test('T12 · T12 reproduce O2: un invitado y un mozo de otro restaurante también confirman', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    // Dos solicitudes de $1 de la mesa.
    const deUnPeso = () =>
      pedirCobroOk(
        invitado.jwt,
        solicitudDeCobro({
          userId: invitado.userId,
          restaurantId: r.id,
          tableNumber: 1,
          tableSessionId: sesionId,
          amount: 1,
          noTipAmount: 1,
          method: 'Cash',
        }),
      );
    const primera = await deUnPeso();
    const segunda = await deUnPeso();
    expect((await leerSesion(base, sesionId)).amountPaid).toBe('0.00');
    const cuerpo = (solicitud: Registro): object => ({
      paymentRequestId: String(solicitud.id),
      sessionId: sesionId,
      userId: invitado.userId,
      amount: 1,
      noTipAmount: 1,
      method: 'Cash',
      prepaid: false,
    });

    const delInvitado = await confirmarPago(invitado.jwt, sesionId, cuerpo(primera));
    const delMozoAjeno = await confirmarPago(jwtVigente(contexto.otro().mozo, 'waiter'), sesionId, cuerpo(segunda));

    // 201 las dos veces y amountPaid sube $2.
    expect([delInvitado.status, delMozoAjeno.status]).toEqual([201, 201]);
    expect((await leerSesion(base, sesionId)).amountPaid).toBe('2.00');
  });
});

describe('T12 · rechazos', () => {
  const contexto = conRestaurante('T12 Rechazos', { mesas: [1, 2], precios: ['5000'] });

  test('T12 · T12 rechaza un cuerpo inválido, un monto mayor que el total, un usuario inexistente y una sesión cerrada o inexistente', async () => {
    const base = contexto.base();
    const redis = contexto.redis();
    const r = contexto.restaurante();
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    // La mesa 1, abierta, con total "5000.00", y una solicitud de 10.
    const invitado = await contexto.invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    await pedidoConfirmado(invitado, sesionId, r.productos[0]);
    const solicitud = await pedirCobroOk(
      invitado.jwt,
      solicitudDeCobro({
        userId: invitado.userId,
        restaurantId: r.id,
        tableNumber: 1,
        tableSessionId: sesionId,
        amount: 10,
        noTipAmount: 10,
        method: 'Cash',
      }),
    );
    // La mesa 2, con un pedido de 5000, una solicitud de 10 y la sesión cerrada en la base.
    const otro = await contexto.invitados.entrar();
    const sesionCerrada = Number((await unirseOk(r.id, 2, otro.userId)).id);
    await pedidoConfirmado(otro, sesionCerrada, r.productos[0]);
    const deLaCerrada = await pedirCobroOk(
      otro.jwt,
      solicitudDeCobro({
        userId: otro.userId,
        restaurantId: r.id,
        tableNumber: 2,
        tableSessionId: sesionCerrada,
        amount: 10,
        noTipAmount: 10,
        method: 'Cash',
      }),
    );
    await cerrarEnLaBase(base, sesionCerrada, r.mesas[2]);
    const inexistente = await idInexistente(base, 'table_session');
    const usuarioInexistente = await idDeUsuarioInexistente(base);

    /** Un cuerpo válido de la mesa 1 con los cambios dados; un cambio `undefined` saca el campo. */
    const conCambios = (cambios: Record<string, unknown>): Record<string, unknown> =>
      sinIndefinidos({
        paymentRequestId: String(solicitud.id),
        sessionId: sesionId,
        userId: invitado.userId,
        amount: 10,
        noTipAmount: 10,
        method: 'Cash',
        prepaid: false,
        ...cambios,
      });

    const foto = async (): Promise<unknown> => {
      const abierta = await leerSesion(base, sesionId);
      const cerrada = await leerSesion(base, sesionCerrada);
      return {
        abierta: { amountPaid: abierta.amountPaid, tips: abierta.tips, pagos: await leerPagos(base, sesionId) },
        cerrada: { amountPaid: cerrada.amountPaid, tips: cerrada.tips, pagos: await leerPagos(base, sesionCerrada) },
        solicitudes: (await clavesDeSolicitudesDe(redis, r.id)).sort(),
      };
    };
    const antes = await foto();
    expect(antes).toMatchObject({
      abierta: { amountPaid: '0.00', tips: '0.00', pagos: [] },
      cerrada: { pagos: [] },
      solicitudes: [claveDeSolicitud(r.id, String(solicitud.id)), claveDeSolicitud(r.id, String(deLaCerrada.id))].sort(),
    });

    const respuestas = [
      // Mayor que el total "5000.00".
      await confirmarPago(jwtMozo, sesionId, conCambios({ amount: 5000.01, noTipAmount: 5000.01 })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ amount: -1, noTipAmount: undefined })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ amount: 10, noTipAmount: 11 })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ amount: '10', noTipAmount: undefined })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ amount: 1.234, noTipAmount: undefined })),
      // Fuera de decimal(10,2): más de 99999999.99, todo a propina (DP-138).
      await confirmarPago(jwtMozo, sesionId, conCambios({ amount: 100000000, noTipAmount: 0 })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ paymentRequestId: undefined })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ method: 5 })),
      // Un userId numérico que no es de ningún usuario, y uno que no es un entero positivo (DP-155).
      await confirmarPago(jwtMozo, sesionId, conCambios({ userId: usuarioInexistente })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ userId: 0 })),
      // Un userId que no es número ni texto: 400 antes de pasar por Number() (DP-155, hallazgo 4 del PR #31). El
      // arreglo lleva el id del invitado, que existe: Number([id]) daría ese id y cobraría a su nombre. `{}` daría NaN
      // e iría por C11. Un texto vacío pasa por Number() y da 0: 400 sin escribir.
      await confirmarPago(jwtMozo, sesionId, conCambios({ userId: true })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ userId: [invitado.userId] })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ userId: {} })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ userId: null })),
      await confirmarPago(jwtMozo, sesionId, conCambios({ userId: '' })),
      // Sesión cerrada, con su propia solicitud y su comensal.
      await confirmarPago(
        jwtMozo,
        sesionCerrada,
        conCambios({ paymentRequestId: String(deLaCerrada.id), sessionId: sesionCerrada, userId: otro.userId }),
      ),
      await confirmarPago(jwtMozo, inexistente, conCambios({ sessionId: inexistente })),
      await confirmarPago(jwtMozo, 'abc', conCambios({})),
      await confirmarPago(undefined, sesionId, conCambios({})),
    ];
    const estados = respuestas.map((respuesta) => respuesta.status);

    // Nunca 500 (DP-138).
    expect(estados.filter((estado) => estado >= 500)).toEqual([]);
    expect(estados).toEqual([
      ...Array<number>(15).fill(400),
      // Sesión cerrada, sesión inexistente, id que no es número y sin JWT.
      409, 404, 400, 401,
    ]);
    // No cambia amountPaid, tips, payment ni las solicitudes de Redis.
    expect(await foto()).toEqual(antes);
  });
});
