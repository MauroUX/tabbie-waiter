import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
  Injectable,
  Logger,
  NotFoundException,
} from '@nestjs/common';
import { InjectDataSource } from '@nestjs/typeorm';
import { DataSource, EntityManager } from 'typeorm';
import { Payment } from '../payments/payment.entity';
import { PaymentsService } from '../payments/payments.service';
import { Restaurant } from '../restaurants/restaurant.entity';
import { Table } from '../tables/table.entity';
import { TableSession } from './table-session.entity';

const ahoraSinFraccion = (): Date => new Date(Math.floor(Date.now() / 1000) * 1000);

/** Un decimal a centavos enteros, o null si no es un número finito con 2 decimales como máximo. */
function aCentavos(valor: unknown): number | null {
  if (typeof valor !== 'number' || !Number.isFinite(valor)) {
    return null;
  }
  const centavos = Math.round(valor * 100);
  return Math.abs(valor * 100 - centavos) < 1e-6 ? centavos : null;
}
/** El tope de una columna `decimal(10,2)`: 99999999.99, en centavos (DP-138). */
const MAXIMO_EN_CENTAVOS = 9_999_999_999;
const centavosATexto = (centavos: number): string => `${Math.trunc(centavos / 100)}.${String(centavos % 100).padStart(2, '0')}`;
const textoACentavos = (texto: string): number => Math.round(Number(texto) * 100);

const leerIdDeSesion = (idCrudo: string): number => {
  if (!/^\d+$/.test(idCrudo) || !Number.isSafeInteger(Number(idCrudo))) {
    throw new BadRequestException('El id de la sesión tiene que ser un entero');
  }
  return Number(idCrudo);
};

@Injectable()
export class TableSessionsService {
  private readonly registro = new Logger(TableSessionsService.name);

  constructor(
    @InjectDataSource() private readonly origen: DataSource,
    private readonly pagos: PaymentsService,
  ) {}

  /**
   * `/join` (DP-74): suma al comensal a la sesión activa de la mesa, o abre una si está libre.
   * Todo en una transacción con la fila de la mesa bloqueada como primera sentencia (D9): dos comensales a la vez
   * no abren dos sesiones, y el mismo comensal dos veces no se duplica. Solo se unen comensales (DP-83).
   */
  async unirse(restaurantId: string, numeroDeMesa: string, userId: unknown): Promise<TableSession> {
    if (typeof userId !== 'number' || !Number.isInteger(userId)) {
      throw new BadRequestException('userId es obligatorio y tiene que ser un entero');
    }
    if (!/^\d+$/.test(numeroDeMesa) || !Number.isSafeInteger(Number(numeroDeMesa))) {
      throw new BadRequestException('El número de mesa tiene que ser un entero');
    }
    const numero = Number(numeroDeMesa);

    const sesionId = await this.origen.transaction(async (manager) => {
      // D9: la primera sentencia bloquea la fila de la mesa. MySQL corre en REPEATABLE READ: la primera lectura normal
      // fija la foto de la transacción, así que un bloqueo que llega después no vería lo que otro /join confirmó.
      const [mesa] = (await manager.query(
        'SELECT id, isBusy, activeSessionId FROM `table` WHERE restaurantId = ? AND number = ? FOR UPDATE',
        [restaurantId, numero],
      )) as Array<{ id: number; isBusy: number; activeSessionId: number | null }>;
      if (mesa === undefined) {
        const restaurante = await manager.findOne(Restaurant, { where: { id: restaurantId } });
        if (restaurante === null) {
          throw new NotFoundException(`No existe el restaurante ${restaurantId}`);
        }
        throw new NotFoundException(`No existe la mesa ${numero} en el restaurante ${restaurantId}`);
      }
      const [usuario] = (await manager.query('SELECT role, restaurantId FROM `user` WHERE id = ?', [userId])) as Array<{
        role: string;
        restaurantId: string | null;
      }>;
      if (usuario === undefined) {
        throw new NotFoundException(`No existe el usuario ${userId}`);
      }
      // DP-83: solo se unen comensales (rol user y sin restaurante). Sin datos del usuario en el mensaje, sin tocar la mesa.
      if (usuario.role !== 'user' || usuario.restaurantId !== null) {
        throw new ForbiddenException('Solo se unen a una mesa los comensales: el usuario no es un comensal');
      }

      let sesionId = await this.sesionActiva(manager, mesa);
      if (sesionId === null) {
        const sesion = await manager.save(TableSession, manager.create(TableSession, { tableId: mesa.id }));
        sesionId = sesion.id;
        await manager.update(Table, { id: mesa.id }, { isBusy: true, activeSessionId: sesionId });
      }
      // Sin duplicar al comensal: la lectura bloquea, y con la mesa bloqueada nadie más inserta en esta sesión.
      const filas: unknown[] = await manager.query(
        'SELECT 1 FROM `table_session_users_user` WHERE `tableSessionId` = ? AND `userId` = ? FOR UPDATE',
        [sesionId, userId],
      );
      if (filas.length === 0) {
        await manager.createQueryBuilder().relation(TableSession, 'users').of(sesionId).add(userId);
      }
      return sesionId;
    });

    return this.origen.manager.findOneOrFail(TableSession, {
      where: { id: sesionId },
      relations: { users: { restaurant: true } },
      order: { users: { id: 'ASC' } },
    });
  }

  /** Valida el cuerpo de T11 y T12 (DP-127, DP-155): `amount` y `noTipAmount` en centavos. */
  private leerMontos(cuerpo: unknown): { monto: number; sinPropina: number; crudo: Record<string, unknown> } {
    if (typeof cuerpo !== 'object' || cuerpo === null || Array.isArray(cuerpo)) {
      throw new BadRequestException('El body tiene que ser un objeto con amount y noTipAmount');
    }
    const crudo = cuerpo as Record<string, unknown>;
    const monto = aCentavos(crudo.amount);
    if (monto === null || monto <= 0 || monto > MAXIMO_EN_CENTAVOS) {
      throw new BadRequestException(
        'amount tiene que ser un número mayor que 0, con 2 decimales como máximo y no más de 99999999.99',
      );
    }
    const sinPropina = crudo.noTipAmount === undefined || crudo.noTipAmount === null ? monto : aCentavos(crudo.noTipAmount);
    if (sinPropina === null || sinPropina < 0 || sinPropina > monto) {
      throw new BadRequestException('noTipAmount tiene que ser un número entre 0 y amount, con 2 decimales como máximo');
    }
    return { monto, sinPropina, crudo };
  }

  /**
   * Lo que comparten T11 y T12 dentro de la transacción (D9, DP-139): bloquea primero los pedidos y después la sesión,
   * valida contra el total (el tope es el total, no el saldo: DP-138, 0007, RA-5) y suma `amountPaid` y `tips`.
   */
  private async sumarMontos(manager: EntityManager, sesionId: number, monto: number, sinPropina: number): Promise<number> {
    await manager.query('SELECT id FROM `order` WHERE tableSessionId = ? ORDER BY id FOR UPDATE', [sesionId]);
    const [sesion] = (await manager.query(
      'SELECT id, tableId, total, amountPaid, tips, closedAt FROM `table_session` WHERE id = ? FOR UPDATE',
      [sesionId],
    )) as Array<{ id: number; tableId: number; total: string; amountPaid: string; tips: string; closedAt: Date | null }>;
    if (sesion === undefined) {
      throw new NotFoundException(`No existe la sesión ${sesionId}`);
    }
    if (sesion.closedAt !== null) {
      throw new ConflictException(`La sesión ${sesionId} está cerrada`);
    }
    const total = textoACentavos(sesion.total);
    if (sinPropina > total) {
      throw new BadRequestException(`noTipAmount supera el total de la sesión ${sesionId}`);
    }
    const pagado = textoACentavos(sesion.amountPaid) + sinPropina;
    const propinas = textoACentavos(sesion.tips) + (monto - sinPropina);
    if (pagado > MAXIMO_EN_CENTAVOS || propinas > MAXIMO_EN_CENTAVOS) {
      throw new BadRequestException(`El cobro deja amountPaid o tips fuera del rango de la sesión ${sesionId}`);
    }
    await manager.query('UPDATE `table_session` SET amountPaid = ?, tips = ? WHERE id = ?', [
      centavosATexto(pagado),
      centavosATexto(propinas),
      sesionId,
    ]);
    return sesion.tableId;
  }

  /** `POST /table-sessions/:id/add-payment` (T11, DP-127): un cobro en efectivo del mozo, con la sesión bloqueada. */
  async cobroManual(idCrudo: string, cuerpo: unknown): Promise<TableSession> {
    const sesionId = leerIdDeSesion(idCrudo);
    const { monto, sinPropina } = this.leerMontos(cuerpo);

    const { saldada, restauranteId } = await this.origen.transaction(async (manager) => {
      const mesaId = await this.sumarMontos(manager, sesionId, monto, sinPropina);
      await manager.insert(Payment, {
        sessionId: sesionId,
        amount: centavosATexto(monto),
        currency: 'UYU',
        method: 'cash',
        prepaid: false,
        userId: null,
      });
      const saldada = await this.saldarSiCorresponde(manager, sesionId);
      return { saldada, restauranteId: saldada ? await this.restauranteDe(manager, mesaId) : null };
    });

    if (saldada && restauranteId !== null) {
      await this.borrarSolicitudesSinFallar(restauranteId, sesionId);
    }
    return this.leerSesion(sesionId);
  }

  /**
   * `POST /table-sessions/:id/pay` (T12, DP-155 a DP-158). O2 y C11 a propósito (DP-50): con `Number(userId)` NaN la
   * transacción escribe `amountPaid` y `tips`, hace commit y después responde 400, sin `payment`, sin marcar pedidos
   * y sin borrar la solicitud (DP-156). Confirmar no revisa que la solicitud siga existiendo (RA-5, DP-157).
   */
  async confirmarSolicitud(idCrudo: string, cuerpo: unknown): Promise<TableSession> {
    const sesionId = leerIdDeSesion(idCrudo);
    const { monto, sinPropina, crudo } = this.leerMontos(cuerpo);
    const solicitudId = crudo.paymentRequestId;
    if (typeof solicitudId !== 'string' || solicitudId.trim() === '') {
      throw new BadRequestException('paymentRequestId es obligatorio y tiene que ser un texto no vacío');
    }
    if (crudo.method !== undefined && crudo.method !== null && typeof crudo.method !== 'string') {
      throw new BadRequestException('method tiene que ser un texto');
    }
    if (crudo.prepaid !== undefined && crudo.prepaid !== null && typeof crudo.prepaid !== 'boolean') {
      throw new BadRequestException('prepaid tiene que ser un booleano');
    }
    const metodo = typeof crudo.method === 'string' ? crudo.method : null;
    const prepago = crudo.prepaid === true;

    // C11: Number(undefined) y Number("guest") son NaN. Un número que no es NaN tiene que ser de un usuario (DP-155).
    // Un userId presente que no es número ni texto (true, arreglos, objetos, null) se rechaza sin escribir nada.
    if (crudo.userId !== undefined && typeof crudo.userId !== 'number' && typeof crudo.userId !== 'string') {
      throw new BadRequestException('userId tiene que ser un número o un texto');
    }
    const numero = Number(crudo.userId);
    const conUsuario = !Number.isNaN(numero);
    if (conUsuario) {
      if (!Number.isSafeInteger(numero) || numero <= 0) {
        throw new BadRequestException('userId tiene que ser un entero positivo de un usuario existente');
      }
      const existe: unknown[] = await this.origen.manager.query('SELECT 1 FROM `user` WHERE id = ?', [numero]);
      if (existe.length === 0) {
        throw new BadRequestException('userId no es de ningún usuario');
      }
    }

    const { saldada, restauranteId } = await this.origen.transaction(async (manager) => {
      const mesaId = await this.sumarMontos(manager, sesionId, monto, sinPropina);
      if (!conUsuario) {
        return { saldada: false, restauranteId: null };
      }
      await manager.insert(Payment, {
        sessionId: sesionId,
        amount: centavosATexto(monto),
        currency: 'UYU',
        method: metodo,
        prepaid: prepago,
        userId: numero,
      });
      const saldada = await this.saldarSiCorresponde(manager, sesionId);
      return { saldada, restauranteId: await this.restauranteDe(manager, mesaId) };
    });

    if (!conUsuario) {
      throw new BadRequestException('userId no es un número: los montos ya quedaron escritos (C11)');
    }
    if (restauranteId !== null) {
      if (saldada && !prepago) {
        await this.borrarSolicitudesSinFallar(restauranteId, sesionId);
      }
      try {
        await this.pagos.borrarSolicitud(restauranteId, solicitudId);
      } catch (error) {
        const mensaje = error instanceof Error ? error.message : String(error);
        this.registro.error(`No se borró la solicitud confirmada de la sesión ${sesionId}: ${mensaje}`);
      }
    }
    return this.leerSesion(sesionId);
  }

  /** DP-139: el commit ya pasó; si Redis falla se anota (sin datos de las solicitudes) y se responde con éxito. */
  private async borrarSolicitudesSinFallar(restauranteId: string, sesionId: number): Promise<void> {
    try {
      await this.pagos.borrarSolicitudesDeSesion(restauranteId, sesionId);
    } catch (error) {
      const mensaje = error instanceof Error ? error.message : String(error);
      this.registro.error(`No se borraron las solicitudes de cobro de la sesión ${sesionId}: ${mensaje}`);
    }
  }

  /**
   * DP-128: si `amountPaid >= total - 0.01` (sección 4), marca isPaid y paidAt en los pedidos confirmed e in_kitchen
   * sin pagar. Devuelve si la sesión quedó saldada; quien la llame borra las solicitudes con
   * `PaymentsService.borrarSolicitudesDeSesion` después del commit. La usa T11 y, en TK-13, T12.
   */
  async saldarSiCorresponde(manager: EntityManager, sesionId: number): Promise<boolean> {
    const [sesion] = (await manager.query('SELECT total, amountPaid FROM `table_session` WHERE id = ?', [sesionId])) as Array<{
      total: string;
      amountPaid: string;
    }>;
    if (sesion === undefined || textoACentavos(sesion.amountPaid) < textoACentavos(sesion.total) - 1) {
      return false;
    }
    await manager.query(
      "UPDATE `order` SET isPaid = 1, paidAt = ? WHERE tableSessionId = ? AND status IN ('confirmed', 'in_kitchen') AND isPaid = 0",
      [ahoraSinFraccion(), sesionId],
    );
    return true;
  }

  /** `PATCH /table-sessions/close/:id` (T14, DP-129). Sin guard (O3). Reescribe closedAt si ya estaba cerrada (C13). */
  async cerrar(idCrudo: string): Promise<TableSession> {
    const sesionId = leerIdDeSesion(idCrudo);
    const restauranteId = await this.origen.transaction(async (manager) => {
      const [sesion] = (await manager.query('SELECT id, tableId FROM `table_session` WHERE id = ? FOR UPDATE', [sesionId])) as Array<{
        id: number;
        tableId: number;
      }>;
      if (sesion === undefined) {
        throw new NotFoundException(`No existe la sesión ${sesionId}`);
      }
      await manager.query('UPDATE `table_session` SET closedAt = ? WHERE id = ?', [ahoraSinFraccion(), sesionId]);
      // C13: libera la mesa aunque tenga otra sesión activa.
      await manager.query('UPDATE `table` SET isBusy = 0, activeSessionId = NULL WHERE id = ?', [sesion.tableId]);
      return this.restauranteDe(manager, sesion.tableId);
    });
    if (restauranteId !== null) {
      await this.borrarSolicitudesSinFallar(restauranteId, sesionId);
    }
    return this.leerSesion(sesionId);
  }

  /** `PUT /table-sessions/:id/request-help` (DP-130): requestingHelp en true; nada lo vuelve a false (O1). */
  async pedirAyuda(usuario: { id: number }, idCrudo: string): Promise<TableSession> {
    const sesionId = leerIdDeSesion(idCrudo);
    const sesion = await this.origen.manager.findOne(TableSession, { where: { id: sesionId } });
    if (sesion === null) {
      throw new NotFoundException(`No existe la sesión ${sesionId}`);
    }
    if (sesion.closedAt !== null) {
      throw new ConflictException(`La sesión ${sesionId} está cerrada`);
    }
    const filas: unknown[] = await this.origen.manager.query(
      'SELECT 1 FROM `table_session_users_user` WHERE `tableSessionId` = ? AND `userId` = ?',
      [sesionId, usuario.id],
    );
    if (filas.length === 0) {
      throw new ForbiddenException('El usuario no está en la sesión');
    }
    await this.origen.manager.query('UPDATE `table_session` SET requestingHelp = 1 WHERE id = ?', [sesionId]);
    return this.leerSesion(sesionId);
  }

  private leerSesion(sesionId: number): Promise<TableSession> {
    return this.origen.manager.findOneOrFail(TableSession, { where: { id: sesionId } });
  }

  private async restauranteDe(manager: EntityManager, mesaId: number): Promise<string | null> {
    const [mesa] = (await manager.query('SELECT restaurantId FROM `table` WHERE id = ?', [mesaId])) as Array<{
      restaurantId: string | null;
    }>;
    return mesa?.restaurantId ?? null;
  }

  /** T07 (DP-82): los pagos de la sesión por `createdAt` e `id` ascendente, con su `user` y el `restaurant` del user. */
  pagosDe(sesionId: number): Promise<Payment[]> {
    return this.origen.manager.find(Payment, {
      where: { sessionId: sesionId },
      relations: { user: { restaurant: true } },
      order: { createdAt: 'ASC', id: 'ASC' },
    });
  }

  /** El id de la sesión a la que apunta `activeSessionId`, si la mesa está ocupada y esa sesión sigue abierta (lectura con bloqueo). */
  private async sesionActiva(
    manager: EntityManager,
    mesa: { isBusy: number; activeSessionId: number | null },
  ): Promise<number | null> {
    if (!mesa.isBusy || mesa.activeSessionId === null) {
      return null;
    }
    const [sesion] = (await manager.query('SELECT id, closedAt FROM `table_session` WHERE id = ? FOR UPDATE', [
      mesa.activeSessionId,
    ])) as Array<{ id: number; closedAt: Date | null }>;
    return sesion !== undefined && sesion.closedAt === null ? sesion.id : null;
  }
}
