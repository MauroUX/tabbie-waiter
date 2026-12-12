// Change tk-08-simulador-ordenes · spec contrato-replica · requirement
// "Contrato T11 · POST /table-sessions/:id/add-payment".
// Scenario: "Cobros, envíos a cocina y cancelaciones a la vez sobre la misma mesa no terminan en 500".
// Decisiones: DP-139 (T08, T09 y T11 bloquean primero los pedidos y después la sesión: un envío o una cancelación y un
// cobro que salda la mesa no terminan en deadlock), DP-138 (el cobro se controla contra el total, no contra el saldo),
// DP-125 (T08), DP-126 (T09), DP-127 (T11), DP-77 (T09 recalcula el total).
// Cada ronda usa su propia mesa, sembrada en el beforeAll: un invitado se une, pide y confirma tres pedidos (2000, 3000
// y 4: total "5004.00"), y a la vez, con Promise.all, salen:
//   - COBROS_DE_UNO cobros de $1, cada uno de un mozo distinto;
//   - T08 del pedido de 4 (X), con el mozo del restaurante;
//   - T09 de X, con el invitado de la mesa;
//   - el cobro del saldo, de otro mozo: total − COBROS_DE_UNO = 4999, que sumado a los de $1 no supera el total.
// Por qué T09 lo pide el invitado: un mozo cancela también un pedido in_kitchen (DP-126), así que con T08 primero los
// dos responderían 200. El invitado solo cancela un pedido pending o confirmed, y entonces de T08 y T09 uno responde
// 200 y el otro 409, en cualquier orden. T09 del invitado también recalcula el total y bloquea pedido y sesión.
// Por qué X vale 4: si T09 gana, el total baja a "5000.00", y el cobro del saldo (4999) sigue sin superarlo, así que
// todos los cobros responden 201 con el control contra el total (DP-138).
// El orden en que se mandan T08 y T09 se alterna por ronda, para que en unas gane uno y en otras el otro.
import { randomUUID } from 'node:crypto';
import type request from 'supertest';
import { abrirConexion, Sembrado } from '../apoyo/base';
import type { Conexion } from '../apoyo/base';
import { exigirEstado, Invitados, unirseOk } from '../apoyo/comensal';
import { jwtVigente } from '../apoyo/jwt';
import { borrarLoQueCreoLaReplica } from '../apoyo/limpieza';
import { cancelarPedido, cobrarManual, leerPagos, leerSesion, mandarACocina } from '../apoyo/mozo';
import { pedidoConfirmado, sembrarRestaurante } from '../apoyo/restaurante';
import type { RestauranteDePrueba } from '../apoyo/restaurante';

/** Rondas: una mesa por ronda, para que la carrera aparezca. */
const MESAS = [1, 2, 3, 4, 5];
/** Cobros de $1 por ronda, cada uno de un mozo distinto. */
const COBROS_DE_UNO = 5;
/** Precios de los tres pedidos confirmed de cada mesa; el último es X, el que se manda a cocina y se cancela. */
const PRECIOS = ['2000', '3000', '4'];
const TOTAL_INICIAL = '5004.00';
/** El cobro del saldo: total − COBROS_DE_UNO; no supera el total ni si T09 gana y lo baja a 5000. */
const COBRO_DEL_SALDO = 5004 - COBROS_DE_UNO;

/** Pesos con hasta 2 decimales, en centavos, para sumar sin redondeos. */
const enCentavos = (monto: string | number): number => Math.round(Number(monto) * 100);
const deCentavos = (centavos: number): string => (centavos / 100).toFixed(2);

describe('T11 · cobros, envíos a cocina y cancelaciones a la vez (DP-139)', () => {
  let conexion: Conexion | undefined;
  let sembrado: Sembrado | undefined;
  let restaurante: RestauranteDePrueba | undefined;
  /** Los mozos que cobran $1, y el que cobra el saldo, además del mozo del restaurante (T08). */
  const cobradores: number[] = [];
  let cobradorDelSaldo = 0;
  const invitados = new Invitados();

  beforeAll(async () => {
    conexion = await abrirConexion();
    const s = new Sembrado(conexion);
    sembrado = s;
    restaurante = await sembrarRestaurante(s, 'T11 A la Vez', { mesas: MESAS, precios: PRECIOS });
    const mozoNuevo = async (nombre: string): Promise<number> =>
      s.insertar('user', {
        email: `mozo-t11-a-la-vez-${randomUUID()}@example.com`,
        role: 'waiter',
        isGuest: 0,
        name: nombre,
        restaurantId: (restaurante as RestauranteDePrueba).id,
      });
    for (let indice = 1; indice <= COBROS_DE_UNO; indice += 1) {
      cobradores.push(await mozoNuevo(`Mozo Cobrador ${indice} a la Vez de Prueba`));
    }
    cobradorDelSaldo = await mozoNuevo('Mozo del Saldo a la Vez de Prueba');
  });

  afterAll(async () => {
    if (conexion && restaurante) {
      await borrarLoQueCreoLaReplica(conexion, { restaurantes: [restaurante.id], emailsDeInvitados: invitados.emails });
    }
    await sembrado?.deshacer();
    await conexion?.end();
  });

  test('T11 · Cobros, envíos a cocina y cancelaciones a la vez sobre la misma mesa no terminan en 500', async () => {
    const base = conexion as Conexion;
    const r = restaurante as RestauranteDePrueba;
    const [de2000, de3000, de4] = r.productos;
    const jwtMozo = jwtVigente(r.mozo, 'waiter');

    for (const [indice, numeroDeMesa] of MESAS.entries()) {
      const ronda = `ronda ${indice + 1} (mesa ${numeroDeMesa})`;
      // La mesa de la ronda: un invitado se une y confirma tres pedidos; total "5004.00".
      const invitado = await invitados.entrar();
      const sesionId = Number((await unirseOk(r.id, numeroDeMesa, invitado.userId)).id);
      await pedidoConfirmado(invitado, sesionId, de2000);
      await pedidoConfirmado(invitado, sesionId, de3000);
      const x = await pedidoConfirmado(invitado, sesionId, de4);
      const inicial = await leerSesion(base, sesionId);
      expect({ ronda, total: inicial.total, amountPaid: inicial.amountPaid }).toEqual({
        ronda,
        total: TOTAL_INICIAL,
        amountPaid: '0.00',
      });

      // Todo a la vez. T08 y T09 alternan quién sale primero.
      const envio = (): request.Test => mandarACocina(jwtMozo, x);
      const cancelacion = (): request.Test => cancelarPedido(invitado.jwt, x);
      const t08PrimeroEnLaRonda = indice % 2 === 1;
      const cobrosDeUno = cobradores.map((mozo) => ({ mozo, amount: 1 }));
      const cobros = [{ mozo: cobradorDelSaldo, amount: COBRO_DEL_SALDO }, ...cobrosDeUno];
      const respuestas = await Promise.all([
        t08PrimeroEnLaRonda ? envio() : cancelacion(),
        t08PrimeroEnLaRonda ? cancelacion() : envio(),
        ...cobros.map(({ mozo, amount }) => cobrarManual(jwtVigente(mozo, 'waiter'), sesionId, { amount })),
      ]);
      const [primera, segunda, ...deLosCobros] = respuestas;
      const [deT08, deT09] = t08PrimeroEnLaRonda ? [primera, segunda] : [segunda, primera];

      // Ninguna respuesta es 500 (DP-139).
      const errores = respuestas
        .map((respuesta, posicion) => ({ posicion, estado: respuesta.status, cuerpo: respuesta.body as unknown }))
        .filter(({ estado }) => estado >= 500);
      expect({ ronda, errores }).toEqual({ ronda, errores: [] });

      // Los cobros responden 201.
      deLosCobros.forEach((respuesta, posicion) => {
        exigirEstado(`${ronda} · cobro de ${cobros[posicion].amount}`, respuesta, 201);
      });

      // De T08 y T09 sobre X, uno responde 200 y el otro 409.
      expect({ ronda, estados: [deT08.status, deT09.status].sort() }).toEqual({ ronda, estados: [200, 409] });

      // amountPaid es la suma de los cobros aceptados.
      const aceptados = cobros.filter((_, posicion) => deLosCobros[posicion].status === 201);
      const sumaAceptada = deCentavos(aceptados.reduce((suma, { amount }) => suma + enCentavos(amount), 0));
      expect({ ronda, amountPaid: (await leerSesion(base, sesionId)).amountPaid }).toEqual({
        ronda,
        amountPaid: sumaAceptada,
      });

      // Un payment por cobro aceptado, con su monto.
      const pagos = await leerPagos(base, sesionId);
      expect({ ronda, montos: pagos.map((pago) => pago.amount).sort() }).toEqual({
        ronda,
        montos: aceptados.map(({ amount }) => deCentavos(enCentavos(amount))).sort(),
      });
    }
  });
});
