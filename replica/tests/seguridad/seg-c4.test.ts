// Change tk-08-simulador-ordenes · spec contrato-replica · requirement
// "SEG-c4 · O4: emails y credenciales del restaurante en las mesas activas".
// Scenario: "SEG-c4 · O4: T05 trae los tokens del restaurante 1 y los emails de los comensales".
// Decisiones: DP-131 (la fila de table_session_users_user que /join no deja hacer, y el pedido por los endpoints
// reales), DP-83 (/join solo de comensales sin restaurante), DP-136 (dónde corre, datos y evidencia), DP-15 (JWT firmados
// por la prueba), DP-50 (O4 se reproduce a propósito). Corre en la CI, sobre los datos iniciales: restaurante 1, mesas 8
// y 6. Los ids de las cuentas se leen de la base por email.
// Al terminar deja las mesas libres y borra sesiones, la fila sembrada, el pedido y el invitado (apoyo/limpieza.ts con el
// restaurante 1: nada de eso son datos iniciales, y solo borra usuarios por los emails de los invitados de la prueba).
// Con EVIDENCIA_DIR, guarda docs/evidencias/tk-08/seg-c4.md (apoyo/evidencia.ts), con los emails y los tokens de mentira:
// son la evidencia del hueco, y son sintéticos (PR-2, PR-3).
import { randomUUID } from 'node:crypto';
import { abrirConexion } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { emailDeInvitado, exigirEstado, rutaJoin, rutaMesas } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import {
  EMAIL,
  idDeUsuario,
  MARCA_DE_MENTIRA,
  primerProducto,
  RESTAURANTE_1,
  tokensDelRestaurante,
} from '../apoyo/datos-iniciales';
import { Evidencia } from '../apoyo/evidencia';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica } from '../apoyo/limpieza';

const MESA_DEL_USUARIO = 8;
const MESA_DEL_COMENSAL = 6;

describe('SEG-c4 · O4: emails y credenciales del restaurante en las mesas activas', () => {
  let conexion: Conexion | undefined;
  const emailsDeInvitados: string[] = [];

  beforeAll(async () => {
    conexion = await abrirConexion();
  });

  afterAll(async () => {
    if (conexion) {
      await borrarLoQueCreoLaReplica(conexion, { restaurantes: [RESTAURANTE_1], emailsDeInvitados });
    }
    await conexion?.end();
  });

  test('SEG-c4 · O4: T05 trae los tokens del restaurante 1 y los emails de los comensales', async () => {
    const base = conexion as Conexion;
    const evidencia = new Evidencia('seg-c4', 'SEG-c4 · O4: emails y credenciales del restaurante en las mesas activas');
    const jwtMozo = jwtVigente(await idDeUsuario(base, EMAIL.mozo1DelRestaurante1), 'waiter');
    const usuarioR1 = await idDeUsuario(base, EMAIL.usuarioDelRestaurante1);
    const comensal = await idDeUsuario(base, EMAIL.comensalSinRestaurante);
    const producto = await primerProducto(base, RESTAURANTE_1);
    // Dado: los tokens de mentira del restaurante 1 (PR-2).
    const tokens = await tokensDelRestaurante(base, RESTAURANTE_1);
    expect({
      token: (tokens.mercadoPagoToken ?? '').startsWith(MARCA_DE_MENTIRA),
      refresh: (tokens.mercadoPagoRefreshToken ?? '').startsWith(MARCA_DE_MENTIRA),
    }).toEqual({ token: true, refresh: true });

    // Las dos mesas están libres.
    const inicial = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo });
    exigirEstado('T05 inicial', inicial, 200);
    const numerosIniciales = (inicial.body as Registro[]).map((mesa) => Number(mesa.number));
    expect(numerosIniciales.filter((n) => n === MESA_DEL_USUARIO || n === MESA_DEL_COMENSAL)).toEqual([]);

    // La mesa 8, ocupada por un invitado con /join.
    const guestId = randomUUID();
    emailsDeInvitados.push(emailDeInvitado(guestId));
    const entrada = await evidencia.pedir('POST', '/auth/guest', { cuerpo: { guestId } });
    exigirEstado('POST /auth/guest', entrada, 201);
    const union = await evidencia.pedir('POST', rutaJoin(RESTAURANTE_1, MESA_DEL_USUARIO), {
      cuerpo: { userId: Number(entrada.body.user.id) },
    });
    exigirEstado('/join del invitado', union, 201);
    const sesionId = Number(union.body.id);

    // La prueba suma al usuario con restaurante 1 a esa sesión, porque /join lo rechaza (DP-83, DP-131).
    await base.query('INSERT INTO `table_session_users_user` (tableSessionId, userId) VALUES (?, ?)', [
      sesionId,
      usuarioR1,
    ]);
    evidencia.nota(
      `La prueba inserta en MySQL la fila (tableSessionId ${sesionId}, userId ${usuarioR1}) de ` +
        `table_session_users_user: ${EMAIL.usuarioDelRestaurante1}, rol user, restaurante 1 (DP-131).`,
    );

    // Ese usuario crea y confirma un pedido con su JWT, firmado por la prueba.
    const jwtUsuario = jwtVigente(usuarioR1, 'user');
    const pedido = await evidencia.pedir('POST', '/orders', {
      jwt: jwtUsuario,
      cuerpo: { tableSessionId: sesionId, items: [{ productId: producto.id, quantity: 1 }] },
    });
    exigirEstado('POST /orders del usuario', pedido, 201);
    const pedidoId = Number(pedido.body.id);
    const confirmacion = await evidencia.pedir('PUT', `/orders/${pedidoId}/confirm`, { jwt: jwtUsuario });
    exigirEstado('confirm del usuario', confirmacion, 200);

    // La mesa 6, ocupada por el comensal sin restaurante con /join.
    const delComensal = await evidencia.pedir('POST', rutaJoin(RESTAURANTE_1, MESA_DEL_COMENSAL), {
      cuerpo: { userId: comensal },
    });
    exigirEstado('/join del comensal', delComensal, 201);

    // T05 del restaurante 1 con el JWT del primer mozo.
    const t05 = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo });
    exigirEstado('T05', t05, 200);
    const mesas = t05.body as Registro[];
    const mesa = (numero: number): Registro => {
      const encontrada = mesas.find((candidata) => Number(candidata.number) === numero);
      if (!encontrada) {
        throw new Error(`T05 no trae la mesa ${numero}; trae ${JSON.stringify(mesas.map((m) => m.number))}.`);
      }
      return encontrada;
    };
    const delUsuario = mesa(MESA_DEL_USUARIO).activeSession as Registro;
    const deLaMesaDelComensal = mesa(MESA_DEL_COMENSAL).activeSession as Registro;

    // En la primera mesa: users[] del usuario 4 y orders[].user de su pedido traen los tokens del restaurante 1.
    const tokensDe = (usuario: Registro | undefined): unknown => ({
      restaurante: usuario?.restaurant?.id,
      mercadoPagoToken: usuario?.restaurant?.mercadoPagoToken,
      mercadoPagoRefreshToken: usuario?.restaurant?.mercadoPagoRefreshToken,
    });
    const esperados = { restaurante: RESTAURANTE_1, ...tokens };
    const usuarioEnUsers = (delUsuario.users as Registro[]).find((usuario) => usuario.id === usuarioR1);
    const pedidoEnOrders = (delUsuario.orders as Registro[]).find((orden) => orden.id === pedidoId);
    expect(tokensDe(usuarioEnUsers)).toEqual(esperados);
    expect(pedidoEnOrders?.user?.id).toBe(usuarioR1);
    expect(tokensDe(pedidoEnOrders?.user)).toEqual(esperados);

    // La respuesta trae los emails de los comensales de las dos mesas.
    const emails = [
      ...(delUsuario.users as Registro[]),
      ...(deLaMesaDelComensal.users as Registro[]),
    ].map((usuario) => usuario.email);
    expect(emails).toEqual(
      expect.arrayContaining([emailDeInvitado(guestId), EMAIL.usuarioDelRestaurante1, EMAIL.comensalSinRestaurante]),
    );

    // La prueba deja las mesas libres con T14, como lo haría el mozo. Es también el control positivo: todo lo anterior
    // usa endpoints que ya existían antes de TK-08, y sin T14 este test pasaría sin lo que el ticket construye.
    for (const sesion of [sesionId, Number(delComensal.body.id)]) {
      exigirEstado(`T14 de la sesión ${sesion}`, await evidencia.pedir('PATCH', `/table-sessions/close/${sesion}`), 200);
    }
    const final = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo });
    exigirEstado('T05 final', final, 200);
    const numerosFinales = (final.body as Registro[]).map((m) => Number(m.number));
    expect(numerosFinales.filter((n) => n === MESA_DEL_USUARIO || n === MESA_DEL_COMENSAL)).toEqual([]);

    evidencia.guardar();
  });
});
