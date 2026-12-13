import { ApiProperty } from '@nestjs/swagger';
import { User } from '../users/user.entity';

const DECIMAL = 'decimal(10,2): llega como string.';

export class JoinDto {
  @ApiProperty({ type: 'integer', description: 'El user.id que devolvió /auth/guest.' })
  userId: number;
}

/** Un `payment` de la sesión (T07, DP-82): sus columnas y `user` con su `restaurant` (`null` en los pagos manuales, C10). */
export class PagoDeSesion {
  @ApiProperty({ type: 'integer' })
  id: number;

  @ApiProperty({ type: 'integer' })
  sessionId: number;

  @ApiProperty({ type: 'string', description: DECIMAL })
  amount: string;

  @ApiProperty({ type: 'string' })
  currency: string;

  @ApiProperty({ type: 'string', nullable: true })
  method: string | null;

  @ApiProperty({ type: 'string', format: 'date-time' })
  createdAt: Date;

  @ApiProperty({ type: 'boolean' })
  prepaid: boolean;

  @ApiProperty({ type: 'integer', nullable: true })
  userId: number | null;

  @ApiProperty({ type: () => User, nullable: true })
  user: User | null;
}

/** La sesión que devuelve /join: las columnas de `table_session` y sus `users`, cada uno con su `restaurant`. */
export class SesionDeJoin {
  @ApiProperty({ type: 'integer' })
  id: number;

  @ApiProperty({ type: 'integer' })
  tableId: number;

  @ApiProperty({ type: 'string', description: DECIMAL })
  amountPaid: string;

  @ApiProperty({ type: 'string', description: DECIMAL })
  tips: string;

  @ApiProperty({ type: 'string', description: DECIMAL })
  total: string;

  @ApiProperty({ type: 'boolean' })
  requestingHelp: boolean;

  @ApiProperty({ type: 'string', format: 'date-time' })
  createdAt: Date;

  @ApiProperty({ type: 'string', format: 'date-time', nullable: true })
  closedAt: Date | null;

  @ApiProperty({ type: () => [User] })
  users: User[];
}

export class CobroManualDto {
  @ApiProperty({ type: 'number', description: 'Monto cobrado, con propina. Mayor que 0, con 2 decimales como máximo.' })
  amount: number;

  @ApiProperty({
    type: 'number',
    required: false,
    description: 'La parte sin propina: entre 0 y amount, con 2 decimales como máximo. Si falta, vale amount.',
  })
  noTipAmount?: number;
}

/** El cuerpo de T12 (DP-155, DP-158): diez campos; `sessionId`, `order`, `orderIds` y `lineItemIds` se aceptan y no se usan. */
export class ConfirmacionDePagoDto {
  @ApiProperty({ type: 'string', description: 'El id de la solicitud confirmada: texto no vacío.' })
  paymentRequestId: string;

  @ApiProperty({ type: 'integer', required: false, description: 'Se acepta y no se usa (DP-158): la sesión es la de la ruta.' })
  sessionId?: number;

  @ApiProperty({
    oneOf: [{ type: 'integer' }, { type: 'string' }],
    description:
      'user.id del comensal. Un entero positivo de un usuario existente; si Number(userId) es NaN ("guest", o falta), ' +
      'T12 escribe los montos y responde 400 (C11, a propósito: DP-50, DP-156). Un valor que no es número ni texto ' +
      '(true, arreglo, objeto, null) responde 400 sin escribir nada (DP-155).',
  })
  userId: number | string;

  @ApiProperty({ type: 'number', description: 'Monto con propina. Mayor que 0, con 2 decimales como máximo.' })
  amount: number;

  @ApiProperty({ type: 'number', required: false, description: 'La parte sin propina: entre 0 y amount. Si falta, vale amount.' })
  noTipAmount?: number;

  @ApiProperty({ type: 'string', required: false, description: 'Se guarda tal cual, sin validar el valor (POS, Cash, Mercadopago…).' })
  method?: string;

  @ApiProperty({ type: 'boolean', required: false, description: 'Si falta, falso. Con true, no se borran las otras solicitudes de la sesión.' })
  prepaid?: boolean;

  @ApiProperty({ type: 'object', required: false, additionalProperties: true, description: 'Se acepta y no se usa (DP-158).' })
  order?: Record<string, unknown>;

  @ApiProperty({ type: [Number], required: false, description: 'Se acepta y no se usa (DP-158).' })
  orderIds?: number[];

  @ApiProperty({ type: [Number], required: false, description: 'Se acepta y no se usa (DP-158).' })
  lineItemIds?: number[];
}

/** La sesión sin relaciones (DP-127, DP-129, DP-130): las columnas de `table_session`, sin `users` ni `orders`. */
export class SesionSinRelaciones {
  @ApiProperty({ type: 'integer' })
  id: number;

  @ApiProperty({ type: 'integer' })
  tableId: number;

  @ApiProperty({ type: 'string', description: DECIMAL })
  amountPaid: string;

  @ApiProperty({ type: 'string', description: DECIMAL })
  tips: string;

  @ApiProperty({ type: 'string', description: DECIMAL })
  total: string;

  @ApiProperty({ type: 'boolean' })
  requestingHelp: boolean;

  @ApiProperty({ type: 'string', format: 'date-time' })
  createdAt: Date;

  @ApiProperty({ type: 'string', format: 'date-time', nullable: true })
  closedAt: Date | null;
}
