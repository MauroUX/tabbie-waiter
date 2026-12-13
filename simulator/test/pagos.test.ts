// Change tk-13-simulador-pagos · spec simulador-comensales.
// Scenarios, en este orden y sobre un mismo archivo de registro, todos en la mesa 8 del restaurante 1 (cada uno parte de
// lo que dejó el anterior):
//   - "HU-06.h4 (en parte) · el segundo mozo cierra una mesa con una solicitud pendiente, y T05 y T06 dejan de traerlas";
//   - "HU-06.h7 (en parte) · ESC-6 deja una solicitud con `userId: \"guest\"` que T06 trae";
//   - "HU-07.h5 (en parte) · la solicitud de ESC-6 llega por T17 y T06 con `userId: \"guest\"`, y lo pagado no cambia";
//   - "HU-06.h3 (en parte) · el segundo mozo elimina una solicitud y el primero recibe el evento y deja de verla en T06";
//   - "Sin `--solicitud`, la eliminación no adivina entre varias solicitudes, y el cierre no cierra una mesa libre"
//     (requirement "La eliminación y el cierre desde otra tablet eligen su objetivo sin adivinar");
//   y, sobre el registro que dejaron los anteriores:
//   - "Las líneas de la eliminación y del cierre desde otra tablet dicen quién actuó y sobre qué, sin JWT" (requirement
//     "El registro del turno").
// El simulador se corre por su línea de comandos y el efecto se comprueba con T05, T06 y /sse/waiters, con el JWT del
// primer mozo del restaurante 1 (`userId` 1). A `eliminar-otra-tablet` y `cerrar-otra-tablet` se les pasa el JWT del
// segundo mozo (`userId` 2) en JWT_OTRA_TABLET, solo para esa corrida (DP-132). Todos los JWT los firma la prueba (DP-15).
// Este archivo corre después de restaurante-2.test.ts (apoyo/orden-de-archivos.js, DP-164): para entonces las ocho
// mesas del restaurante 1 están ocupadas, y HU-06.h4 empieza con `esc-5 --mesa 8 --monto 100`, que se suma a la sesión
// activa de la mesa 8 (o la abre, si el archivo corre solo), y la cierra con `cerrar-otra-tablet`.
// "Sin `--solicitud`…" suma una solicitud de la mesa 7 (esc-5, que se suma a su sesión) para comprobar que la
// eliminación con `--mesa 8` la rechaza; al final la elimina como otra tablet, con un registro aparte, para dejar la
// mesa 7 como estaba (limpieza, fuera del scenario).
// Las solicitudes se comparan por sus ids y por `tableNumber` 8, no por la cantidad total del restaurante: en el perfil
// de pruebas REDIS_EXPIRATION_TIME es corto y las solicitudes de otros archivos pueden vencer en el medio.
// Decisiones: DP-129 (T14 borra las solicitudes de la sesión), DP-132 (el segundo mozo), DP-159 y DP-160 (T13 y su
// evento), DP-161 (ESC-6), DP-162 (eliminar y cerrar desde otra tablet: objetivo, salida, errores y registro), DP-164.
import { randomUUID } from 'node:crypto';
import { rmSync } from 'node:fs';
import path from 'node:path';
import { jwtDelMozo1, jwtDelMozo2 } from './apoyo/jwt';
import { idsDeLaMesa, PETICION_TK13, solicitudesOk } from './apoyo/pagos';
import type { SalidaDeCierre, SalidaDeEliminacion } from './apoyo/pagos';
import { mesaNumero, mesasOcupadas, RESTAURANTE_1 } from './apoyo/replica';
import type { Registro } from './apoyo/replica';
import {
  directorioTemporal,
  HORA_ISO_UTC_CON_MS,
  leerLineasConMozo,
  lineasDeTexto,
  PETICION,
} from './apoyo/registro';
import type { LineaConMozo } from './apoyo/registro';
import { exigirCodigo, salidaJson } from './apoyo/salida';
import type { SalidaDeEscenario } from './apoyo/salida';
import { correrSimulador } from './apoyo/simulador';
import type { ResultadoDeCorrida } from './apoyo/simulador';
import { datosJson, StreamDeEventos } from './apoyo/stream';

const MESA = 8;
/** La mesa de la solicitud que `eliminar-otra-tablet --mesa 8 --solicitud` tiene que rechazar sin mandar T13. */
const OTRA_MESA = 7;
const EMAIL = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/;
const RESULTADOS = ['ok', 'rechazada', 'sin respuesta'];
const ESCENARIOS_DEL_MOZO = ['eliminar-otra-tablet', 'cerrar-otra-tablet'];
const T17 = 'in-person-payment-request';
const SOLICITUD_ELIMINADA = 'in-person-payment-request-deleted';

describe('TK-13 · ESC-6, la eliminación y el cierre desde otra tablet en la mesa 8 del restaurante 1', () => {
  const directorio = directorioTemporal('registro-pagos');
  const registro = path.join(directorio, 'turno.jsonl');
  /** Registro de la limpieza de la mesa 7, aparte del de este archivo. */
  const registroDeLimpieza = path.join(directorio, 'limpieza.jsonl');
  /** Lo que cada scenario deja para el siguiente. */
  const mesa8 = { sesionId: 0, primera: '', segunda: '' };
  const streams: StreamDeEventos[] = [];

  /** Corre el simulador con el registro de este archivo y devuelve el resultado y las líneas que agregó. */
  async function correr(
    argumentos: string[],
    entorno: Record<string, string | undefined> = {},
  ): Promise<{ resultado: ResultadoDeCorrida; lineas: LineaConMozo[] }> {
    const desde = lineasDeTexto(registro).length;
    const resultado = await correrSimulador([...argumentos, '--registro', registro], entorno);
    return { resultado, lineas: leerLineasConMozo(lineasDeTexto(registro).slice(desde)) };
  }

  /** Una acción del segundo mozo del restaurante 1, con su JWT en JWT_OTRA_TABLET. */
  function comoOtraTablet(argumentos: string[]): Promise<{ resultado: ResultadoDeCorrida; lineas: LineaConMozo[] }> {
    return correr(argumentos, { JWT_OTRA_TABLET: jwtDelMozo2() });
  }

  async function numerosOcupados(): Promise<number[]> {
    return (await mesasOcupadas(jwtDelMozo1())).map((mesa) => Number(mesa.number));
  }

  async function sesionDeLaMesa8(): Promise<Registro> {
    return mesaNumero(await mesasOcupadas(jwtDelMozo1()), MESA).activeSession as Registro;
  }

  async function abrirStream(): Promise<StreamDeEventos> {
    const stream = await StreamDeEventos.abrir(jwtDelMozo1());
    streams.push(stream);
    return stream;
  }

  afterAll(() => {
    streams.forEach((stream) => stream.cerrar());
    rmSync(directorio, { recursive: true, force: true });
  });

  test('HU-06.h4 (en parte) · el segundo mozo cierra una mesa con una solicitud pendiente, y T05 y T06 dejan de traerlas', async () => {
    // Dado: esc-5 deja una solicitud pendiente en la sesión activa de la mesa 8.
    const esc5 = await correr(['esc-5', '--mesa', String(MESA), '--monto', '100']);
    exigirCodigo('esc-5 --mesa 8 --monto 100', esc5.resultado, 0);
    const pendiente = salidaJson<SalidaDeEscenario>(esc5.resultado);
    expect(typeof pendiente.requestId).toBe('string');
    const sesionId = Number((await sesionDeLaMesa8()).id);
    expect(pendiente.tableSessionId).toBe(sesionId);
    expect((await solicitudesOk(jwtDelMozo1())).map((solicitud) => solicitud.id)).toContain(pendiente.requestId);

    const cierre = await comoOtraTablet(['cerrar-otra-tablet', '--mesa', String(MESA)]);

    // Código 0, y su línea de stdout trae el tableSessionId cerrado y su closedAt.
    exigirCodigo('cerrar-otra-tablet --mesa 8', cierre.resultado, 0);
    expect(salidaJson<SalidaDeCierre>(cierre.resultado)).toEqual({
      escenario: 'cerrar-otra-tablet',
      restaurantId: RESTAURANTE_1,
      mesa: MESA,
      tableSessionId: sesionId,
      closedAt: expect.stringMatching(HORA_ISO_UTC_CON_MS),
    });
    // T05 del primer mozo ya no trae la mesa 8, y T06 ya no trae la solicitud ni ninguna de esa sesión (C9, DP-129).
    expect(await numerosOcupados()).not.toContain(MESA);
    const t06 = await solicitudesOk(jwtDelMozo1());
    expect(t06.map((solicitud) => solicitud.id)).not.toContain(pendiente.requestId);
    expect(t06.filter((solicitud) => Number(solicitud.tableSessionId) === sesionId)).toEqual([]);
  });

  test('HU-06.h7 (en parte) · ESC-6 deja una solicitud con `userId: "guest"` que T06 trae', async () => {
    // Dado: la mesa 8 libre, después de HU-06.h4.
    expect(await numerosOcupados()).not.toContain(MESA);

    const esc6 = await correr(['esc-6', '--mesa', String(MESA), '--monto', '1000', '--propina', '100', '--metodo', 'Cash']);

    // Código 0, y su línea de stdout trae el requestId y el tableSessionId de la mesa.
    exigirCodigo('esc-6 --mesa 8 --monto 1000 --propina 100 --metodo Cash', esc6.resultado, 0);
    const salida = salidaJson<SalidaDeEscenario>(esc6.resultado);
    expect(salida).toMatchObject({ escenario: 'esc-6', restaurantId: RESTAURANTE_1, mesa: MESA });
    expect(typeof salida.requestId).toBe('string');
    const sesionId = Number((await sesionDeLaMesa8()).id);
    expect(salida.tableSessionId).toBe(sesionId);
    mesa8.sesionId = sesionId;
    mesa8.primera = String(salida.requestId);

    // T06 trae esa solicitud con userId "guest", la mesa 8, ese tableSessionId, 1100, 1000 y Cash (DP-161).
    const t06 = await solicitudesOk(jwtDelMozo1());
    expect(t06.filter((solicitud) => solicitud.id === mesa8.primera)).toEqual([
      expect.objectContaining({
        id: mesa8.primera,
        userId: 'guest',
        restaurantId: RESTAURANTE_1,
        tableNumber: MESA,
        tableSessionId: sesionId,
        amount: 1100,
        noTipAmount: 1000,
        method: 'Cash',
      }),
    ]);

    // El registro tiene las líneas de /auth/guest, /join y POST /payments/in-person-request de esc-6, con la mesa, el
    // comensal y la hora.
    expect(esc6.lineas.map(({ peticion }) => peticion)).toEqual([PETICION.invitado, PETICION.unirse, PETICION.pedirCobro]);
    for (const linea of esc6.lineas) {
      expect({
        peticion: linea.peticion,
        escenario: linea.escenario,
        mesa: linea.mesa,
        conGuestId: typeof linea.comensal?.guestId === 'string',
        hora: HORA_ISO_UTC_CON_MS.test(linea.hora),
      }).toEqual({ peticion: linea.peticion, escenario: 'esc-6', mesa: MESA, conGuestId: true, hora: true });
    }
  });

  test('HU-07.h5 (en parte) · la solicitud de ESC-6 llega por T17 y T06 con `userId: "guest"`, y lo pagado no cambia', async () => {
    // Dado: la mesa 8 ocupada por HU-06.h7, con su amountPaid, y /sse/waiters abierto con el JWT del primer mozo.
    expect(mesa8.sesionId).toBeGreaterThan(0);
    const antes = await sesionDeLaMesa8();
    expect(Number(antes.id)).toBe(mesa8.sesionId);
    const stream = await abrirStream();

    const esc6 = await correr(['esc-6', '--mesa', String(MESA), '--monto', '200']);

    // Código 0, y el stream recibe in-person-payment-request con data.userId "guest" y el requestId de la corrida.
    exigirCodigo('esc-6 --mesa 8 --monto 200', esc6.resultado, 0);
    const salida = salidaJson<SalidaDeEscenario>(esc6.resultado);
    expect(typeof salida.requestId).toBe('string');
    expect(salida.tableSessionId).toBe(mesa8.sesionId);
    mesa8.segunda = String(salida.requestId);
    const evento = await stream.esperar(
      (candidato) => candidato.tipo === T17 && (datosJson(candidato) as Registro | undefined)?.id === mesa8.segunda,
    );
    expect((datosJson(evento) as Registro).userId).toBe('guest');

    // T06 trae las dos solicitudes de ESC-6, cada una con userId "guest", y T05 trae la mesa 8 con el mismo amountPaid.
    const deEsc6 = (await solicitudesOk(jwtDelMozo1())).filter((solicitud) =>
      [mesa8.primera, mesa8.segunda].includes(String(solicitud.id)),
    );
    expect(deEsc6.map((solicitud) => [String(solicitud.id), solicitud.userId]).sort()).toEqual(
      [
        [mesa8.primera, 'guest'],
        [mesa8.segunda, 'guest'],
      ].sort(),
    );
    const despues = await sesionDeLaMesa8();
    expect({ sesion: Number(despues.id), amountPaid: despues.amountPaid }).toEqual({
      sesion: mesa8.sesionId,
      amountPaid: antes.amountPaid,
    });
  });

  test('HU-06.h3 (en parte) · el segundo mozo elimina una solicitud y el primero recibe el evento y deja de verla en T06', async () => {
    // Dado: la mesa 8 con las dos solicitudes de ESC-6, y /sse/waiters abierto con el JWT del primer mozo.
    expect([mesa8.primera, mesa8.segunda].every((id) => id !== '')).toBe(true);
    const antes = await solicitudesOk(jwtDelMozo1());
    expect(idsDeLaMesa(antes, MESA)).toEqual([mesa8.primera, mesa8.segunda].sort());
    const stream = await abrirStream();

    const conSolicitud = await comoOtraTablet([
      'eliminar-otra-tablet',
      '--mesa',
      String(MESA),
      '--solicitud',
      mesa8.primera,
    ]);

    // Código 0, y su línea de stdout trae ese requestId, el restaurante 1 y el tableSessionId de la mesa 8, leído de T06
    // (DP-162: con --solicitud también lee T06 antes de mandar T13).
    exigirCodigo('eliminar-otra-tablet --solicitud', conSolicitud.resultado, 0);
    expect(salidaJson<SalidaDeEliminacion>(conSolicitud.resultado)).toEqual({
      escenario: 'eliminar-otra-tablet',
      restaurantId: RESTAURANTE_1,
      mesa: MESA,
      tableSessionId: mesa8.sesionId,
      requestId: mesa8.primera,
    });
    // El stream recibe in-person-payment-request-deleted con data.requestId igual a ese id (C9).
    await stream.esperar(
      (candidato) =>
        candidato.tipo === SOLICITUD_ELIMINADA &&
        (datosJson(candidato) as Registro | undefined)?.requestId === mesa8.primera,
    );
    // T06 trae una solicitud menos de la mesa: ya no trae esa y sigue trayendo la otra.
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), MESA)).toEqual([mesa8.segunda]);

    const sinSolicitud = await comoOtraTablet(['eliminar-otra-tablet', '--mesa', String(MESA)]);

    // Código 0, elimina la que quedaba, y T06 ya no trae ninguna solicitud de la mesa 8.
    exigirCodigo('eliminar-otra-tablet sin --solicitud', sinSolicitud.resultado, 0);
    expect(salidaJson<SalidaDeEliminacion>(sinSolicitud.resultado)).toEqual({
      escenario: 'eliminar-otra-tablet',
      restaurantId: RESTAURANTE_1,
      mesa: MESA,
      tableSessionId: mesa8.sesionId,
      requestId: mesa8.segunda,
    });
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), MESA)).toEqual([]);
  });

  test('Sin `--solicitud`, la eliminación no adivina entre varias solicitudes, y el cierre no cierra una mesa libre', async () => {
    // Dado: la mesa 8 sin solicitudes, después de HU-06.h3, y dos corridas de esc-5.
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), MESA)).toEqual([]);
    const pendientes: string[] = [];
    for (const vuelta of [1, 2]) {
      const esc5 = await correr(['esc-5', '--mesa', String(MESA), '--monto', '100']);
      exigirCodigo(`esc-5 --mesa 8, vuelta ${vuelta}`, esc5.resultado, 0);
      pendientes.push(String(salidaJson<SalidaDeEscenario>(esc5.resultado).requestId));
    }
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), MESA)).toEqual([...pendientes].sort());

    const entreDos = await comoOtraTablet(['eliminar-otra-tablet', '--mesa', String(MESA)]);

    // Código 1, con un mensaje que dice que la mesa 8 tiene 2 solicitudes, con sus ids, y que se elija una con
    // --solicitud; ninguna línea de DELETE, y T06 sigue trayendo las dos.
    exigirCodigo('eliminar-otra-tablet entre dos', entreDos.resultado, 1);
    const { stderr } = entreDos.resultado;
    expect({
      nombraLaMesa: stderr.includes(String(MESA)),
      diceLaCantidad: /\b2\b/.test(stderr),
      nombraLosIds: pendientes.every((id) => stderr.includes(id)),
      pideSolicitud: stderr.includes('--solicitud'),
    }).toEqual({ nombraLaMesa: true, diceLaCantidad: true, nombraLosIds: true, pideSolicitud: true });
    expect(entreDos.lineas.filter(({ peticion }) => peticion === PETICION_TK13.eliminarSolicitud)).toEqual([]);
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), MESA)).toEqual([...pendientes].sort());

    // Un uuid que no existe: no está en T06.
    const inexistente = randomUUID();
    expect((await solicitudesOk(jwtDelMozo1())).map((solicitud) => solicitud.id)).not.toContain(inexistente);
    const noExiste = await comoOtraTablet(['eliminar-otra-tablet', '--mesa', String(MESA), '--solicitud', inexistente]);

    // Código 1, y el registro tiene la línea de DELETE con estado 404 y resultado "rechazada".
    exigirCodigo('eliminar-otra-tablet --solicitud inexistente', noExiste.resultado, 1);
    expect(noExiste.lineas.filter(({ peticion }) => peticion === PETICION_TK13.eliminarSolicitud)).toEqual([
      expect.objectContaining({ escenario: 'eliminar-otra-tablet', requestId: inexistente, estado: 404, resultado: 'rechazada' }),
    ]);

    // Una solicitud de la mesa 7: esc-5 se suma a su sesión (ocupada después de restaurante-2.test.ts).
    const esc5Mesa7 = await correr(['esc-5', '--mesa', String(OTRA_MESA), '--monto', '100']);
    exigirCodigo('esc-5 --mesa 7 --monto 100', esc5Mesa7.resultado, 0);
    const deLaMesa7 = String(salidaJson<SalidaDeEscenario>(esc5Mesa7.resultado).requestId);
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), OTRA_MESA)).toContain(deLaMesa7);
    const deOtraMesa = await comoOtraTablet(['eliminar-otra-tablet', '--mesa', String(MESA), '--solicitud', deLaMesa7]);

    // Código 1, con un mensaje que dice que esa solicitud es de la mesa 7 y no de la 8; ninguna línea de DELETE en el
    // registro, y T06 sigue trayendo esa solicitud de la mesa 7 (DP-162). Los números se buscan como palabra suelta:
    // ningún tramo de un uuid tiene un solo carácter.
    exigirCodigo('eliminar-otra-tablet --mesa 8 con una solicitud de la mesa 7', deOtraMesa.resultado, 1);
    expect({
      nombraLaMesa7: /\b7\b/.test(deOtraMesa.resultado.stderr),
      nombraLaMesa8: /\b8\b/.test(deOtraMesa.resultado.stderr),
    }).toEqual({ nombraLaMesa7: true, nombraLaMesa8: true });
    expect(deOtraMesa.lineas.filter(({ peticion }) => peticion === PETICION_TK13.eliminarSolicitud)).toEqual([]);
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), OTRA_MESA)).toContain(deLaMesa7);

    // Limpieza (fuera del scenario): se elimina esa solicitud de la mesa 7, como otra tablet, para dejar la mesa 7 como
    // estaba. Va a un registro aparte, para que la prueba de las líneas del mozo siga viendo solo las de la mesa 8.
    const limpieza = await correrSimulador(
      ['eliminar-otra-tablet', '--mesa', String(OTRA_MESA), '--solicitud', deLaMesa7, '--registro', registroDeLimpieza],
      { JWT_OTRA_TABLET: jwtDelMozo2() },
    );
    exigirCodigo('eliminar-otra-tablet --mesa 7 (limpieza)', limpieza, 0);
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), OTRA_MESA)).not.toContain(deLaMesa7);

    // Se cierra la mesa 8, y después se corren otra vez la eliminación y el cierre.
    const cierre = await comoOtraTablet(['cerrar-otra-tablet', '--mesa', String(MESA)]);
    const eliminacionSinSolicitudes = await comoOtraTablet(['eliminar-otra-tablet', '--mesa', String(MESA)]);
    const segundoCierre = await comoOtraTablet(['cerrar-otra-tablet', '--mesa', String(MESA)]);

    // El cierre termina con código 0.
    exigirCodigo('cerrar-otra-tablet --mesa 8', cierre.resultado, 0);
    expect(await numerosOcupados()).not.toContain(MESA);
    // La eliminación, con código 1 y un mensaje que dice que la mesa 8 no tiene solicitudes, sin mandar T13.
    exigirCodigo('eliminar-otra-tablet sin solicitudes', eliminacionSinSolicitudes.resultado, 1);
    expect({
      nombraLaMesa: eliminacionSinSolicitudes.resultado.stderr.includes(String(MESA)),
      diceQueNoTiene: /no tiene solicitudes|ninguna solicitud|\b0 solicitudes/i.test(
        eliminacionSinSolicitudes.resultado.stderr,
      ),
    }).toEqual({ nombraLaMesa: true, diceQueNoTiene: true });
    expect(
      eliminacionSinSolicitudes.lineas.filter(({ peticion }) => peticion === PETICION_TK13.eliminarSolicitud),
    ).toEqual([]);
    // El segundo cierre, con código 1 y un mensaje que dice que la mesa 8 no está ocupada, sin mandar T14.
    exigirCodigo('segundo cerrar-otra-tablet', segundoCierre.resultado, 1);
    expect({
      nombraLaMesa: segundoCierre.resultado.stderr.includes(String(MESA)),
      diceQueNoEstaOcupada: /ocupada/i.test(segundoCierre.resultado.stderr),
    }).toEqual({ nombraLaMesa: true, diceQueNoEstaOcupada: true });
    expect(segundoCierre.lineas.filter(({ peticion }) => peticion === PETICION_TK13.cerrarSesion)).toEqual([]);
  });

  test('Las líneas de la eliminación y del cierre desde otra tablet dicen quién actuó y sobre qué, sin JWT', () => {
    // Dado: el registro que dejaron, en este archivo, HU-06.h3, HU-06.h4 y "Sin `--solicitud`…".
    const texto = lineasDeTexto(registro);
    const lineas = leerLineasConMozo(texto);
    const delMozo = lineas
      .map((linea, indice) => ({ linea, crudo: texto[indice] }))
      .filter(({ linea }) => ESCENARIOS_DEL_MOZO.includes(linea.escenario));
    // Control positivo: las dos eliminaciones de HU-06.h3 y los dos cierres (HU-06.h4 y "Sin `--solicitud`…") dejaron
    // su línea de T13 y de T14, ok.
    const ok = (peticion: string): number =>
      delMozo.filter(({ linea }) => linea.peticion === peticion && linea.resultado === 'ok').length;
    expect({ eliminaciones: ok(PETICION_TK13.eliminarSolicitud), cierres: ok(PETICION_TK13.cerrarSesion) }).toEqual({
      eliminaciones: 2,
      cierres: 2,
    });

    const peticionesValidas: string[] = Object.values(PETICION_TK13);
    const problemas: string[] = [];
    for (const { linea, crudo } of delMozo) {
      const donde = `${linea.escenario} · ${linea.peticion}`;
      if (!peticionesValidas.includes(linea.peticion)) {
        problemas.push(`${donde}: peticion inesperada`);
      }
      if (linea.comensal !== null) {
        problemas.push(`${donde}: comensal ${JSON.stringify(linea.comensal)}`);
      }
      if (linea.mozo?.userId !== 2) {
        problemas.push(`${donde}: mozo ${JSON.stringify(linea.mozo)}`);
      }
      if (linea.mesa !== MESA) {
        problemas.push(`${donde}: mesa ${JSON.stringify(linea.mesa)}`);
      }
      if (typeof linea.hora !== 'string' || !HORA_ISO_UTC_CON_MS.test(linea.hora)) {
        problemas.push(`${donde}: hora ${JSON.stringify(linea.hora)}`);
      }
      if (!RESULTADOS.includes(linea.resultado)) {
        problemas.push(`${donde}: resultado ${JSON.stringify(linea.resultado)}`);
      }
      if (
        linea.peticion === PETICION_TK13.eliminarSolicitud &&
        (typeof linea.requestId !== 'string' || linea.requestId === '')
      ) {
        problemas.push(`${donde}: requestId ${JSON.stringify(linea.requestId)}`);
      }
      if (linea.peticion === PETICION_TK13.cerrarSesion && typeof linea.tableSessionId !== 'number') {
        problemas.push(`${donde}: tableSessionId ${JSON.stringify(linea.tableSessionId)}`);
      }
      if (/eyJ/.test(crudo)) {
        problemas.push(`${donde}: tiene un JWT`);
      }
      if (/authorization/i.test(crudo)) {
        problemas.push(`${donde}: tiene un encabezado Authorization`);
      }
      if (EMAIL.test(crudo)) {
        problemas.push(`${donde}: tiene un email`);
      }
    }
    expect(problemas).toEqual([]);
  });
});
