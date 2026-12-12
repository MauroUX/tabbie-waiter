// Change tk-08-simulador-ordenes · spec simulador-comensales.
// Scenarios, en este orden y sobre un mismo archivo de registro (cada uno parte de lo que dejó el anterior en su mesa):
//   mesa 6 del restaurante 1:
//     - "HU-02.c4 (en parte) · ESC-1, ESC-2 y ESC-4 con el mismo invitado, y un cobro de otra tablet que deja $2000
//       pagados";
//     - "ESC-4 sin `--invitado` suma un comensal nuevo que pide ayuda" (requirement "ESC-4 · Pedir ayuda");
//     - "HU-02.h4 (en parte) · `--dejar-saldo 0.01` ya salda la mesa, y `--dejar-saldo 0` cobra el último centavo";
//   mesa 7:
//     - "HU-02.h8 (en parte) · ESC-7 cancela un pedido confirmado y el total baja en su importe";
//     - "Un monto fijo con centavos, y un pedido que no se puede cumplir" (requirement "El cobro de otra tablet deja en
//       T05 lo pagado que se pidió");
//   mesa 8:
//     - "HU-04.h2 (en parte) · ESC-7 cancela uno de tres pedidos justo antes del envío, y T08 rechaza ese y acepta los
//       otros dos";
//     - "ESC-7 sobre un pedido en cocina" (requirement "Una cancelación que la réplica rechaza termina el escenario con
//       un error explícito");
//   y, sobre el registro que dejaron los anteriores:
//     - "Las líneas del mozo dicen quién cobró, sin JWT" (requirement "El registro del turno").
// El simulador se corre por su línea de comandos y el efecto se comprueba con T05, T07 y T08, con el JWT del primer mozo
// del restaurante 1 (`userId` 1). Al cobro de otra tablet se le pasa el JWT del segundo mozo (`userId` 2) en
// JWT_OTRA_TABLET, solo para esa corrida (DP-132). Todos los JWT los firma la prueba (DP-15).
// Productos de los datos iniciales (DP-70): 1 (4500), 6 (1500), 7 (3200) y 8 (3500).
// Decisiones: DP-125 (T08), DP-126 (T09 y su motivo), DP-128 (mesa saldada), DP-133 (--invitado, ESC-7), DP-134 (el
// cobro, su salida y sus errores). Este archivo corre después de escenarios.test.ts (apoyo/orden-de-archivos.js).
import { rmSync } from 'node:fs';
import path from 'node:path';
import request from 'supertest';
import { urlReplica } from './apoyo/entorno';
import { jwtDelMozo1, jwtDelMozo2 } from './apoyo/jwt';
import { mandarACocina, mesaNumero, mesasOcupadas, pagosDeSesion, RESTAURANTE_1 } from './apoyo/replica';
import type { Registro } from './apoyo/replica';
import {
  directorioTemporal,
  HORA_ISO_UTC_CON_MS,
  leerLineasConMozo,
  lineasDeTexto,
  PETICION,
  PETICION_TK08,
} from './apoyo/registro';
import type { LineaConMozo } from './apoyo/registro';
import { exigirCodigo, salidaJson } from './apoyo/salida';
import type { SalidaDeCobro, SalidaDeEscenario } from './apoyo/salida';
import { correrSimulador } from './apoyo/simulador';
import type { ResultadoDeCorrida } from './apoyo/simulador';

const EMAIL = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/;
const RESULTADOS = ['ok', 'rechazada', 'sin respuesta'];
const MOTIVO_DEL_CLIENTE = 'Cancelado por el cliente';

const ordenar = <T>(lista: T[]): T[] => [...lista].sort();

/** El `message` de un error de la réplica como lista de textos no vacíos. */
function mensajesDe(cuerpo: unknown): string[] {
  const mensaje = (cuerpo as Registro | undefined)?.message;
  return (Array.isArray(mensaje) ? mensaje : [mensaje]).filter(
    (parte): parte is string => typeof parte === 'string' && parte !== '',
  );
}

describe('TK-08 · órdenes, ayuda, cancelaciones y cobros de otra tablet en el restaurante 1', () => {
  const directorio = directorioTemporal('registro-ordenes');
  const registro = path.join(directorio, 'turno.jsonl');
  /** Lo que cada scenario deja para el siguiente de su mesa. */
  const mesa6 = { guestId: '', sesionId: 0, comensales: [] as number[] };
  const mesa7 = { guestId: '', orderIds: [] as number[] };
  const mesa8 = { guestId: '', orderIds: [] as number[] };

  /** Corre el simulador con el registro de este archivo y devuelve el resultado y las líneas que agregó. */
  async function correr(
    argumentos: string[],
    entorno: Record<string, string | undefined> = {},
  ): Promise<{ resultado: ResultadoDeCorrida; lineas: LineaConMozo[] }> {
    const desde = lineasDeTexto(registro).length;
    const resultado = await correrSimulador([...argumentos, '--registro', registro], entorno);
    return { resultado, lineas: leerLineasConMozo(lineasDeTexto(registro).slice(desde)) };
  }

  /** Un cobro de otra tablet con el JWT del segundo mozo del restaurante 1 en JWT_OTRA_TABLET. */
  function cobrar(argumentos: string[]): Promise<{ resultado: ResultadoDeCorrida; lineas: LineaConMozo[] }> {
    return correr(['cobro-otra-tablet', ...argumentos], { JWT_OTRA_TABLET: jwtDelMozo2() });
  }

  async function mesa(numero: number): Promise<Registro> {
    return mesaNumero(await mesasOcupadas(jwtDelMozo1()), numero);
  }

  afterAll(() => {
    rmSync(directorio, { recursive: true, force: true });
  });

  test('HU-02.c4 (en parte) · ESC-1, ESC-2 y ESC-4 con el mismo invitado, y un cobro de otra tablet que deja $2000 pagados', async () => {
    // Dado: la mesa 6 del restaurante 1 libre.
    expect((await mesasOcupadas(jwtDelMozo1())).map((m) => m.number)).not.toContain(6);

    const esc1 = await correr(['esc-1', '--mesa', '6', '--comensales', '2']);
    exigirCodigo('esc-1 --mesa 6', esc1.resultado, 0);
    const salida1 = salidaJson<SalidaDeEscenario>(esc1.resultado);
    expect(salida1.comensales).toHaveLength(2);
    const guestId = salida1.comensales[0].guestId;
    mesa6.guestId = guestId;
    mesa6.comensales = salida1.comensales.map(({ userId }) => userId);

    const esc2 = await correr(['esc-2', '--mesa', '6', '--invitado', guestId, '--productos', '6,8']);
    const esc4 = await correr(['esc-4', '--mesa', '6', '--invitado', guestId]);
    const cobro = await cobrar(['--mesa', '6', '--dejar-pagado', '2000']);

    // Las cuatro corridas terminan con código 0.
    exigirCodigo('esc-2 --invitado', esc2.resultado, 0);
    exigirCodigo('esc-4 --invitado', esc4.resultado, 0);
    exigirCodigo('cobro-otra-tablet --dejar-pagado 2000', cobro.resultado, 0);

    // T05 trae la mesa 6 con exactamente dos usuarios, total "5000.00", amountPaid "2000.00" y requestingHelp.
    const sesion = (await mesa(6)).activeSession as Registro;
    mesa6.sesionId = Number(sesion.id);
    expect({
      usuarios: ordenar((sesion.users as Registro[]).map((usuario) => Number(usuario.id))),
      total: sesion.total,
      amountPaid: sesion.amountPaid,
      requestingHelp: sesion.requestingHelp,
    }).toEqual({ usuarios: ordenar(mesa6.comensales), total: '5000.00', amountPaid: '2000.00', requestingHelp: true });

    // T07 de la sesión trae un pago manual de "2000.00", con user nulo.
    const t07 = await pagosDeSesion(mesa6.sesionId, jwtDelMozo1());
    expect(t07.estado).toBe(200);
    expect(t07.cuerpo).toEqual([expect.objectContaining({ amount: '2000.00', user: null })]);
  });

  test('ESC-4 sin `--invitado` suma un comensal nuevo que pide ayuda', async () => {
    // Dado: la mesa 6 de HU-02.c4, con dos comensales.
    expect(mesa6.sesionId).toBeGreaterThan(0);

    const corrida = await correr(['esc-4', '--mesa', '6']);

    exigirCodigo('esc-4 sin --invitado', corrida.resultado, 0);
    // El registro tiene la línea de request-help con resultado ok y la sesión.
    const pedidos = corrida.lineas.filter(({ peticion }) => peticion === PETICION_TK08.pedirAyuda);
    expect(pedidos).toEqual([
      expect.objectContaining({ escenario: 'esc-4', mesa: 6, resultado: 'ok', tableSessionId: mesa6.sesionId }),
    ]);
    // T05 trae la mesa 6 con tres usuarios y requestingHelp en true.
    const sesion = (await mesa(6)).activeSession as Registro;
    expect({ usuarios: (sesion.users as Registro[]).length, requestingHelp: sesion.requestingHelp }).toEqual({
      usuarios: 3,
      requestingHelp: true,
    });
  });

  test('HU-02.h4 (en parte) · `--dejar-saldo 0.01` ya salda la mesa, y `--dejar-saldo 0` cobra el último centavo', async () => {
    // Dado: la mesa 6 con total "5000.00" y amountPaid "2000.00".
    const inicial = (await mesa(6)).activeSession as Registro;
    expect({ total: inicial.total, amountPaid: inicial.amountPaid }).toEqual({ total: '5000.00', amountPaid: '2000.00' });

    const casi = await cobrar(['--mesa', '6', '--dejar-saldo', '0.01']);

    exigirCodigo('cobro --dejar-saldo 0.01', casi.resultado, 0);
    const tras001 = (await mesa(6)).activeSession as Registro;
    const pedidos001 = tras001.orders as Registro[];
    expect(pedidos001.length).toBeGreaterThan(0);
    // 4999.99 ≥ 5000.00 − 0.01: la mesa ya queda saldada (DP-128).
    expect({
      amountPaid: tras001.amountPaid,
      pagados: pedidos001.map((pedido) => ({ isPaid: pedido.isPaid, conPaidAt: typeof pedido.paidAt === 'string' })),
    }).toEqual({
      amountPaid: '4999.99',
      pagados: pedidos001.map(() => ({ isPaid: true, conPaidAt: true })),
    });

    const saldo = await cobrar(['--mesa', '6', '--dejar-saldo', '0']);

    exigirCodigo('cobro --dejar-saldo 0', saldo.resultado, 0);
    // amountPaid "5000.00", igual a total, y todos los pedidos con isPaid y paidAt (DP-128); la mesa sigue en T05.
    const saldada = (await mesa(6)).activeSession as Registro;
    const pedidos = saldada.orders as Registro[];
    expect({ amountPaid: saldada.amountPaid, total: saldada.total }).toEqual({ amountPaid: '5000.00', total: '5000.00' });
    expect(pedidos.map((pedido) => ({ isPaid: pedido.isPaid, conPaidAt: typeof pedido.paidAt === 'string' }))).toEqual(
      pedidos.map(() => ({ isPaid: true, conPaidAt: true })),
    );
  });

  test('HU-02.h8 (en parte) · ESC-7 cancela un pedido confirmado y el total baja en su importe', async () => {
    // Dado: esc-2 en la mesa 7 con dos pedidos del producto 6 (1500); T05 trae total "3000.00".
    expect((await mesasOcupadas(jwtDelMozo1())).map((m) => m.number)).not.toContain(7);
    const esc2 = await correr(['esc-2', '--mesa', '7', '--pedidos', '2', '--productos', '6']);
    exigirCodigo('esc-2 --mesa 7', esc2.resultado, 0);
    const salida = salidaJson<SalidaDeEscenario>(esc2.resultado);
    mesa7.guestId = salida.comensales[0].guestId;
    mesa7.orderIds = salida.orderIds;
    expect(mesa7.orderIds).toHaveLength(2);
    expect(((await mesa(7)).activeSession as Registro).total).toBe('3000.00');
    const [primero] = mesa7.orderIds;

    const esc7 = await correr(['esc-7', '--mesa', '7', '--invitado', mesa7.guestId, '--pedido', String(primero)]);

    // Código 0, y el registro tiene la línea de PUT /orders/:id/cancel con ese orderId y resultado ok.
    exigirCodigo('esc-7 --mesa 7', esc7.resultado, 0);
    const cancelaciones = esc7.lineas.filter(({ peticion }) => peticion === PETICION_TK08.cancelarPedido);
    expect(cancelaciones).toEqual([
      expect.objectContaining({ escenario: 'esc-7', mesa: 7, orderId: primero, resultado: 'ok' }),
    ]);
    // T05 trae ese pedido en canceled, con el motivo del comensal, y la mesa con total "1500.00".
    const sesion = (await mesa(7)).activeSession as Registro;
    const cancelado = (sesion.orders as Registro[]).find((pedido) => pedido.id === primero);
    expect({
      status: cancelado?.status,
      cancellationReason: cancelado?.cancellationReason,
      total: sesion.total,
    }).toEqual({ status: 'canceled', cancellationReason: MOTIVO_DEL_CLIENTE, total: '1500.00' });
  });

  test('Un monto fijo con centavos, y un pedido que no se puede cumplir', async () => {
    // Dado: esc-2 en la mesa 7 después de HU-02.h8 (un pedido más, del producto 1, de 4500).
    expect(mesa7.orderIds).toHaveLength(2);
    const esc2 = await correr(['esc-2', '--mesa', '7']);
    exigirCodigo('esc-2 --mesa 7 otra vez', esc2.resultado, 0);
    const dado = (await mesa(7)).activeSession as Registro;
    expect({ total: dado.total, amountPaid: dado.amountPaid }).toEqual({ total: '6000.00', amountPaid: '0.00' });

    // Un monto fijo con centavos.
    const fijo = await cobrar(['--mesa', '7', '--monto', '1234.56']);

    exigirCodigo('cobro --monto 1234.56', fijo.resultado, 0);
    const salida = salidaJson<SalidaDeCobro>(fijo.resultado);
    expect(salida).toMatchObject({
      escenario: 'cobro-otra-tablet',
      restaurantId: RESTAURANTE_1,
      mesa: 7,
      tableSessionId: Number(dado.id),
      cobro: { amount: 1234.56, amountPaidDespues: '1234.56' },
    });
    expect(((await mesa(7)).activeSession as Registro).amountPaid).toBe('1234.56');
    // El registro tiene las líneas de T05 y de T11, con comensal null, mozo {userId: 2} y el monto.
    const delMozo = { escenario: 'cobro-otra-tablet', mesa: 7, comensal: null, mozo: { userId: 2 } };
    expect(fijo.lineas.filter(({ peticion }) => peticion === PETICION_TK08.mesasActivas)).toEqual([
      expect.objectContaining({ ...delMozo, resultado: 'ok' }),
    ]);
    expect(fijo.lineas.filter(({ peticion }) => peticion === PETICION_TK08.cobroManual)).toEqual([
      expect.objectContaining({ ...delMozo, monto: 1234.56, resultado: 'ok' }),
    ]);

    // "Dejá lo pagado en 1000" pediría bajarlo: código 1, sin T11, y amountPaid no cambia.
    const bajar = await cobrar(['--mesa', '7', '--dejar-pagado', '1000']);

    exigirCodigo('cobro --dejar-pagado 1000', bajar.resultado, 1);
    expect(bajar.resultado.stderr).toContain('1234.56');
    expect(bajar.lineas.filter(({ peticion }) => peticion === PETICION_TK08.cobroManual)).toEqual([]);
    expect(((await mesa(7)).activeSession as Registro).amountPaid).toBe('1234.56');

    // Una mesa que no está en T05 del restaurante 1: código 1, dice que no está ocupada, sin T11.
    expect((await mesasOcupadas(jwtDelMozo1())).map((m) => m.number)).not.toContain(99);
    const noOcupada = await cobrar(['--mesa', '99', '--monto', '10']);

    exigirCodigo('cobro --mesa 99', noOcupada.resultado, 1);
    expect(noOcupada.resultado.stderr).toMatch(/ocupada/i);
    expect(noOcupada.lineas.filter(({ peticion }) => peticion === PETICION_TK08.cobroManual)).toEqual([]);
  });

  test('HU-04.h2 (en parte) · ESC-7 cancela uno de tres pedidos justo antes del envío, y T08 rechaza ese y acepta los otros dos', async () => {
    // Dado: esc-2 en la mesa 8 con tres pedidos del producto 7; T05 los trae confirmed.
    expect((await mesasOcupadas(jwtDelMozo1())).map((m) => m.number)).not.toContain(8);
    const esc2 = await correr(['esc-2', '--mesa', '8', '--pedidos', '3', '--productos', '7']);
    exigirCodigo('esc-2 --mesa 8', esc2.resultado, 0);
    const salida = salidaJson<SalidaDeEscenario>(esc2.resultado);
    mesa8.guestId = salida.comensales[0].guestId;
    mesa8.orderIds = salida.orderIds;
    expect(mesa8.orderIds).toHaveLength(3);
    /** El status que T05 trae de cada pedido de la mesa 8, en el orden de la salida de ESC-2. */
    const estados = async (): Promise<Array<[number, string]>> => {
      const pedidos = ((await mesa(8)).activeSession as Registro).orders as Registro[];
      return mesa8.orderIds.map((id) => [id, String(pedidos.find((candidato) => candidato.id === id)?.status)]);
    };
    expect(await estados()).toEqual(mesa8.orderIds.map((id) => [id, 'confirmed']));
    const [primero, segundo, tercero] = mesa8.orderIds;

    // ESC-7 cancela el segundo, e inmediatamente el primer mozo manda a cocina los tres, uno por petición.
    const esc7 = await correr(['esc-7', '--mesa', '8', '--invitado', mesa8.guestId, '--pedido', String(segundo)]);
    exigirCodigo('esc-7 --mesa 8', esc7.resultado, 0);
    const envios: number[] = [];
    for (const id of [primero, segundo, tercero]) {
      envios.push((await mandarACocina(id, jwtDelMozo1())).estado);
    }

    // T08 responde 200, 409 y 200.
    expect(envios).toEqual([200, 409, 200]);
    // T05 trae los dos aceptados en in_kitchen y el cancelado en canceled.
    expect(await estados()).toEqual([
      [primero, 'in_kitchen'],
      [segundo, 'canceled'],
      [tercero, 'in_kitchen'],
    ]);
  });

  test('ESC-7 sobre un pedido en cocina', async () => {
    // Dado: uno de los pedidos de la mesa 8 que HU-04.h2 dejó en in_kitchen.
    expect(mesa8.orderIds).toHaveLength(3);
    const [enCocina] = mesa8.orderIds;
    const antes = ((await mesa(8)).activeSession as Registro).orders as Registro[];
    expect(antes.find((pedido) => pedido.id === enCocina)?.status).toBe('in_kitchen');

    const corrida = await correr(['esc-7', '--mesa', '8', '--invitado', mesa8.guestId, '--pedido', String(enCocina)]);

    exigirCodigo('esc-7 de un pedido en cocina', corrida.resultado, 1);
    // El registro tiene esa línea con estado 409 y resultado "rechazada", una sola vez.
    const cancelaciones = corrida.lineas.filter(({ peticion }) => peticion === PETICION_TK08.cancelarPedido);
    expect(cancelaciones).toEqual([
      expect.objectContaining({ escenario: 'esc-7', mesa: 8, orderId: enCocina, estado: 409, resultado: 'rechazada' }),
    ]);
    // T05 trae el pedido todavía en in_kitchen.
    const despues = ((await mesa(8)).activeSession as Registro).orders as Registro[];
    expect(despues.find((pedido) => pedido.id === enCocina)?.status).toBe('in_kitchen');

    // La réplica rechaza esa misma cancelación con 409; su mensaje es el que tiene que nombrar stderr.
    const entrada = await request(urlReplica()).post('/auth/guest').send({ guestId: mesa8.guestId });
    expect(entrada.status).toBe(201);
    const directa = await request(urlReplica())
      .put(`/orders/${enCocina}/cancel`)
      .set('Authorization', `Bearer ${String(entrada.body.access_token)}`);
    expect(directa.status).toBe(409);
    const mensajes = mensajesDe(directa.body);
    expect(mensajes.length).toBeGreaterThan(0);

    // stderr nombra esc-7, la petición PUT /orders/:id/cancel, el código 409 y el mensaje de la réplica.
    const { stderr } = corrida.resultado;
    expect(stderr).toContain('esc-7');
    expect(stderr).toMatch(/PUT \/orders\/(:id|\d+)\/cancel/);
    expect(stderr).toContain('409');
    for (const parte of mensajes) {
      expect(stderr).toContain(parte);
    }
  });

  test('Las líneas del mozo dicen quién cobró, sin JWT', () => {
    // Dado: el registro que dejaron, en este archivo, HU-02.c4, HU-02.h4 y los cobros de la mesa 7.
    const texto = lineasDeTexto(registro);
    const lineas = leerLineasConMozo(texto);
    const delCobro = lineas
      .map((linea, indice) => ({ linea, crudo: texto[indice] }))
      .filter(({ linea }) => linea.escenario === 'cobro-otra-tablet');
    // Control positivo: los tres cobros de la mesa 6 dejaron su línea de T11, ok.
    const cobrosDeLaMesa6 = delCobro.filter(
      ({ linea }) => linea.mesa === 6 && linea.peticion === PETICION_TK08.cobroManual && linea.resultado === 'ok',
    );
    expect(cobrosDeLaMesa6).toHaveLength(3);

    const problemas: string[] = [];
    for (const { linea, crudo } of delCobro) {
      const donde = `${linea.peticion} de la mesa ${String(linea.mesa)}`;
      if (linea.comensal !== null) {
        problemas.push(`${donde}: comensal ${JSON.stringify(linea.comensal)}`);
      }
      if (linea.mozo?.userId !== 2) {
        problemas.push(`${donde}: mozo ${JSON.stringify(linea.mozo)}`);
      }
      if (typeof linea.mesa !== 'number') {
        problemas.push(`${donde}: sin mesa`);
      }
      if (typeof linea.hora !== 'string' || !HORA_ISO_UTC_CON_MS.test(linea.hora)) {
        problemas.push(`${donde}: hora ${JSON.stringify(linea.hora)}`);
      }
      if (!RESULTADOS.includes(linea.resultado)) {
        problemas.push(`${donde}: resultado ${JSON.stringify(linea.resultado)}`);
      }
      if (linea.peticion === PETICION_TK08.cobroManual && typeof linea.monto !== 'number') {
        problemas.push(`${donde}: monto ${JSON.stringify(linea.monto)}`);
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

    // Las líneas de los comensales no cambian: siguen trayendo su comensal y no traen mozo.
    const delComensal = lineas.filter(
      ({ escenario, peticion }) => escenario !== 'cobro-otra-tablet' && peticion === PETICION.invitado,
    );
    expect(delComensal.length).toBeGreaterThan(0);
    for (const linea of delComensal) {
      expect({ conComensal: linea.comensal !== null, mozo: linea.mozo ?? null }).toEqual({
        conComensal: true,
        mozo: null,
      });
    }
  });
});
