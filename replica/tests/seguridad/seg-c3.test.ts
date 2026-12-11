// Change tk-08-simulador-ordenes · spec contrato-replica · requirement "SEG-c3 · O3: cerrar una sesión sin JWT".
// Scenario: "SEG-c3 · O3: una sesión se cierra sin JWT".
// Decisiones: DP-129 (T14 sin guard), DP-136 (dónde corre, datos y evidencia), DP-15 (JWT del primer mozo firmado por la
// prueba), DP-50 (O3 se reproduce a propósito). Corre en la CI, sobre los datos iniciales: restaurante 1, mesa 7.
// Lo del comensal va por HTTP con las mismas peticiones que ESC-1 (/auth/guest, /join).
// Al terminar deja la mesa libre y borra la sesión y el invitado (apoyo/limpieza.ts con el restaurante 1: la sesión,
// su intermedia, los pedidos y los pagos del restaurante 1 no son datos iniciales, y solo borra usuarios por los emails
// de los invitados de la prueba). Con EVIDENCIA_DIR, guarda docs/evidencias/tk-08/seg-c3.md (apoyo/evidencia.ts).
import { randomUUID } from 'node:crypto';
import { abrirConexion } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { emailDeInvitado, exigirEstado, rutaJoin, rutaMesas } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { EMAIL, idDeUsuario, RESTAURANTE_1 } from '../apoyo/datos-iniciales';
import { Evidencia } from '../apoyo/evidencia';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica } from '../apoyo/limpieza';

const MESA = 7;

describe('SEG-c3 · O3: cerrar una sesión sin JWT', () => {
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

  test('SEG-c3 · O3: una sesión se cierra sin JWT', async () => {
    const base = conexion as Conexion;
    const evidencia = new Evidencia('seg-c3', 'SEG-c3 · O3: cerrar una sesión sin JWT');
    const jwtMozo = jwtVigente(await idDeUsuario(base, EMAIL.mozo1DelRestaurante1), 'waiter');
    const numeros = (mesas: Registro[]): number[] => mesas.map((mesa) => Number(mesa.number));

    // Dado: la mesa 7 del restaurante 1 está libre.
    const inicial = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo });
    exigirEstado('T05 inicial', inicial, 200);
    expect(numeros(inicial.body as Registro[])).not.toContain(MESA);

    // Un invitado ocupa la mesa, como ESC-1; T05 la trae.
    const guestId = randomUUID();
    emailsDeInvitados.push(emailDeInvitado(guestId));
    const entrada = await evidencia.pedir('POST', '/auth/guest', { cuerpo: { guestId } });
    exigirEstado('POST /auth/guest', entrada, 201);
    const union = await evidencia.pedir('POST', rutaJoin(RESTAURANTE_1, MESA), {
      cuerpo: { userId: Number(entrada.body.user.id) },
    });
    exigirEstado('/join', union, 201);
    const sesionId = Number(union.body.id);
    const ocupada = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo });
    exigirEstado('T05 con la mesa ocupada', ocupada, 200);
    expect(numeros(ocupada.body as Registro[])).toContain(MESA);

    // Sin Authorization.
    const cierre = await evidencia.pedir('PATCH', `/table-sessions/close/${sesionId}`);

    // La réplica responde con éxito y T05, con el JWT del primer mozo, deja de traer esa mesa.
    exigirEstado('T14 sin JWT', cierre, 200);
    const despues = await evidencia.pedir('GET', rutaMesas(RESTAURANTE_1), { jwt: jwtMozo });
    exigirEstado('T05 después del cierre', despues, 200);
    expect(numeros(despues.body as Registro[])).not.toContain(MESA);

    evidencia.guardar();
  });
});
