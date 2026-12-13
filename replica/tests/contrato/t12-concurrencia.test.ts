// Change tk-13-simulador-pagos · spec contrato-replica · requirement "Contrato T12 · `POST /table-sessions/:id/pay`".
// Scenario: "Confirmaciones, cobros, envíos a cocina y cancelaciones a la vez sobre la misma mesa no terminan en 500".
// Decisiones: DP-139 (T08, T09, T11 y T12 bloquean primero los pedidos y después la sesión: un envío o una cancelación
// y una confirmación que salda la mesa no terminan en deadlock), DP-155 (T12 reusa el bloqueo y el tope de T11; se
// controla contra el total, no contra el saldo), DP-157 (una solicitud que ya no está se cobra igual: si la que salda
// la mesa borra las demás de la sesión, las otras confirmaciones siguen respondiendo 201), DP-125 (T08), DP-126 (T09),
// DP-127 (T11), DP-77 (T09 recalcula el total).
// Cada ronda usa su propia mesa, sembrada en la ronda: un invitado se une, pide y confirma tres pedidos (2000, 3000 y 4:
// total "5004.00") y pide CONFIRMACIONES_DE_UNO solicitudes de $1 más una por el saldo (por POST
// /payments/in-person-request, con su userId numérico). Después, a la vez, con Promise.all, salen:
//   - las confirmaciones (T12) de todas esas solicitudes, con el mozo del restaurante y prepaid false;
//   - un cobro de $1 (T11) de otro mozo del restaurante;
//   - T08 del pedido de 4 (X), con el mozo del restaurante;
//   - T09 de X, con el invitado de la mesa.
// El saldo es total − CONFIRMACIONES_DE_UNO − 1 (el de T11) = 4999: si T09 gana y el total baja a "5000.00", ninguna
// confirmación ni cobro supera el total, así que todos responden 201 con el control contra el total (DP-138, DP-155).
// Por qué T09 lo pide el invitado: un mozo cancela también un pedido in_kitchen (DP-126), y entonces con T08 primero los
// dos responderían 200. El invitado solo cancela un pedido pending o confirmed: de T08 y T09 uno responde 200 y el otro
// 409, en cualquier orden. El orden en que se mandan T08 y T09 se alterna por ronda.
import { randomUUID } from 'node:crypto';
import type request from 'supertest';
import { exigirEstado, unirseOk } from '../apoyo/comensal';
import { jwtVigente } from '../apoyo/jwt';
import { cancelarPedido, cobrarManual, leerPagos, leerSesion, mandarACocina } from '../apoyo/mozo';
import { confirmarPago, conRestaurante, pedirCobroOk } from '../apoyo/pagos';
import { pedidoConfirmado } from '../apoyo/restaurante';

/** Rondas: una mesa por ronda, para que la carrera aparezca. */
const MESAS = [1, 2, 3, 4, 5];
/** Confirmaciones de $1 por ronda, además de la del saldo. */
const CONFIRMACIONES_DE_UNO = 4;
/** El cobro manual (T11) de $1 de otro mozo. */
const COBRO_MANUAL = 1;
/** Precios de los tres pedidos confirmed de cada mesa; el último es X, el que se manda a cocina y se cancela. */
const PRECIOS = ['2000', '3000', '4'];
const TOTAL_INICIAL = '5004.00';
/** La confirmación del saldo: total − las de $1 − el cobro manual; no supera el total ni si T09 gana y lo baja a 5000. */
const CONFIRMACION_DEL_SALDO = 5004 - CONFIRMACIONES_DE_UNO - COBRO_MANUAL;

/** Pesos con hasta 2 decimales, en centavos, para sumar sin redondeos. */
const enCentavos = (monto: string | number): number => Math.round(Number(monto) * 100);
const deCentavos = (centavos: number): string => (centavos / 100).toFixed(2);

describe('T12 · confirmaciones, cobros, envíos a cocina y cancelaciones a la vez (DP-139)', () => {
  const contexto = conRestaurante('T12 A la Vez', { mesas: MESAS, precios: PRECIOS });
  /** Otro mozo del restaurante, el del cobro manual. */
  let otroMozo = 0;

  beforeAll(async () => {
    otroMozo = await contexto.sembrado().insertar('user', {
      email: `mozo-t12-a-la-vez-${randomUUID()}@example.com`,
      role: 'waiter',
      isGuest: 0,
      name: 'Otro Mozo T12 a la Vez de Prueba',
      restaurantId: contexto.restaurante().id,
    });
  });

  test('T12 · Confirmaciones, cobros, envíos a cocina y cancelaciones a la vez sobre la misma mesa no terminan en 500', async () => {
    const base = contexto.base();
    const r = contexto.restaurante();
    const [de2000, de3000, de4] = r.productos;
    const jwtMozo = jwtVigente(r.mozo, 'waiter');
    const jwtOtroMozo = jwtVigente(otroMozo, 'waiter');

    for (const [indice, numeroDeMesa] of MESAS.entries()) {
      const ronda = `ronda ${indice + 1} (mesa ${numeroDeMesa})`;
      // La mesa de la ronda: un invitado se une y confirma tres pedidos; total "5004.00".
      const invitado = await contexto.invitados.entrar();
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
      // Las solicitudes de cobro de la mesa: la del saldo y las de $1.
      const montos = [CONFIRMACION_DEL_SALDO, ...Array.from({ length: CONFIRMACIONES_DE_UNO }, () => 1)];
      const solicitudes: Array<{ id: string; amount: number }> = [];
      for (const monto of montos) {
        const solicitud = await pedirCobroOk(invitado.jwt, {
          userId: invitado.userId,
          userName: 'Invitado T12 a la Vez de Prueba',
          restaurantId: r.id,
          tableNumber: numeroDeMesa,
          tableSessionId: sesionId,
          amount: monto,
          noTipAmount: monto,
          method: 'Cash',
        });
        solicitudes.push({ id: String(solicitud.id), amount: monto });
      }

      // Todo a la vez. T08 y T09 alternan quién sale primero.
      const envio = (): request.Test => mandarACocina(jwtMozo, x);
      const cancelacion = (): request.Test => cancelarPedido(invitado.jwt, x);
      const t08PrimeroEnLaRonda = indice % 2 === 1;
      const respuestas = await Promise.all([
        t08PrimeroEnLaRonda ? envio() : cancelacion(),
        t08PrimeroEnLaRonda ? cancelacion() : envio(),
        cobrarManual(jwtOtroMozo, sesionId, { amount: COBRO_MANUAL }),
        ...solicitudes.map(({ id, amount }) =>
          confirmarPago(jwtMozo, sesionId, {
            paymentRequestId: id,
            sessionId: sesionId,
            userId: invitado.userId,
            amount,
            noTipAmount: amount,
            method: 'Cash',
            prepaid: false,
          }),
        ),
      ]);
      const [primera, segunda, deT11, ...deLasConfirmaciones] = respuestas;
      const [deT08, deT09] = t08PrimeroEnLaRonda ? [primera, segunda] : [segunda, primera];

      // Ninguna respuesta es 500 (DP-139).
      const errores = respuestas
        .map((respuesta, posicion) => ({ posicion, estado: respuesta.status, cuerpo: respuesta.body as unknown }))
        .filter(({ estado }) => estado >= 500);
      expect({ ronda, errores }).toEqual({ ronda, errores: [] });

      // Las confirmaciones y el cobro responden 201.
      exigirEstado(`${ronda} · T11 de ${COBRO_MANUAL}`, deT11, 201);
      deLasConfirmaciones.forEach((respuesta, posicion) => {
        exigirEstado(`${ronda} · T12 de ${solicitudes[posicion].amount}`, respuesta, 201);
      });

      // De T08 y T09 sobre X, uno responde 200 y el otro 409.
      expect({ ronda, estados: [deT08.status, deT09.status].sort() }).toEqual({ ronda, estados: [200, 409] });

      // amountPaid es la suma de los cobros aceptados.
      const aceptados = [
        ...(deT11.status === 201 ? [COBRO_MANUAL] : []),
        ...solicitudes.filter((_, posicion) => deLasConfirmaciones[posicion].status === 201).map(({ amount }) => amount),
      ];
      const sumaAceptada = deCentavos(aceptados.reduce((suma, monto) => suma + enCentavos(monto), 0));
      expect({ ronda, amountPaid: (await leerSesion(base, sesionId)).amountPaid }).toEqual({
        ronda,
        amountPaid: sumaAceptada,
      });

      // Un payment por cobro aceptado, con su monto.
      const pagos = await leerPagos(base, sesionId);
      expect({ ronda, montos: pagos.map((pago) => pago.amount).sort() }).toEqual({
        ronda,
        montos: aceptados.map((monto) => deCentavos(enCentavos(monto))).sort(),
      });
    }
  });
});
