// Change tk-08-simulador-ordenes · spec simulador-comensales.
// Scenarios, en este orden:
//   - "HU-02.h7 (en parte) · ESC-8 deja una mesa ocupada en el restaurante 2, y T05 del restaurante 1 no la trae"
//     (mesa 1 del restaurante 2);
//   - "HU-01.h6 (en parte) · con mesas en los dos restaurantes, T05 del primer mozo del restaurante 1 trae solo las del 1"
//     (mesa 1 de HU-02.h7 y mesa 2 del restaurante 2);
//   - "`--invitado` vuelve a usar el mismo comensal" (requirement "Cada escenario se corre desde la línea de comandos con
//     sus parámetros"; mesa 3 del restaurante 2).
// El efecto se comprueba con T05: del restaurante 1 con el JWT de su primer mozo (`userId` 1) y del restaurante 2 con
// el de su mozo (`userId` 3), firmados por la prueba (DP-15). Producto 9 (6000): el del restaurante 2 (DP-70, DP-135).
// HU-01.h6 pide además "las mesas del restaurante 1 que ocupan los scenarios de HU-02.c4 y HU-02.h8": este archivo no
// ocupa mesas del restaurante 1 (las 1 a 5 son de TK-03 y la 6, la 7 y la 8, de ordenes.test.ts, y ocupar una antes que
// escenarios.test.ts rompería WS-c1). apoyo/orden-de-archivos.js corre este archivo después de ordenes.test.ts, y el test
// exige que T05 del restaurante 1 traiga al menos una mesa, con un mensaje que lo dice si no la trae.
// Control positivo de HU-02.h7 y HU-01.h6: ESC-8 es ESC-2 con lo que ya existía (DP-135), así que sin algo de TK-08 los
// dos tests pasarían sin lo que el ticket construye. Los dos comprueban además el aislamiento en T08: el primer mozo del
// restaurante 1 no puede mandar a cocina el pedido del restaurante 2 (403, DP-125), y el pedido sigue confirmed.
// Decisiones: DP-61 (403 de T05 de otro restaurante), DP-72, DP-74 y DP-133 (--invitado), DP-125 (T08), DP-135 (ESC-8).
import { rmSync } from 'node:fs';
import path from 'node:path';
import { jwtDelMozo1, jwtDelMozoDelRestaurante2 } from './apoyo/jwt';
import {
  mandarACocina,
  mesaNumero,
  mesasActivasDe,
  mesasOcupadas,
  mesasOcupadasDe,
  RESTAURANTE_1,
  RESTAURANTE_2,
} from './apoyo/replica';
import type { Registro } from './apoyo/replica';
import { directorioTemporal } from './apoyo/registro';
import { exigirCodigo, salidaJson } from './apoyo/salida';
import type { SalidaDeEscenario } from './apoyo/salida';
import { correrSimulador } from './apoyo/simulador';
import type { ResultadoDeCorrida } from './apoyo/simulador';

const ordenar = <T>(lista: T[]): T[] => [...lista].sort();

describe('TK-08 · el restaurante 2 (ESC-8) y --invitado', () => {
  const directorio = directorioTemporal('registro-restaurante-2');
  const registro = path.join(directorio, 'turno.jsonl');
  /** La sesión de la mesa 1 del restaurante 2 que deja HU-02.h7. */
  const mesa1 = { sesionId: 0, orderIds: [] as number[] };

  function correr(argumentos: string[]): Promise<ResultadoDeCorrida> {
    return correrSimulador([...argumentos, '--registro', registro]);
  }

  /** T08 del primer mozo del restaurante 1 sobre el pedido de la mesa 1 del restaurante 2: 403, y sigue confirmed. */
  async function exigirAislamientoEnT08(): Promise<void> {
    const [pedidoId] = mesa1.orderIds;
    const envio = await mandarACocina(pedidoId, jwtDelMozo1());
    const pedidos = mesaNumero(await mesasOcupadasDe(RESTAURANTE_2, jwtDelMozoDelRestaurante2()), 1).activeSession
      ?.orders as Registro[];
    expect({ estado: envio.estado, status: pedidos.find((pedido) => pedido.id === pedidoId)?.status }).toEqual({
      estado: 403,
      status: 'confirmed',
    });
  }

  afterAll(() => {
    rmSync(directorio, { recursive: true, force: true });
  });

  test('HU-02.h7 (en parte) · ESC-8 deja una mesa ocupada en el restaurante 2, y T05 del restaurante 1 no la trae', async () => {
    // Dado: la mesa 1 del restaurante 2 libre.
    expect((await mesasOcupadasDe(RESTAURANTE_2, jwtDelMozoDelRestaurante2())).map((m) => m.number)).not.toContain(1);

    const esc8 = await correr(['esc-2', '--restaurante', RESTAURANTE_2, '--mesa', '1', '--productos', '9']);

    exigirCodigo('ESC-8 (esc-2 en el restaurante 2)', esc8, 0);
    const salida = salidaJson<SalidaDeEscenario>(esc8);
    mesa1.orderIds = salida.orderIds;
    expect(mesa1.orderIds).toHaveLength(1);
    // T05 del restaurante 2, con el JWT de su mozo, trae la mesa 1 con el pedido confirmed.
    const sesion = mesaNumero(await mesasOcupadasDe(RESTAURANTE_2, jwtDelMozoDelRestaurante2()), 1)
      .activeSession as Registro;
    mesa1.sesionId = Number(sesion.id);
    expect((sesion.orders as Registro[]).map((pedido) => [pedido.id, pedido.status])).toEqual([
      [mesa1.orderIds[0], 'confirmed'],
    ]);
    // T05 del restaurante 1, con el JWT de su primer mozo, no trae ninguna mesa del restaurante 2.
    const delRestaurante1 = await mesasOcupadas(jwtDelMozo1());
    expect(delRestaurante1.filter((m) => m.restaurant?.id === RESTAURANTE_2).map((m) => m.id)).toEqual([]);
    expect(delRestaurante1.map((m) => m.activeSession?.id)).not.toContain(mesa1.sesionId);

    // Control positivo (fuera del scenario): el primer mozo del restaurante 1 no manda a cocina ese pedido (DP-125).
    await exigirAislamientoEnT08();
  });

  test('HU-01.h6 (en parte) · con mesas en los dos restaurantes, T05 del primer mozo del restaurante 1 trae solo las del 1', async () => {
    // Dado: la mesa 1 del restaurante 2 de HU-02.h7, y otra ocupada con esc-1 en la mesa 2.
    expect(mesa1.sesionId).toBeGreaterThan(0);
    const esc1 = await correr(['esc-1', '--restaurante', RESTAURANTE_2, '--mesa', '2']);
    exigirCodigo('esc-1 en la mesa 2 del restaurante 2', esc1, 0);
    const delRestaurante2 = await mesasOcupadasDe(RESTAURANTE_2, jwtDelMozoDelRestaurante2());
    expect(delRestaurante2.map((m) => Number(m.number))).toEqual(expect.arrayContaining([1, 2]));
    const sesionesDel2 = delRestaurante2.map((m) => m.activeSession?.id);

    const delRestaurante1 = await mesasActivasDe(RESTAURANTE_1, jwtDelMozo1());
    const ajeno = await mesasActivasDe(RESTAURANTE_2, jwtDelMozo1());

    // La primera trae solo mesas del restaurante 1, con las del 1 que están ocupadas.
    expect(delRestaurante1.estado).toBe(200);
    const mesas = delRestaurante1.cuerpo as Registro[];
    expect({
      mesasDelRestaurante1:
        mesas.length > 0 ||
        'T05 del restaurante 1 vino vacío: este test corre después de ordenes.test.ts (apoyo/orden-de-archivos.js)',
    }).toEqual({ mesasDelRestaurante1: true });
    expect(mesas.filter((m) => m.restaurant?.id !== RESTAURANTE_1).map((m) => m.id)).toEqual([]);
    expect(mesas.filter((m) => sesionesDel2.includes(m.activeSession?.id)).map((m) => m.id)).toEqual([]);
    // La segunda responde 403 (DP-61).
    expect(ajeno.estado).toBe(403);

    // Control positivo (fuera del scenario): el primer mozo del restaurante 1 no manda a cocina el pedido del 2 (DP-125).
    await exigirAislamientoEnT08();
  });

  test('`--invitado` vuelve a usar el mismo comensal', async () => {
    // Dado: esc-1 en la mesa 3 del restaurante 2, con su guestId y su userId.
    expect((await mesasOcupadasDe(RESTAURANTE_2, jwtDelMozoDelRestaurante2())).map((m) => m.number)).not.toContain(3);
    const esc1 = await correr(['esc-1', '--mesa', '3', '--restaurante', RESTAURANTE_2]);
    exigirCodigo('esc-1 en la mesa 3 del restaurante 2', esc1, 0);
    const [comensal] = salidaJson<SalidaDeEscenario>(esc1).comensales;
    expect(typeof comensal.userId).toBe('number');

    const esc5 = await correr([
      'esc-5',
      '--restaurante',
      RESTAURANTE_2,
      '--mesa',
      '3',
      '--monto',
      '100',
      '--invitado',
      comensal.guestId,
    ]);

    // Código 0, su salida trae el mismo userId, y T05 trae la mesa 3 con un solo usuario (DP-72, DP-74, DP-133).
    exigirCodigo('esc-5 --invitado', esc5, 0);
    expect(salidaJson<SalidaDeEscenario>(esc5).comensales.map(({ userId }) => userId)).toEqual([comensal.userId]);
    const sesion = mesaNumero(await mesasOcupadasDe(RESTAURANTE_2, jwtDelMozoDelRestaurante2()), 3)
      .activeSession as Registro;
    expect(ordenar((sesion.users as Registro[]).map((usuario) => usuario.id))).toEqual([comensal.userId]);
  });
});
