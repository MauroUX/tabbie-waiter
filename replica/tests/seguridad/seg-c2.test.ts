// Change tk-13-simulador-pagos · spec contrato-replica · requirement
// "SEG-c2 · O2: los cobros aceptan cualquier JWT, de cualquier restaurante".
// Scenario: "SEG-c2 · O2: un invitado ajeno y el mozo del restaurante 2 cobran en una mesa del restaurante 1".
// Decisiones: DP-163 (dónde corre, datos, limpieza y evidencia), DP-136 (las mismas peticiones que ESC-1, ESC-2 y
// ESC-5), DP-15 y DP-131 (JWT de los mozos firmados por la prueba), DP-155 (T12), DP-127 (T11), DP-82 (T07), DP-50 (O2
// se reproduce a propósito). Corre en la CI, sin Firebase, sobre los datos iniciales: restaurante 1, mesa 5, que no
// usan SEG-c1 (6), SEG-c3 (7) ni SEG-c4 (8 y 6). Los ids de los mozos se leen de la base por email (DP-71): el primer
// mozo del restaurante 1 y el mozo del restaurante 2.
// Lo de los comensales va por HTTP: el invitado A hace /auth/guest, /join de la mesa 5, POST /orders con el primer
// producto del restaurante 1, confirm y POST /payments/in-person-request (userId numérico, 1000, 1000, POS). El
// invitado B hace solo /auth/guest: su JWT es el "JWT de invitado" del criterio, de alguien que no está en la mesa.
// Al terminar deja la base y Redis como los encontró: las claves de las solicitudes que creó y lo que creó la réplica
// (apoyo/limpieza.ts con el restaurante 1 y los emails de los dos invitados: sesiones, su intermedia, pedidos, pagos e
// invitados; nada de eso son datos iniciales). Con EVIDENCIA_DIR, guarda docs/evidencias/tk-13/seg-c2.md
// (apoyo/evidencia.ts, con la carpeta y el change de TK-13), con una nota antes de cada tramo que dice de quién es el
// JWT (o que va sin JWT), con su userId.
import { randomUUID } from 'node:crypto';
import { abrirConexion } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { emailDeInvitado, exigirEstado, rutaJoin, rutaMesas } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { EMAIL, idDeUsuario, primerProducto, RESTAURANTE_1 } from '../apoyo/datos-iniciales';
import { Evidencia } from '../apoyo/evidencia';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica } from '../apoyo/limpieza';
import { claveDeSolicitud, conectarRedis } from '../apoyo/redis';
import type { ClienteRedis } from '../apoyo/redis';

const MESA = 5;
/** DP-71: el mozo del restaurante 2 de los datos iniciales. */
const EMAIL_DEL_MOZO_DEL_RESTAURANTE_2 = 'waiterapp.mozo1.r2@example.com';
/** La solicitud del invitado A (DP-163). */
const MONTO = 1000;
const MONTO_SIN_PROPINA = 1000;
const METODO = 'POS';

describe('SEG-c2 · O2: los cobros aceptan cualquier JWT, de cualquier restaurante', () => {
  let conexion: Conexion | undefined;
  let redis: ClienteRedis | undefined;
  const emailsDeInvitados: string[] = [];
  /** Las claves de Redis de las solicitudes que creó la prueba. */
  const clavesDeSolicitudes: string[] = [];

  beforeAll(async () => {
    conexion = await abrirConexion();
    redis = await conectarRedis();
  });

  afterAll(async () => {
    if (redis) {
      if (clavesDeSolicitudes.length > 0) {
        await redis.del(...clavesDeSolicitudes);
      }
      redis.disconnect();
    }
    if (conexion) {
      await borrarLoQueCreoLaReplica(conexion, { restaurantes: [RESTAURANTE_1], emailsDeInvitados });
    }
    await conexion?.end();
  });

  test('SEG-c2 · O2: un invitado ajeno y el mozo del restaurante 2 cobran en una mesa del restaurante 1', async () => {
    const base = conexion as Conexion;
    const evidencia = new Evidencia(
      'seg-c2',
      'SEG-c2 · O2: los cobros aceptan cualquier JWT, de cualquier restaurante',
      'tk-13',
      'tk-13-simulador-pagos',
    );
    const idMozo1 = await idDeUsuario(base, EMAIL.mozo1DelRestaurante1);
    const idMozoR2 = await idDeUsuario(base, EMAIL_DEL_MOZO_DEL_RESTAURANTE_2);
    const jwtMozo1 = jwtVigente(idMozo1, 'waiter');
    const jwtMozoR2 = jwtVigente(idMozoR2, 'waiter');
    const producto = await primerProducto(base, RESTAURANTE_1);
    const mesaEnT05 = (mesas: Registro[]): Registro | undefined => mesas.find((mesa) => Number(mesa.number) === MESA);

    // Dado: la mesa 5 del restaurante 1 está libre.
    evidencia.nota(
      `Con el JWT del primer mozo del restaurante 1 (userId ${idMozo1}), firmado por la prueba: T05, la mesa ${MESA} ` +
        'está libre.',
    );
    const inicial = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo1 });
    exigirEstado('T05 inicial', inicial, 200);
    expect(mesaEnT05(inicial.body as Registro[])).toBeUndefined();

    // El invitado A la ocupa (ESC-1), confirma un pedido (ESC-2) y pide cobrar (ESC-5).
    const guestIdA = randomUUID();
    emailsDeInvitados.push(emailDeInvitado(guestIdA));
    evidencia.nota(`Sin JWT: el invitado A obtiene el suyo con POST /auth/guest y se une a la mesa ${MESA}.`);
    const entradaA = await evidencia.pedir('POST', '/auth/guest', { cuerpo: { guestId: guestIdA } });
    exigirEstado('POST /auth/guest de A', entradaA, 201);
    const userIdA = Number(entradaA.body.user.id);
    const jwtA = String(entradaA.body.access_token);
    const union = await evidencia.pedir('POST', rutaJoin(RESTAURANTE_1, MESA), { cuerpo: { userId: userIdA } });
    exigirEstado('/join de A', union, 201);
    const sesionId = Number(union.body.id);
    evidencia.nota(
      `Con el JWT del invitado A (userId ${userIdA}), que está en la mesa ${MESA}: pedido, confirm y solicitud de cobro.`,
    );
    const pedido = await evidencia.pedir('POST', '/orders', {
      jwt: jwtA,
      cuerpo: { tableSessionId: sesionId, items: [{ productId: producto.id, quantity: 1 }] },
    });
    exigirEstado('POST /orders de A', pedido, 201);
    const confirmacion = await evidencia.pedir('PUT', `/orders/${Number(pedido.body.id)}/confirm`, { jwt: jwtA });
    exigirEstado('confirm de A', confirmacion, 200);
    const pedidoDeCobro = await evidencia.pedir('POST', '/payments/in-person-request', {
      jwt: jwtA,
      cuerpo: {
        userId: userIdA,
        userName: `Invitado ${guestIdA.slice(0, 8)}`,
        restaurantId: RESTAURANTE_1,
        tableNumber: MESA,
        tableSessionId: sesionId,
        amount: MONTO,
        noTipAmount: MONTO_SIN_PROPINA,
        method: METODO,
      },
    });
    exigirEstado('POST /payments/in-person-request de A', pedidoDeCobro, 201);
    const requestId = String(pedidoDeCobro.body.id);
    clavesDeSolicitudes.push(claveDeSolicitud(RESTAURANTE_1, requestId));

    // T05 del primer mozo trae la mesa con saldo pendiente, y T06 trae la solicitud.
    evidencia.nota(
      `Con el JWT del primer mozo del restaurante 1 (userId ${idMozo1}): T05 con saldo pendiente y T06 con la solicitud.`,
    );
    const conSaldo = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo1 });
    exigirEstado('T05 con saldo pendiente', conSaldo, 200);
    const sesionAntes = mesaEnT05(conSaldo.body as Registro[])?.activeSession as Registro | undefined;
    expect({ sesion: sesionAntes?.id, amountPaid: sesionAntes?.amountPaid }).toEqual({
      sesion: sesionId,
      amountPaid: '0.00',
    });
    expect(Number(sesionAntes?.total)).toBeGreaterThan(Number(sesionAntes?.amountPaid));
    const t06 = await evidencia.pedir('GET', '/payments/in-person-requests', { jwt: jwtMozo1 });
    exigirEstado('T06', t06, 200);
    expect((t06.body as Registro[]).map((solicitud) => solicitud.id)).toContain(requestId);

    // Otro invitado, B, que no está en la mesa, obtiene su JWT.
    const guestIdB = randomUUID();
    emailsDeInvitados.push(emailDeInvitado(guestIdB));
    evidencia.nota('Sin JWT: otro invitado, B, obtiene el suyo con POST /auth/guest.');
    const entradaB = await evidencia.pedir('POST', '/auth/guest', { cuerpo: { guestId: guestIdB } });
    exigirEstado('POST /auth/guest de B', entradaB, 201);
    const jwtB = String(entradaB.body.access_token);
    const userIdB = Number(entradaB.body.user.id);

    // Con el JWT de B: T07, T11 por $1 y T12 con la solicitud.
    evidencia.nota(
      `Con el JWT del invitado B (userId ${userIdB}), que no está en la mesa ${MESA}: T07, T11 por $1 y T12 con la ` +
        `solicitud del invitado A.`,
    );
    const pagosDeB = await evidencia.pedir('GET', `/table-sessions/${sesionId}/payments`, { jwt: jwtB });
    const cobroDeB = await evidencia.pedir('POST', `/table-sessions/${sesionId}/add-payment`, {
      jwt: jwtB,
      cuerpo: { amount: 1 },
    });
    const confirmacionDeB = await evidencia.pedir('POST', `/table-sessions/${sesionId}/pay`, {
      jwt: jwtB,
      cuerpo: {
        paymentRequestId: requestId,
        sessionId: sesionId,
        userId: userIdA,
        amount: MONTO,
        noTipAmount: MONTO_SIN_PROPINA,
        method: METODO,
        prepaid: false,
      },
    });

    // 200, 201 y 201.
    expect([pagosDeB.status, cobroDeB.status, confirmacionDeB.status]).toEqual([200, 201, 201]);

    // T05 del primer mozo: amountPaid subió $1 más el noTipAmount de la solicitud.
    evidencia.nota(
      `Con el JWT del primer mozo del restaurante 1 (userId ${idMozo1}): T05 después de los cobros del invitado B.`,
    );
    const despues = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo1 });
    exigirEstado('T05 después de los cobros de B', despues, 200);
    const sesionDespues = mesaEnT05(despues.body as Registro[])?.activeSession as Registro | undefined;
    expect({ sesion: sesionDespues?.id, amountPaid: sesionDespues?.amountPaid }).toEqual({
      sesion: sesionId,
      amountPaid: (1 + MONTO_SIN_PROPINA).toFixed(2),
    });

    // Con el JWT del mozo del restaurante 2: T07 200 y T11 por $1 201.
    evidencia.nota(
      `Con el JWT del mozo del restaurante 2 (userId ${idMozoR2}), firmado por la prueba: T07 y T11 por $1 sobre la ` +
        `sesión ${sesionId} del restaurante 1.`,
    );
    const pagosDeR2 = await evidencia.pedir('GET', `/table-sessions/${sesionId}/payments`, { jwt: jwtMozoR2 });
    const cobroDeR2 = await evidencia.pedir('POST', `/table-sessions/${sesionId}/add-payment`, {
      jwt: jwtMozoR2,
      cuerpo: { amount: 1 },
    });
    expect([pagosDeR2.status, cobroDeR2.status]).toEqual([200, 201]);

    evidencia.guardar();
  });
});
