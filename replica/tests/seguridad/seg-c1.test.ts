// Change tk-08-simulador-ordenes · spec contrato-replica · requirement "SEG-c1 · O1: la ayuda no se apaga".
// Scenario: "SEG-c1 · O1: la ayuda no se apaga, y el segundo pedido no se distingue del primero".
// Decisiones: DP-130 (request-help), DP-136 (dónde corre, datos y evidencia), DP-15 (JWT del primer mozo firmado por la
// prueba), DP-50 (O1 se reproduce a propósito). Corre en la CI, sobre los datos iniciales: restaurante 1, mesa 6.
// Lo del comensal va por HTTP con las mismas peticiones que ESC-1 y ESC-4 (/auth/guest, /join, request-help).
// Al terminar deja la mesa libre y borra la sesión y el invitado (apoyo/limpieza.ts con el restaurante 1: la sesión,
// su intermedia, los pedidos y los pagos del restaurante 1 no son datos iniciales, y solo borra usuarios por los emails
// de los invitados de la prueba). Con EVIDENCIA_DIR, guarda docs/evidencias/tk-08/seg-c1.md (apoyo/evidencia.ts).
import { randomUUID } from 'node:crypto';
import { abrirConexion } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { emailDeInvitado, exigirEstado, rutaJoin, rutaMesas } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { EMAIL, idDeUsuario, RESTAURANTE_1 } from '../apoyo/datos-iniciales';
import { Evidencia } from '../apoyo/evidencia';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica } from '../apoyo/limpieza';

const MESA = 6;

describe('SEG-c1 · O1: la ayuda no se apaga', () => {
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

  test('SEG-c1 · O1: la ayuda no se apaga, y el segundo pedido no se distingue del primero', async () => {
    const base = conexion as Conexion;
    const evidencia = new Evidencia('seg-c1', 'SEG-c1 · O1: la ayuda no se apaga');
    const jwtMozo = jwtVigente(await idDeUsuario(base, EMAIL.mozo1DelRestaurante1), 'waiter');
    const mesaEnT05 = (mesas: Registro[]): Registro | undefined => mesas.find((mesa) => mesa.number === MESA);

    // Dado: la mesa 6 del restaurante 1 está libre.
    const inicial = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo });
    exigirEstado('T05 inicial', inicial, 200);
    expect(mesaEnT05(inicial.body as Registro[])).toBeUndefined();

    // Un invitado ocupa la mesa y pide ayuda, como ESC-1 y ESC-4.
    const guestId = randomUUID();
    emailsDeInvitados.push(emailDeInvitado(guestId));
    const entrada = await evidencia.pedir('POST', '/auth/guest', { cuerpo: { guestId } });
    exigirEstado('POST /auth/guest', entrada, 201);
    const userId = Number(entrada.body.user.id);
    const jwtInvitado = String(entrada.body.access_token);
    const union = await evidencia.pedir('POST', rutaJoin(RESTAURANTE_1, MESA), { cuerpo: { userId } });
    exigirEstado('/join', union, 201);
    const sesionId = Number(union.body.id);
    const primerPedido = await evidencia.pedir('PUT', `/table-sessions/${sesionId}/request-help`, { jwt: jwtInvitado });
    exigirEstado('primer request-help', primerPedido, 200);

    // T05 con el JWT del primer mozo: la sesión trae requestingHelp en true.
    const despuesDelPrimero = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo });
    exigirEstado('T05 tras el primer pedido', despuesDelPrimero, 200);
    const sesionAntes = mesaEnT05(despuesDelPrimero.body as Registro[])?.activeSession as Registro | undefined;
    expect({ sesion: sesionAntes?.id, requestingHelp: sesionAntes?.requestingHelp }).toEqual({
      sesion: sesionId,
      requestingHelp: true,
    });

    // El mismo invitado vuelve a pedir ayuda: T05 devuelve la activeSession igual, campo por campo.
    const segundoPedido = await evidencia.pedir('PUT', `/table-sessions/${sesionId}/request-help`, {
      jwt: jwtInvitado,
    });
    exigirEstado('segundo request-help', segundoPedido, 200);
    const despuesDelSegundo = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo });
    exigirEstado('T05 tras el segundo pedido', despuesDelSegundo, 200);
    const sesionDespues = mesaEnT05(despuesDelSegundo.body as Registro[])?.activeSession as Registro | undefined;
    expect(sesionDespues).toEqual(sesionAntes);

    evidencia.guardar();
  });
});
