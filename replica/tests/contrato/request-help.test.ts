// Change tk-08-simulador-ordenes · spec contrato-replica · requirement
// "Contrato `PUT /table-sessions/:id/request-help`".
// Scenarios: "El invitado unido a la mesa pide ayuda y T05 lo muestra" y "`request-help` rechaza a quien no está en la
// sesión, una sesión cerrada o inexistente".
// Decisiones: DP-130 (guard J, usuario de la sesión, sin body, respuesta y orden de los rechazos), DP-52 (OpenAPI).
// O1 se reproduce a propósito (DP-50): nada vuelve requestingHelp a false. La sesión cerrada se cierra en la base, con un
// closedAt literal, sin depender de T14.
import { abrirConexion, Sembrado } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { exigirEstado, exigirOpenApi, Invitados, mesasActivas, unirseOk } from '../apoyo/comensal';
import type { Registro } from '../apoyo/comensal';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica, idInexistente } from '../apoyo/limpieza';
import { cerrarEnLaBase, leerSesion, pedirAyuda, RUTA_OPENAPI } from '../apoyo/mozo';
import { sembrarRestaurante } from '../apoyo/restaurante';
import type { RestauranteDePrueba } from '../apoyo/restaurante';

describe('request-help · el invitado pide ayuda', () => {
  let conexion: Conexion | undefined;
  let sembrado: Sembrado | undefined;
  let restaurante: RestauranteDePrueba | undefined;
  const invitados = new Invitados();

  beforeAll(async () => {
    conexion = await abrirConexion();
    sembrado = new Sembrado(conexion);
    restaurante = await sembrarRestaurante(sembrado, 'Ayuda', { mesas: [1], precios: [] });
  });

  afterAll(async () => {
    if (conexion && restaurante) {
      await borrarLoQueCreoLaReplica(conexion, { restaurantes: [restaurante.id], emailsDeInvitados: invitados.emails });
    }
    await sembrado?.deshacer();
    await conexion?.end();
  });

  test('request-help · El invitado unido a la mesa pide ayuda y T05 lo muestra', async () => {
    const base = conexion as Conexion;
    const r = restaurante as RestauranteDePrueba;
    const invitado = await invitados.entrar();
    const sesionId = Number((await unirseOk(r.id, 1, invitado.userId)).id);
    expect((await leerSesion(base, sesionId)).requestingHelp).toBe(0);

    const respuesta = await pedirAyuda(invitado.jwt, sesionId);

    // 200 con la sesión y requestingHelp verdadero, sin users (DP-130).
    exigirEstado('request-help', respuesta, 200);
    const sesion = respuesta.body as Registro;
    expect(sesion).toMatchObject({ id: sesionId, requestingHelp: true });
    expect(sesion).not.toHaveProperty('users');
    expect(sesion).not.toHaveProperty('orders');
    expect((await leerSesion(base, sesionId)).requestingHelp).toBe(1);

    // T05 del mozo trae esa sesión con requestingHelp en true.
    const [mesa] = await mesasActivas(jwtVigente(r.mozo, 'waiter'), r.id);
    expect({ sesion: mesa.activeSession.id, requestingHelp: mesa.activeSession.requestingHelp }).toEqual({
      sesion: sesionId,
      requestingHelp: true,
    });

    exigirOpenApi({ ruta: RUTA_OPENAPI.pedirAyuda, metodo: 'put', codigo: 200 }, respuesta.body);
  });
});

describe('request-help · rechazos', () => {
  let conexion: Conexion | undefined;
  let sembrado: Sembrado | undefined;
  let restaurante: RestauranteDePrueba | undefined;
  const invitados = new Invitados();

  beforeAll(async () => {
    conexion = await abrirConexion();
    sembrado = new Sembrado(conexion);
    restaurante = await sembrarRestaurante(sembrado, 'Ayuda Rechazos', { mesas: [1, 2], precios: [] });
  });

  afterAll(async () => {
    if (conexion && restaurante) {
      await borrarLoQueCreoLaReplica(conexion, { restaurantes: [restaurante.id], emailsDeInvitados: invitados.emails });
    }
    await sembrado?.deshacer();
    await conexion?.end();
  });

  test('request-help · `request-help` rechaza a quien no está en la sesión, una sesión cerrada o inexistente', async () => {
    const base = conexion as Conexion;
    const r = restaurante as RestauranteDePrueba;
    // La mesa 1, abierta, con un invitado unido.
    const unido = await invitados.entrar();
    const sesionAbierta = Number((await unirseOk(r.id, 1, unido.userId)).id);
    // Otro invitado que no se unió a ninguna mesa.
    const deAfuera = await invitados.entrar();
    // La mesa 2, con su invitado y la sesión cerrada.
    const deLaCerrada = await invitados.entrar();
    const sesionCerrada = Number((await unirseOk(r.id, 2, deLaCerrada.userId)).id);
    await cerrarEnLaBase(base, sesionCerrada, r.mesas[2]);
    const inexistente = await idInexistente(base, 'table_session');
    const foto = async (): Promise<number[]> => [
      (await leerSesion(base, sesionAbierta)).requestingHelp,
      (await leerSesion(base, sesionCerrada)).requestingHelp,
    ];
    expect(await foto()).toEqual([0, 0]);

    const respuestas = [
      await pedirAyuda(deAfuera.jwt, sesionAbierta),
      await pedirAyuda(jwtVigente(r.mozo, 'waiter'), sesionAbierta),
      await pedirAyuda(deLaCerrada.jwt, sesionCerrada),
      await pedirAyuda(unido.jwt, inexistente),
    ];

    expect(respuestas.map((respuesta) => respuesta.status)).toEqual([403, 403, 409, 404]);
    // requestingHelp no cambia en ninguna sesión.
    expect(await foto()).toEqual([0, 0]);
  });
});
