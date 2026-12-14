// Change tk-15-confirmar-o-eliminar · spec simulador-comensales · requirement "HU-07.h2 · La confirmación desde otra
// tablet (en parte)". Scenarios, en este orden y sobre un mismo archivo de registro, en la mesa 8 del restaurante 1 (el
// segundo parte de lo que dejó el primero, como dice su "Dado"):
//   - "HU-07.h2 (en parte) · el segundo mozo confirma una solicitud, lo pagado sube en su `noTipAmount` y la solicitud
//     deja de estar en T06";
//   - "La confirmación desde otra tablet no adivina la solicitud ni confirma una sin comensal".
// El simulador se corre por su línea de comandos y el efecto se comprueba con T05 y T06 (y T07, fuera del scenario) con
// el JWT del primer mozo del restaurante 1 (`userId` 1). A `confirmar-otra-tablet` se le pasa el JWT del segundo mozo
// (`userId` 2) en JWT_OTRA_TABLET, solo para esa corrida (DP-132). Todos los JWT los firma la prueba (DP-15).
// Este archivo corre después de pagos.test.ts (apoyo/orden-de-archivos.js), que deja la mesa 8 libre (DP-164). Si la
// mesa 8 está ocupada (por ejemplo, si el archivo corre después de otra cosa), se cierra primero con
// `cerrar-otra-tablet`. Después se ocupa con ESC-1, se le cargan pedidos con ESC-2 (el total tiene que alcanzar para
// el monto: T12 rechaza un `noTipAmount` mayor que el total, DP-138) y se pide el cobro con ESC-5.
// La solicitud "de otra mesa" se pide con ESC-5 en la mesa 7 (ocupada después de restaurante-2.test.ts; si el archivo
// corre solo, ESC-5 la abre) y al final se elimina como otra tablet, con un registro aparte (limpieza, fuera del
// scenario).
// Los casos de código 2 se corren contra un servidor de la prueba que anota lo que recibe (apoyo/servidor.ts), para ver
// que no sale ninguna petición; con un control positivo: la misma acción con argumentos válidos sí manda peticiones.
// Las solicitudes se comparan por sus ids y por `tableNumber`, no por la cantidad total del restaurante: en el perfil de
// pruebas REDIS_EXPIRATION_TIME es corto y las solicitudes de otros archivos pueden vencer en el medio.
// Decisiones: DP-132 (el segundo mozo), DP-138 (tope de T12), DP-156 (C11), DP-162 (elegir la solicitud sin adivinar),
// DP-164 (la mesa 8), DP-186 (comensal identificado), DP-207 (cuerpo de T12), DP-213 (`confirmar-otra-tablet`).
import { rmSync } from 'node:fs';
import path from 'node:path';
import { jwtDelMozo1, jwtDelMozo2 } from './apoyo/jwt';
import { idsDeLaMesa, solicitudesOk } from './apoyo/pagos';
import { mesaNumero, mesasOcupadas, pagosDeSesion, RESTAURANTE_1 } from './apoyo/replica';
import type { Registro } from './apoyo/replica';
import { directorioTemporal, leerLineasConMozo, lineasDeTexto } from './apoyo/registro';
import type { LineaConMozo } from './apoyo/registro';
import { exigirCodigo, salidaJson } from './apoyo/salida';
import type { SalidaDeEscenario } from './apoyo/salida';
import { levantarServidorQueAnota } from './apoyo/servidor';
import { correrSimulador } from './apoyo/simulador';
import type { ResultadoDeCorrida } from './apoyo/simulador';

const MESA = 8;
/** La mesa de la solicitud que `confirmar-otra-tablet --mesa 8 --solicitud` tiene que rechazar sin mandar T12. */
const OTRA_MESA = 7;
const ESCENARIO = 'confirmar-otra-tablet';
/** El valor de `peticion` de T12 en el registro. */
const PETICION_PAGAR = 'POST /table-sessions/:id/pay';
const EMAIL = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/;
/** El uuid del restaurante 2 (DP-71), solo como valor de `--restaurante`, que `confirmar-otra-tablet` no acepta. */
const UUID_RESTAURANTE_2 = '22222222-2222-4222-8222-222222222222';

/** Salida de `confirmar-otra-tablet` (DP-213): `amountPaid` es el que devolvió T12. */
interface SalidaDeConfirmacion {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number;
  requestId: string;
  amountPaid: string;
}

describe('TK-15 · La confirmación desde otra tablet en la mesa 8 del restaurante 1', () => {
  const directorio = directorioTemporal('registro-confirmar-otra-tablet');
  const registro = path.join(directorio, 'turno.jsonl');
  /** Registro de la preparación y de la limpieza, aparte del de los scenarios. */
  const registroAparte = path.join(directorio, 'aparte.jsonl');
  /** Lo que el primer scenario deja para el segundo. */
  const mesa8 = { sesionId: 0 };

  /** Corre el simulador con el registro de este archivo y devuelve el resultado y las líneas que agregó. */
  async function correr(
    argumentos: string[],
    entorno: Record<string, string | undefined> = {},
  ): Promise<{ resultado: ResultadoDeCorrida; lineas: LineaConMozo[]; crudas: string[] }> {
    const desde = lineasDeTexto(registro).length;
    const resultado = await correrSimulador([...argumentos, '--registro', registro], entorno);
    const crudas = lineasDeTexto(registro).slice(desde);
    return { resultado, lineas: leerLineasConMozo(crudas), crudas };
  }

  /** `confirmar-otra-tablet` como el segundo mozo del restaurante 1, con su JWT en JWT_OTRA_TABLET. */
  function confirmarComoOtraTablet(
    argumentos: string[],
  ): Promise<{ resultado: ResultadoDeCorrida; lineas: LineaConMozo[]; crudas: string[] }> {
    return correr([ESCENARIO, ...argumentos], { JWT_OTRA_TABLET: jwtDelMozo2() });
  }

  async function numerosOcupados(): Promise<number[]> {
    return (await mesasOcupadas(jwtDelMozo1())).map((mesa) => Number(mesa.number));
  }

  async function sesionDeLaMesa(numero: number): Promise<Registro> {
    return mesaNumero(await mesasOcupadas(jwtDelMozo1()), numero).activeSession as Registro;
  }

  /** Las líneas de T12 entre las que agregó una corrida. */
  function lineasDePagar(lineas: LineaConMozo[]): LineaConMozo[] {
    return lineas.filter(({ peticion }) => peticion === PETICION_PAGAR);
  }

  afterAll(() => {
    rmSync(directorio, { recursive: true, force: true });
  });

  test('HU-07.h2 (en parte) · el segundo mozo confirma una solicitud, lo pagado sube en su `noTipAmount` y la solicitud deja de estar en T06', async () => {
    // Preparación: la mesa 8 libre (la deja así pagos.test.ts; si no, se cierra como otra tablet, registro aparte).
    if ((await numerosOcupados()).includes(MESA)) {
      const cierre = await correrSimulador(['cerrar-otra-tablet', '--mesa', String(MESA), '--registro', registroAparte], {
        JWT_OTRA_TABLET: jwtDelMozo2(),
      });
      exigirCodigo('cerrar-otra-tablet --mesa 8 (preparación)', cierre, 0);
    }
    expect(await numerosOcupados()).not.toContain(MESA);

    // Dado: la mesa 8 ocupada con ESC-1, con pedidos de ESC-2 y una solicitud de ESC-5 (100 más 10 de propina, POS).
    const esc1 = await correr(['esc-1', '--mesa', String(MESA)]);
    exigirCodigo('esc-1 --mesa 8', esc1.resultado, 0);
    const esc2 = await correr(['esc-2', '--mesa', String(MESA)]);
    exigirCodigo('esc-2 --mesa 8', esc2.resultado, 0);
    const esc5 = await correr(['esc-5', '--mesa', String(MESA), '--monto', '100', '--propina', '10', '--metodo', 'POS']);
    exigirCodigo('esc-5 --mesa 8 --monto 100 --propina 10 --metodo POS', esc5.resultado, 0);
    const pedida = salidaJson<SalidaDeEscenario>(esc5.resultado);
    const requestId = String(pedida.requestId);
    expect(typeof pedida.requestId).toBe('string');

    const antes = await sesionDeLaMesa(MESA);
    const sesionId = Number(antes.id);
    mesa8.sesionId = sesionId;
    expect(pedida.tableSessionId).toBe(sesionId);
    // El total alcanza para el monto (DP-138).
    expect(Number(antes.total)).toBeGreaterThanOrEqual(100);
    // T06 trae esa solicitud, y es la única de la mesa 8.
    const t06Antes = await solicitudesOk(jwtDelMozo1());
    expect(idsDeLaMesa(t06Antes, MESA)).toEqual([requestId]);
    const solicitud = t06Antes.find((candidata) => candidata.id === requestId) as Registro;
    expect(solicitud).toMatchObject({ tableSessionId: sesionId, amount: 110, noTipAmount: 100, method: 'POS' });
    const pagosAntes = await pagosDeSesion(sesionId, jwtDelMozo1());
    expect(pagosAntes.estado).toBe(200);
    const idsDePagosAntes = (pagosAntes.cuerpo as Registro[]).map((pago) => pago.id);

    const confirmacion = await confirmarComoOtraTablet(['--mesa', String(MESA)]);

    // Código 0, y su línea de stdout trae el requestId, el restaurante 1, el tableSessionId de la mesa y el amountPaid
    // de T12.
    exigirCodigo('confirmar-otra-tablet --mesa 8', confirmacion.resultado, 0);
    const despues = await sesionDeLaMesa(MESA);
    expect(salidaJson<SalidaDeConfirmacion>(confirmacion.resultado)).toEqual({
      escenario: ESCENARIO,
      restaurantId: RESTAURANTE_1,
      mesa: MESA,
      tableSessionId: sesionId,
      requestId,
      amountPaid: despues.amountPaid,
    });

    // T05 del primer mozo trae lo pagado de la mesa 100 más alto que antes, y T06 ya no trae la solicitud.
    expect({ sesion: Number(despues.id), amountPaid: despues.amountPaid }).toEqual({
      sesion: sesionId,
      amountPaid: (Number(antes.amountPaid) + 100).toFixed(2),
    });
    expect((await solicitudesOk(jwtDelMozo1())).map((candidata) => candidata.id)).not.toContain(requestId);

    // La línea de POST /table-sessions/:id/pay tiene comensal null, mozo con userId 2, el requestId y el
    // tableSessionId, y ningún JWT, Authorization ni email.
    const pagar = confirmacion.lineas
      .map((linea, indice) => ({ linea, crudo: confirmacion.crudas[indice] }))
      .filter(({ linea }) => linea.peticion === PETICION_PAGAR);
    expect(pagar.map(({ linea }) => linea)).toEqual([
      expect.objectContaining({ comensal: null, mozo: { userId: 2 }, requestId, tableSessionId: sesionId }),
    ]);
    const [{ crudo }] = pagar;
    expect({
      conJwt: /eyJ/.test(crudo),
      conAuthorization: /authorization/i.test(crudo),
      conEmail: EMAIL.test(crudo),
    }).toEqual({ conJwt: false, conAuthorization: false, conEmail: false });

    // Fuera del scenario: el cuerpo de T12 llevó el método, el comensal y prepaid de la solicitud (D3): T07 trae un solo
    // pago nuevo, con esos datos.
    const pagosDespues = await pagosDeSesion(sesionId, jwtDelMozo1());
    expect(pagosDespues.estado).toBe(200);
    const nuevos = (pagosDespues.cuerpo as Registro[]).filter((pago) => !idsDePagosAntes.includes(pago.id));
    expect(nuevos).toEqual([
      expect.objectContaining({ method: 'POS', prepaid: false, userId: solicitud.userId, sessionId: sesionId }),
    ]);
  });

  test('La confirmación desde otra tablet no adivina la solicitud ni confirma una sin comensal', async () => {
    // Dado: la mesa del scenario anterior, ocupada y sin solicitudes.
    expect(mesa8.sesionId).toBeGreaterThan(0);
    const dado = await sesionDeLaMesa(MESA);
    expect(Number(dado.id)).toBe(mesa8.sesionId);
    const pagado = dado.amountPaid;
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), MESA)).toEqual([]);

    /** Lo pagado de la mesa 8 en T05 no cambió. */
    async function exigirPagadoIgual(caso: string): Promise<void> {
      const sesion = await sesionDeLaMesa(MESA);
      expect({ caso, sesion: Number(sesion.id), amountPaid: sesion.amountPaid }).toEqual({
        caso,
        sesion: mesa8.sesionId,
        amountPaid: pagado,
      });
    }

    // 1 · Sin solicitudes en la mesa: código 1, un mensaje que dice que la mesa 8 no tiene solicitudes, sin T12.
    const sinSolicitudes = await confirmarComoOtraTablet(['--mesa', String(MESA)]);
    exigirCodigo('confirmar-otra-tablet sin solicitudes', sinSolicitudes.resultado, 1);
    expect({
      nombraLaMesa: /\b8\b/.test(sinSolicitudes.resultado.stderr),
      diceQueNoTiene: /no tiene solicitudes|ninguna solicitud|sin solicitudes|\b0 solicitudes/i.test(
        sinSolicitudes.resultado.stderr,
      ),
    }).toEqual({ nombraLaMesa: true, diceQueNoTiene: true });
    expect(lineasDePagar(sinSolicitudes.lineas)).toEqual([]);
    await exigirPagadoIgual('sin solicitudes');

    // 2 · Con dos solicitudes de ESC-5: código 1, un mensaje que dice cuántas hay, con sus ids, sin T12.
    const pendientes: string[] = [];
    for (const vuelta of [1, 2]) {
      const esc5 = await correr(['esc-5', '--mesa', String(MESA), '--monto', '100']);
      exigirCodigo(`esc-5 --mesa 8, vuelta ${vuelta}`, esc5.resultado, 0);
      pendientes.push(String(salidaJson<SalidaDeEscenario>(esc5.resultado).requestId));
    }
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), MESA)).toEqual([...pendientes].sort());
    const entreDos = await confirmarComoOtraTablet(['--mesa', String(MESA)]);
    exigirCodigo('confirmar-otra-tablet entre dos', entreDos.resultado, 1);
    expect({
      diceLaCantidad: /\b2\b/.test(entreDos.resultado.stderr),
      nombraLosIds: pendientes.every((id) => entreDos.resultado.stderr.includes(id)),
    }).toEqual({ diceLaCantidad: true, nombraLosIds: true });
    expect(lineasDePagar(entreDos.lineas)).toEqual([]);
    await exigirPagadoIgual('entre dos');
    // Fuera del scenario: T06 sigue trayendo las dos.
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), MESA)).toEqual([...pendientes].sort());

    // 3 · Con --solicitud de una solicitud de la mesa 7: código 1, un mensaje que dice de qué mesa es, sin T12.
    const esc5Mesa7 = await correr(['esc-5', '--mesa', String(OTRA_MESA), '--monto', '100']);
    exigirCodigo('esc-5 --mesa 7 --monto 100', esc5Mesa7.resultado, 0);
    const deLaMesa7 = String(salidaJson<SalidaDeEscenario>(esc5Mesa7.resultado).requestId);
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), OTRA_MESA)).toContain(deLaMesa7);
    const deOtraMesa = await confirmarComoOtraTablet(['--mesa', String(MESA), '--solicitud', deLaMesa7]);
    exigirCodigo('confirmar-otra-tablet --mesa 8 con una solicitud de la mesa 7', deOtraMesa.resultado, 1);
    // Los números se buscan como palabra suelta: ningún tramo de un uuid tiene un solo carácter.
    expect({
      nombraLaMesa7: /\b7\b/.test(deOtraMesa.resultado.stderr),
      nombraLaMesa8: /\b8\b/.test(deOtraMesa.resultado.stderr),
    }).toEqual({ nombraLaMesa7: true, nombraLaMesa8: true });
    expect(lineasDePagar(deOtraMesa.lineas)).toEqual([]);
    await exigirPagadoIgual('de otra mesa');
    // Fuera del scenario: T06 sigue trayendo esa solicitud de la mesa 7.
    expect(idsDeLaMesa(await solicitudesOk(jwtDelMozo1()), OTRA_MESA)).toContain(deLaMesa7);

    // 4 · Con --solicitud de una solicitud de ESC-6 (userId "guest") de la mesa 8: código 1, un mensaje que dice que no
    // identifica al comensal, sin T12 (C11 escribiría lo pagado, DP-156).
    const esc6 = await correr(['esc-6', '--mesa', String(MESA), '--monto', '100']);
    exigirCodigo('esc-6 --mesa 8 --monto 100', esc6.resultado, 0);
    const deInvitado = String(salidaJson<SalidaDeEscenario>(esc6.resultado).requestId);
    expect(
      (await solicitudesOk(jwtDelMozo1()))
        .filter((candidata) => candidata.id === deInvitado)
        .map((candidata) => ({ tableNumber: candidata.tableNumber, userId: candidata.userId })),
    ).toEqual([{ tableNumber: MESA, userId: 'guest' }]);
    const sinComensal = await confirmarComoOtraTablet(['--mesa', String(MESA), '--solicitud', deInvitado]);
    exigirCodigo('confirmar-otra-tablet --solicitud de ESC-6', sinComensal.resultado, 1);
    expect({
      nombraAlComensal: /comensal/i.test(sinComensal.resultado.stderr),
      diceQueNoEstaIdentificado: /identific/i.test(sinComensal.resultado.stderr),
    }).toEqual({ nombraAlComensal: true, diceQueNoEstaIdentificado: true });
    expect(lineasDePagar(sinComensal.lineas)).toEqual([]);
    await exigirPagadoIgual('sin comensal');

    // 5 · Sin --mesa, o con --restaurante: código 2, sin mandar ninguna petición. El simulador llega por REPLICA_URL a
    // un servidor de la prueba que anota lo que recibe.
    const servidor = await levantarServidorQueAnota();
    const registroDeArgumentos = path.join(directorio, 'argumentos.jsonl');
    try {
      const entorno = { REPLICA_URL: servidor.url, JWT_OTRA_TABLET: jwtDelMozo2() };
      const invalidos: Array<{ caso: string; argumentos: string[] }> = [
        { caso: 'sin --mesa', argumentos: [ESCENARIO, '--solicitud', '3f0c'] },
        { caso: 'con --restaurante', argumentos: [ESCENARIO, '--mesa', String(MESA), '--restaurante', UUID_RESTAURANTE_2] },
      ];
      const codigos = [];
      for (const { caso, argumentos } of invalidos) {
        const corrida = await correrSimulador([...argumentos, '--registro', registroDeArgumentos], entorno);
        codigos.push({ caso, codigo: corrida.codigo });
      }
      expect(codigos).toEqual(invalidos.map(({ caso }) => ({ caso, codigo: 2 })));
      expect(servidor.recibidas).toEqual([]);
      expect(lineasDeTexto(registroDeArgumentos)).toEqual([]);

      // Control positivo (fuera del scenario): con argumentos válidos, la misma acción pasa el análisis y manda
      // peticiones (el servidor contesta 503, así que termina con 1, no con 2).
      const valida = await correrSimulador(
        [ESCENARIO, '--mesa', String(MESA), '--solicitud', '3f0c', '--registro', registroDeArgumentos],
        entorno,
      );
      expect({ codigo: valida.codigo, mandoPeticiones: servidor.recibidas.length > 0 }).toEqual({
        codigo: 1,
        mandoPeticiones: true,
      });
    } finally {
      await servidor.cerrar();
    }

    // Limpieza (fuera del scenario): se elimina la solicitud de la mesa 7, como otra tablet y con un registro aparte,
    // para dejar la mesa 7 como estaba.
    const limpieza = await correrSimulador(
      ['eliminar-otra-tablet', '--mesa', String(OTRA_MESA), '--solicitud', deLaMesa7, '--registro', registroAparte],
      { JWT_OTRA_TABLET: jwtDelMozo2() },
    );
    exigirCodigo('eliminar-otra-tablet --mesa 7 (limpieza)', limpieza, 0);
  });
});
