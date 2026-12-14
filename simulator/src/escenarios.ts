// Los escenarios del simulador (design D2): ESC-1, ESC-2, ESC-4, ESC-5, ESC-6 y ESC-7, y las acciones del segundo mozo (cobrar, eliminar una solicitud y cerrar la mesa). Cada uno es completo: el comensal entra como
// invitado y se une a la mesa, porque cada corrida es un proceso aparte y no guarda el JWT de la anterior.
import type { Argumentos } from './argumentos';
import { Comensal, enviar, iniciarSesionDelMozo, PETICION } from './cliente';
import type { Mozo, Turno } from './cliente';

/** Lo que deja el cobro de otra tablet (DP-134): es la línea JSON de stdout. */
export interface ResumenDeCobro {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number;
  cobro: { amount: number; amountPaidAntes: string; amountPaidDespues: string; total: string };
}

/** Lo que deja `eliminar-otra-tablet` (DP-162): `tableSessionId` es el de la solicitud si se leyó de T06, si no `null`. */
export interface ResumenDeEliminacion {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number | null;
  requestId: string;
}

/** Lo que deja `confirmar-otra-tablet` (DP-213): `amountPaid` es el de la respuesta de T12. */
export interface ResumenDeConfirmacion {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number;
  requestId: string;
  amountPaid: string;
}

/** Lo que deja `cerrar-otra-tablet` (DP-162). */
export interface ResumenDeCierre {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number;
  closedAt: string;
}

/** Lo que una corrida dejó creado: es la línea JSON de stdout. */
export interface Resumen {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number | null;
  comensales: Array<{ userId: number | null; guestId: string }>;
  orderIds: number[];
  requestId: string | null;
}

const numero = (valor: unknown, campo: string): number => {
  const dato = (valor as Record<string, unknown> | null)?.[campo];
  if (typeof dato !== 'number') {
    throw new Error(`la respuesta no trae ${campo} como número`);
  }
  return dato;
};

/** `POST /auth/guest` y `/join`: el comensal queda con su JWT, su userId y la sesión de la mesa. */
async function entrarYUnirse(turno: Turno, guestId?: string): Promise<Comensal> {
  const comensal = new Comensal(guestId);
  await entrar(turno, comensal);
  await unirse(turno, comensal);
  return comensal;
}

/** `POST /auth/guest`: con un `guestId` dado reusa la fila del invitado (DP-72). */
async function entrar(turno: Turno, comensal: Comensal): Promise<void> {
  await enviar(
    turno,
    comensal,
    { peticion: PETICION.invitado, metodo: 'POST', ruta: '/auth/guest', cuerpo: { guestId: comensal.guestId }, conJwt: false },
    (cuerpo) => {
      const respuesta = cuerpo as { access_token?: unknown; user?: { id?: unknown } } | null;
      if (typeof respuesta?.access_token !== 'string' || typeof respuesta.user?.id !== 'number') {
        throw new Error('/auth/guest no trae access_token y user.id');
      }
      comensal.jwt = respuesta.access_token;
      // El userId se conoce desde acá, pero la línea de /auth/guest lleva null: se asigna después de anotarla.
      return {};
    },
  ).then((cuerpo) => {
    comensal.userId = (cuerpo as { user: { id: number } }).user.id;
  });
}

/** `/join`: el comensal queda en la sesión de la mesa; si ya estaba, no se duplica (DP-74). */
async function unirse(turno: Turno, comensal: Comensal): Promise<void> {
  await enviar(
    turno,
    comensal,
    {
      peticion: PETICION.unirse,
      metodo: 'POST',
      ruta: `/table-sessions/join/restaurant/${turno.restauranteId}/table/${turno.mesa}`,
      cuerpo: { userId: comensal.userId },
      conJwt: false,
    },
    (cuerpo) => ({ tableSessionId: numero(cuerpo, 'id') }),
  );
}

function resumen(turno: Turno, comensales: Comensal[], orderIds: number[], requestId: string | null): Resumen {
  return {
    escenario: turno.escenario,
    restaurantId: turno.restauranteId,
    mesa: turno.mesa,
    tableSessionId: comensales.find((c) => c.tableSessionId !== null)?.tableSessionId ?? null,
    comensales: comensales.map((c) => ({ userId: c.userId, guestId: c.guestId })),
    orderIds,
    requestId,
  };
}

/** Un importe de centavos como texto con 2 decimales, y un decimal como centavos. */
const textoDeCentavos = (centavos: number): string => `${Math.trunc(centavos / 100)}.${String(centavos % 100).padStart(2, '0')}`;
const aCentavos = (texto: unknown): number => Math.round(Number(texto) * 100);

/** T05 del segundo mozo: la sesión activa de la mesa del turno; si la mesa no está ocupada, falla sin mandar nada más. */
async function sesionActivaDeLaMesa(
  turno: Turno,
  mozo: Mozo,
): Promise<{ id: number; total?: unknown; amountPaid?: unknown }> {
  const mesas = await enviar(turno, mozo, {
    peticion: PETICION.mesasActivas,
    metodo: 'GET',
    ruta: `/restaurants/${turno.restauranteId}/tables/active`,
    conJwt: true,
  });
  const mesa = (Array.isArray(mesas) ? mesas : []).find(
    (candidata: { number?: unknown }) => candidata?.number === turno.mesa,
  ) as { activeSession?: { id?: unknown; total?: unknown; amountPaid?: unknown } | null } | undefined;
  const sesion = mesa?.activeSession;
  if (sesion === undefined || sesion === null || typeof sesion.id !== 'number') {
    throw new Error(`la mesa ${turno.mesa} del restaurante ${turno.restauranteId} no está ocupada: T05 no la trae`);
  }
  return sesion as { id: number; total?: unknown; amountPaid?: unknown };
}

/**
 * `eliminar-otra-tablet` (DP-162): el segundo mozo elimina con T13 una solicitud. Lee T06 siempre: con `--solicitud` comprueba que sea de
 * la mesa pedida; sin ella toma la única solicitud de la mesa, y con ninguna o con varias termina sin mandar T13.
 */
async function eliminarDesdeOtraTablet(
  argumentos: Extract<Argumentos, { escenario: 'eliminar-otra-tablet' }>,
  turno: Turno,
  entorno: Record<string, string | undefined>,
): Promise<ResumenDeEliminacion> {
  const mozo = await iniciarSesionDelMozo(turno, entorno);
  let requestId = argumentos.solicitud;
  let tableSessionId: number | null = null;
  const todas = await enviar(turno, mozo, {
    peticion: PETICION.solicitudesDelMozo,
    metodo: 'GET',
    ruta: '/payments/in-person-requests',
    conJwt: true,
  });
  const lista = (Array.isArray(todas) ? todas : []) as Array<{ id?: unknown; tableNumber?: unknown; tableSessionId?: unknown }>;
  const sesionDe = (solicitud: { tableSessionId?: unknown }): number | null => {
    const sesion = Number(solicitud.tableSessionId);
    return Number.isFinite(sesion) ? sesion : null;
  };
  if (requestId === undefined) {
    const deLaMesa = lista.filter((solicitud) => Number(solicitud?.tableNumber) === turno.mesa);
    if (deLaMesa.length === 0) {
      throw new Error(`la mesa ${turno.mesa} no tiene solicitudes de cobro: no hay nada que eliminar`);
    }
    if (deLaMesa.length > 1) {
      throw new Error(
        `la mesa ${turno.mesa} tiene ${deLaMesa.length} solicitudes de cobro (${deLaMesa.map((s) => String(s.id)).join(', ')}): ` +
          'elegí una con --solicitud <id>',
      );
    }
    const [unica] = deLaMesa;
    if (typeof unica.id !== 'string') {
      throw new Error('la solicitud de T06 no trae su id como texto');
    }
    requestId = unica.id;
    tableSessionId = sesionDe(unica);
  } else {
    const dada = lista.find((solicitud) => solicitud?.id === requestId);
    if (dada !== undefined) {
      if (Number(dada.tableNumber) !== turno.mesa) {
        throw new Error(`la solicitud ${requestId} es de la mesa ${String(dada.tableNumber)}, no de la ${turno.mesa}`);
      }
      tableSessionId = sesionDe(dada);
    }
  }
  const eliminada = await enviar(turno, mozo, {
    peticion: PETICION.eliminarSolicitud,
    metodo: 'DELETE',
    ruta: `/payments/in-person-requests/${encodeURIComponent(requestId)}`,
    conJwt: true,
    requestId,
    ...(tableSessionId === null ? {} : { tableSessionId }),
  });
  const restaurantId = (eliminada as { restaurantId?: unknown } | null)?.restaurantId;
  if (typeof restaurantId !== 'string') {
    throw new Error('T13 no trae restaurantId como texto');
  }
  return { escenario: turno.escenario, restaurantId, mesa: turno.mesa, tableSessionId, requestId };
}

/**
 * `confirmar-otra-tablet` (DP-213): el segundo mozo confirma con T12 una solicitud de T06, con el cuerpo que manda la app. No adivina:
 * con `--solicitud` comprueba que sea de la mesa y de T06; sin ella toma la única de la mesa. Sin comensal identificado, no manda T12.
 */
async function confirmarDesdeOtraTablet(
  argumentos: Extract<Argumentos, { escenario: 'confirmar-otra-tablet' }>,
  turno: Turno,
  entorno: Record<string, string | undefined>,
): Promise<ResumenDeConfirmacion> {
  const mozo = await iniciarSesionDelMozo(turno, entorno);
  const todas = await enviar(turno, mozo, {
    peticion: PETICION.solicitudesDelMozo,
    metodo: 'GET',
    ruta: '/payments/in-person-requests',
    conJwt: true,
  });
  type Solicitud = Record<string, unknown>;
  const lista = (Array.isArray(todas) ? todas : []) as Solicitud[];
  let elegida: Solicitud | undefined;
  if (argumentos.solicitud === undefined) {
    const deLaMesa = lista.filter((solicitud) => Number(solicitud?.tableNumber) === turno.mesa);
    if (deLaMesa.length === 0) {
      throw new Error(`la mesa ${turno.mesa} no tiene solicitudes de cobro: no hay nada que confirmar`);
    }
    if (deLaMesa.length > 1) {
      throw new Error(
        `la mesa ${turno.mesa} tiene ${deLaMesa.length} solicitudes de cobro (${deLaMesa.map((s) => String(s.id)).join(', ')}): ` +
          'elegí una con --solicitud <id>',
      );
    }
    [elegida] = deLaMesa;
  } else {
    elegida = lista.find((solicitud) => solicitud?.id === argumentos.solicitud);
    if (elegida === undefined) {
      throw new Error(`la solicitud ${argumentos.solicitud} no está en las solicitudes del restaurante (T06): no se confirma`);
    }
    if (Number(elegida.tableNumber) !== turno.mesa) {
      throw new Error(`la solicitud ${argumentos.solicitud} es de la mesa ${String(elegida.tableNumber)}, no de la ${turno.mesa}`);
    }
  }
  const solicitud = elegida as Solicitud;
  const requestId = solicitud.id;
  if (typeof requestId !== 'string') {
    throw new Error('la solicitud de T06 no trae su id como texto');
  }
  const userId = solicitud.userId;
  if (typeof userId !== 'number' || !Number.isInteger(userId) || userId <= 0) {
    throw new Error(`la solicitud ${requestId} no tiene un comensal identificado (userId ${JSON.stringify(userId)}): no se confirma`);
  }
  const tableSessionId = solicitud.tableSessionId;
  if (typeof tableSessionId !== 'number' || !Number.isInteger(tableSessionId)) {
    throw new Error(`la solicitud ${requestId} no trae tableSessionId como número`);
  }
  const amount = Number(solicitud.amount);
  const noTipAmount = solicitud.noTipAmount === undefined || solicitud.noTipAmount === null ? undefined : Number(solicitud.noTipAmount);
  if (!Number.isFinite(amount) || (noTipAmount !== undefined && !Number.isFinite(noTipAmount)) || typeof solicitud.method !== 'string') {
    throw new Error(`la solicitud ${requestId} no trae amount y method válidos`);
  }
  const cuerpo = await enviar(
    turno,
    mozo,
    {
      peticion: PETICION.confirmarPago,
      metodo: 'POST',
      ruta: `/table-sessions/${tableSessionId}/pay`,
      cuerpo: {
        paymentRequestId: requestId,
        userId,
        amount,
        ...(noTipAmount === undefined ? {} : { noTipAmount }),
        method: solicitud.method,
        prepaid: false,
      },
      conJwt: true,
      monto: amount,
      requestId,
      tableSessionId,
    },
    (respuesta) => {
      if (typeof (respuesta as { amountPaid?: unknown } | null)?.amountPaid !== 'string') {
        throw new Error('T12 no trae amountPaid como texto');
      }
      return {};
    },
  );
  return {
    escenario: turno.escenario,
    restaurantId: turno.restauranteId,
    mesa: turno.mesa,
    tableSessionId,
    requestId,
    amountPaid: (cuerpo as { amountPaid: string }).amountPaid,
  };
}

/** `cerrar-otra-tablet` (DP-162): lee T05 y cierra con T14 la sesión activa de la mesa; manda el JWT aunque T14 no lo pida (O3). */
async function cerrarDesdeOtraTablet(turno: Turno, entorno: Record<string, string | undefined>): Promise<ResumenDeCierre> {
  const mozo = await iniciarSesionDelMozo(turno, entorno);
  const sesion = await sesionActivaDeLaMesa(turno, mozo);
  const cuerpo = await enviar(
    turno,
    mozo,
    {
      peticion: PETICION.cerrarSesion,
      metodo: 'PATCH',
      ruta: `/table-sessions/close/${sesion.id}`,
      conJwt: true,
      tableSessionId: sesion.id,
    },
    (respuesta) => {
      if (typeof (respuesta as { closedAt?: unknown } | null)?.closedAt !== 'string') {
        throw new Error('T14 no trae closedAt');
      }
      return {};
    },
  );
  return {
    escenario: turno.escenario,
    restaurantId: turno.restauranteId,
    mesa: turno.mesa,
    tableSessionId: sesion.id,
    closedAt: (cuerpo as { closedAt: string }).closedAt,
  };
}

/**
 * El cobro de otra tablet (DP-134): inicia sesión como el segundo mozo, lee la mesa en T05 y manda T11 con
 * `amount` = `noTipAmount` = el monto, sin propina. Sin T11 si la mesa no está ocupada o el monto da 0 o menos.
 */
async function cobrarDesdeOtraTablet(
  argumentos: Extract<Argumentos, { escenario: 'cobro-otra-tablet' }>,
  turno: Turno,
  entorno: Record<string, string | undefined>,
): Promise<ResumenDeCobro> {
  const mozo = await iniciarSesionDelMozo(turno, entorno);
  const sesion = await sesionActivaDeLaMesa(turno, mozo);
  const total = aCentavos(sesion.total);
  const pagado = aCentavos(sesion.amountPaid);
  const { tipo, centavos } = argumentos.cobro;
  const aCobrar = tipo === 'monto' ? centavos : tipo === 'dejar-pagado' ? centavos - pagado : total - centavos - pagado;
  if (aCobrar <= 0) {
    throw new Error(
      `el monto a cobrar da ${textoDeCentavos(Math.abs(aCobrar))}${aCobrar < 0 ? ' en contra' : ''}: ` +
        `la mesa ${turno.mesa} ya tiene pagado ${textoDeCentavos(pagado)} de ${textoDeCentavos(total)}`,
    );
  }
  const amount = aCobrar / 100;
  const cuerpo = await enviar(turno, mozo, {
    peticion: PETICION.cobroManual,
    metodo: 'POST',
    ruta: `/table-sessions/${sesion.id}/add-payment`,
    cuerpo: { amount, noTipAmount: amount },
    conJwt: true,
    monto: amount,
    tableSessionId: sesion.id,
  });
  const despues = (cuerpo as { amountPaid?: unknown } | null)?.amountPaid;
  return {
    escenario: turno.escenario,
    restaurantId: turno.restauranteId,
    mesa: turno.mesa,
    tableSessionId: sesion.id,
    cobro: {
      amount,
      amountPaidAntes: textoDeCentavos(pagado),
      amountPaidDespues: typeof despues === 'string' ? despues : textoDeCentavos(pagado + aCobrar),
      total: textoDeCentavos(total),
    },
  };
}

export async function correrEscenario(
  argumentos: Argumentos,
  turno: Turno,
  entorno: Record<string, string | undefined> = {},
): Promise<Resumen | ResumenDeCobro | ResumenDeEliminacion | ResumenDeCierre | ResumenDeConfirmacion> {
  if (argumentos.escenario === 'cobro-otra-tablet') {
    return cobrarDesdeOtraTablet(argumentos, turno, entorno);
  }
  if (argumentos.escenario === 'eliminar-otra-tablet') {
    return eliminarDesdeOtraTablet(argumentos, turno, entorno);
  }
  if (argumentos.escenario === 'confirmar-otra-tablet') {
    return confirmarDesdeOtraTablet(argumentos, turno, entorno);
  }
  if (argumentos.escenario === 'cerrar-otra-tablet') {
    return cerrarDesdeOtraTablet(turno, entorno);
  }

  if (argumentos.escenario === 'esc-7') {
    // Solo cancela un comensal de la sesión del pedido: entra con su invitado y no llama a /join, que con la mesa
    // cerrada abriría una sesión nueva (DP-133). La sesión sale de la respuesta de T09.
    const comensal = new Comensal(argumentos.invitado);
    await entrar(turno, comensal);
    await enviar(
      turno,
      comensal,
      {
        peticion: PETICION.cancelarPedido,
        metodo: 'PUT',
        ruta: `/orders/${argumentos.pedido}/cancel`,
        cuerpo: argumentos.motivo === undefined ? undefined : { reason: argumentos.motivo },
        conJwt: true,
        orderId: argumentos.pedido,
      },
      (cuerpo) => {
        const sesionId = (cuerpo as { tableSessionId?: unknown } | null)?.tableSessionId;
        return typeof sesionId === 'number' ? { tableSessionId: sesionId } : {};
      },
    );
    return resumen(turno, [comensal], [argumentos.pedido], null);
  }

  if (argumentos.escenario === 'esc-1') {
    const comensales: Comensal[] = [];
    for (let i = 0; i < argumentos.comensales; i += 1) {
      comensales.push(await entrarYUnirse(turno));
    }
    return resumen(turno, comensales, [], null);
  }

  const comensal = await entrarYUnirse(turno, argumentos.invitado);

  if (argumentos.escenario === 'esc-4') {
    // ESC-4: el comensal pide ayuda al mozo (PUT request-help, sin body).
    await enviar(turno, comensal, {
      peticion: PETICION.pedirAyuda,
      metodo: 'PUT',
      ruta: `/table-sessions/${comensal.tableSessionId}/request-help`,
      conJwt: true,
    });
    return resumen(turno, [comensal], [], null);
  }

  if (argumentos.escenario === 'esc-2') {
    const orderIds: number[] = [];
    for (let i = 0; i < argumentos.pedidos; i += 1) {
      const pedido = await enviar(
        turno,
        comensal,
        {
          peticion: PETICION.crearPedido,
          metodo: 'POST',
          ruta: '/orders',
          cuerpo: {
            tableSessionId: comensal.tableSessionId,
            items: argumentos.productos.map(({ productId, quantity }) => ({ productId, quantity })),
          },
          conJwt: true,
        },
        (cuerpo) => ({ orderId: numero(cuerpo, 'id') }),
      );
      const orderId = numero(pedido, 'id');
      await enviar(turno, comensal, {
        peticion: PETICION.confirmarPedido,
        metodo: 'PUT',
        ruta: `/orders/${orderId}/confirm`,
        conJwt: true,
        orderId,
      });
      orderIds.push(orderId);
    }
    return resumen(turno, [comensal], orderIds, null);
  }

  // esc-5 y esc-6: amount = monto + propina, noTipAmount = monto. No manda `prepaid`. esc-6 manda `userId: "guest"` (DP-161).
  const amount = argumentos.monto + argumentos.propina;
  const solicitud: Record<string, unknown> = {
    userId: argumentos.escenario === 'esc-6' ? 'guest' : comensal.userId,
    userName: `Invitado ${comensal.guestId.slice(0, 8)}`,
    restaurantId: turno.restauranteId,
    tableNumber: turno.mesa,
    tableSessionId: comensal.tableSessionId,
    amount,
    noTipAmount: argumentos.monto,
    method: argumentos.metodo,
  };
  if (argumentos.pedidosCubiertos.length > 0) {
    solicitud.orderIds = argumentos.pedidosCubiertos;
  }
  if (argumentos.lineasCubiertas.length > 0) {
    solicitud.lineItemIds = argumentos.lineasCubiertas;
  }
  let requestId: string | null = null;
  await enviar(
    turno,
    comensal,
    { peticion: PETICION.pedirCobro, metodo: 'POST', ruta: '/payments/in-person-request', cuerpo: solicitud, conJwt: true, monto: amount },
    (cuerpo) => {
      const id = (cuerpo as { id?: unknown } | null)?.id;
      if (typeof id !== 'string') {
        throw new Error('la respuesta no trae el id de la solicitud');
      }
      requestId = id;
      return { requestId: id };
    },
  );
  return resumen(turno, [comensal], [], requestId);
}
