import { BadRequestException, Body, Controller, Get, Param, Patch, Post, Put, Req, UseGuards } from '@nestjs/common';
import {
  ApiBearerAuth,
  ApiBody,
  ApiCreatedResponse,
  ApiOkResponse,
  ApiOperation,
  ApiParam,
  ApiResponse,
  ApiTags,
} from '@nestjs/swagger';
import { JwtAuthGuard } from '../guards/auth/jwt-auth.guard';
import { Roles } from '../guards/roles/roles.decorator';
import { ErrorHttp } from '../openapi/error-http';
import type { User } from '../users/user.entity';
import { CobroManualDto, ConfirmacionDePagoDto, JoinDto, PagoDeSesion, SesionDeJoin, SesionSinRelaciones } from './dto';
import { TableSessionsService } from './table-sessions.service';

@ApiTags('table-sessions')
@Controller('table-sessions')
export class TableSessionsController {
  constructor(private readonly sesiones: TableSessionsService) {}

  /** `/join` (DP-74). Sin guard, como en el contexto. */
  @Post('join/restaurant/:restaurantId/table/:tableNumber')
  @ApiOperation({
    summary: 'El comensal se une a la mesa (DP-74)',
    description:
      'Sin guard. Con la mesa libre abre la table_session y la deja ocupada; con la mesa ocupada suma al comensal a la ' +
      'sesión activa sin duplicarlo. Solo se unen comensales: un userId con otro rol o con restaurante da 403. Bloquea la fila de la mesa en una transacción. Responde con la sesión y sus users.',
  })
  @ApiParam({ name: 'restaurantId', type: 'string', description: 'Uuid del restaurante.' })
  @ApiParam({ name: 'tableNumber', type: 'integer', description: 'Número de la mesa en el restaurante.' })
  @ApiBody({ type: JoinDto })
  @ApiCreatedResponse({ type: SesionDeJoin })
  @ApiResponse({ status: 400, description: 'Body sin userId entero.', type: ErrorHttp })
  @ApiResponse({ status: 403, description: 'El usuario no es un comensal (rol user y sin restaurante), DP-83.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'Restaurante, mesa o usuario inexistente.', type: ErrorHttp })
  unirse(
    @Param('restaurantId') restaurantId: string,
    @Param('tableNumber') numeroDeMesa: string,
    @Body() cuerpo: JoinDto,
  ): Promise<SesionDeJoin> {
    return this.sesiones.unirse(restaurantId, numeroDeMesa, cuerpo?.userId);
  }

  /**
   * T07 (DP-82). O2, reproducido a propósito (DP-50): `@Roles` sin `RolesGuard` y sin chequeo de restaurante, así que
   * cualquier JWT válido (un invitado, un mozo de otro restaurante) lee los pagos de cualquier sesión. No es un fallo
   * de la réplica: la app lo rodea (C10) y SEG-c2 lo comprueba en TK-13.
   */
  @Get(':id/payments')
  @UseGuards(JwtAuthGuard)
  @Roles('admin', 'waiter', 'backoffice')
  @ApiBearerAuth()
  @ApiOperation({
    summary: 'Pagos de la sesión (T07)',
    description:
      'Los payment de la sesión por createdAt e id ascendente, cada uno con su user y el restaurant del user (null en ' +
      'los pagos manuales). Sin pagos o con una sesión que no existe, []. Reproduce O2 a propósito (DP-50): sin ' +
      'RolesGuard ni chequeo de restaurante.',
  })
  @ApiParam({ name: 'id', type: 'integer' })
  @ApiOkResponse({ type: [PagoDeSesion] })
  @ApiResponse({ status: 400, description: 'El id no es un entero.', type: ErrorHttp })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  pagos(@Param('id') id: string): Promise<PagoDeSesion[]> {
    if (!/^\d+$/.test(id) || !Number.isSafeInteger(Number(id))) {
      throw new BadRequestException('El id de la sesión tiene que ser un entero');
    }
    return this.sesiones.pagosDe(Number(id));
  }

  /**
   * T11 (DP-127). O2, reproducido a propósito (DP-50): `@Roles` sin `RolesGuard` y sin chequeo de restaurante, así que
   * cualquier JWT válido cobra en cualquier sesión.
   */
  @Post(':id/add-payment')
  @UseGuards(JwtAuthGuard)
  @Roles('admin', 'waiter', 'backoffice')
  @ApiBearerAuth()
  @ApiOperation({
    summary: 'Cobro manual del mozo (T11, DP-127)',
    description:
      'amountPaid += noTipAmount y tips += amount - noTipAmount, con un payment en efectivo (UYU, sin usuario). 400 si ' +
      'amountPaid + noTipAmount supera total. Si la sesión queda saldada, marca los pedidos como pagados y borra sus ' +
      'solicitudes de Redis, sin evento (DP-128). Reproduce O2 a propósito: sin RolesGuard ni chequeo de restaurante.',
  })
  @ApiParam({ name: 'id', type: 'integer' })
  @ApiBody({ type: CobroManualDto })
  @ApiCreatedResponse({ type: SesionSinRelaciones })
  @ApiResponse({ status: 400, description: 'Id o cuerpo inválidos, o el cobro supera el saldo.', type: ErrorHttp })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'La sesión no existe.', type: ErrorHttp })
  @ApiResponse({ status: 409, description: 'La sesión está cerrada.', type: ErrorHttp })
  cobrar(@Param('id') id: string, @Body() cuerpo: unknown): Promise<SesionSinRelaciones> {
    return this.sesiones.cobroManual(id, cuerpo);
  }

  /**
   * T12 (DP-155 a DP-158). O2 a propósito (DP-50): `@Roles` sin `RolesGuard` y sin chequeo de restaurante. C11 a
   * propósito: con `Number(userId)` NaN escribe los montos y responde 400.
   */
  @Post(':id/pay')
  @UseGuards(JwtAuthGuard)
  @Roles('admin', 'waiter', 'backoffice')
  @ApiBearerAuth()
  @ApiOperation({
    summary: 'Confirma una solicitud de cobro (T12, DP-155)',
    description:
      'amountPaid += noTipAmount y tips += amount - noTipAmount, con un payment (method, prepaid y userId del cuerpo). ' +
      'Si la sesión queda saldada marca los pedidos y, con prepaid falso, borra las solicitudes de la sesión; siempre ' +
      'borra la solicitud paymentRequestId, sin evento y sin comprobar que existía (RA-5). Reproduce O2 a propósito: ' +
      'sin RolesGuard ni chequeo de restaurante. Reproduce C11 a propósito: con userId no numérico ("guest") escribe ' +
      'amountPaid y tips y responde 400, sin payment, sin marcar pedidos y sin borrar la solicitud (DP-156).',
  })
  @ApiParam({ name: 'id', type: 'integer' })
  @ApiBody({ type: ConfirmacionDePagoDto })
  @ApiCreatedResponse({ type: SesionSinRelaciones })
  @ApiResponse({ status: 400, description: 'Id o cuerpo inválidos, monto mayor que el total, userId inválido, o C11.', type: ErrorHttp })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'La sesión no existe.', type: ErrorHttp })
  @ApiResponse({ status: 409, description: 'La sesión está cerrada.', type: ErrorHttp })
  pagar(@Param('id') id: string, @Body() cuerpo: unknown): Promise<SesionSinRelaciones> {
    return this.sesiones.confirmarSolicitud(id, cuerpo);
  }

  /** T14 (DP-129). O3, reproducido a propósito (DP-50): sin guard. */
  @Patch('close/:id')
  @ApiOperation({
    summary: 'Cierra la sesión y libera la mesa (T14, DP-129)',
    description:
      'Sin guard (O3, a propósito). Fija closedAt, deja la mesa libre aunque tenga otra sesión activa (C13) y borra ' +
      'las solicitudes de la sesión en Redis, sin evento (C9). Volver a cerrar reescribe closedAt.',
  })
  @ApiParam({ name: 'id', type: 'integer' })
  @ApiOkResponse({ type: SesionSinRelaciones })
  @ApiResponse({ status: 400, description: 'El id no es un entero.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'La sesión no existe.', type: ErrorHttp })
  cerrar(@Param('id') id: string): Promise<SesionSinRelaciones> {
    return this.sesiones.cerrar(id);
  }

  /** DP-130. J, sin body. */
  @Put(':id/request-help')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({
    summary: 'Pide ayuda al mozo (DP-130)',
    description: 'Sin body. requestingHelp pasa a true y ningún endpoint lo vuelve a false (O1). Volver a pedirlo no cambia nada.',
  })
  @ApiParam({ name: 'id', type: 'integer' })
  @ApiOkResponse({ type: SesionSinRelaciones })
  @ApiResponse({ status: 400, description: 'El id no es un entero.', type: ErrorHttp })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  @ApiResponse({ status: 403, description: 'El usuario no está en la sesión.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'La sesión no existe.', type: ErrorHttp })
  @ApiResponse({ status: 409, description: 'La sesión está cerrada.', type: ErrorHttp })
  pedirAyuda(@Req() peticion: { user: User }, @Param('id') id: string): Promise<SesionSinRelaciones> {
    return this.sesiones.pedirAyuda(peticion.user, id);
  }
}
