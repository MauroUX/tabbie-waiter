import { Body, Controller, Param, Post, Put, Req, UseGuards } from '@nestjs/common';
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
import { RolesGuard } from '../guards/roles/roles.guard';
import { ErrorHttp } from '../openapi/error-http';
import type { User } from '../users/user.entity';
import { CancelarPedidoDto, CrearPedidoDto, PedidoDeRespuesta } from './dto';
import { OrdersService } from './orders.service';

@ApiTags('orders')
@ApiBearerAuth()
@Controller('orders')
export class OrdersController {
  constructor(private readonly pedidos: OrdersService) {}

  /** DP-75. J, sin roles. */
  @Post()
  @UseGuards(JwtAuthGuard)
  @ApiOperation({
    summary: 'El comensal crea un pedido pending (DP-75)',
    description:
      'J, sin roles. El userId sale del JWT y el restaurantId, de la mesa de la sesión. Un pedido pending no aparece ' +
      'en T05 ni cuenta en table_session.total.',
  })
  @ApiBody({ type: CrearPedidoDto })
  @ApiCreatedResponse({ type: PedidoDeRespuesta })
  @ApiResponse({ status: 400, description: 'Cuerpo inválido, producto, opción o valor que no corresponden.', type: ErrorHttp })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  @ApiResponse({ status: 403, description: 'El usuario no está en la sesión.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'La sesión no existe.', type: ErrorHttp })
  @ApiResponse({ status: 409, description: 'La sesión está cerrada.', type: ErrorHttp })
  crear(@Req() peticion: { user: User }, @Body() cuerpo: CrearPedidoDto): Promise<PedidoDeRespuesta> {
    return this.pedidos.crear(peticion.user, cuerpo);
  }

  /** DP-76. J + R: `admin` y `user`. */
  @Put(':id/confirm')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('admin', 'user')
  @ApiOperation({
    summary: 'Confirma un pedido pending (DP-76)',
    description:
      'Sin body. Fija status confirmed y confirmedAt (UTC, sin fracción), recalcula table_session.total (DP-77) y ' +
      'emite order-confirmed-notification al restaurante del pedido (DP-78). El mozo no confirma: 403.',
  })
  @ApiParam({ name: 'id', type: 'integer' })
  @ApiOkResponse({ type: PedidoDeRespuesta })
  @ApiResponse({ status: 400, description: 'El id no es un entero.', type: ErrorHttp })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  @ApiResponse({ status: 403, description: 'Rol fuera de admin y user, o un user que no está en la sesión del pedido.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'El pedido no existe.', type: ErrorHttp })
  @ApiResponse({ status: 409, description: 'El pedido no está pending.', type: ErrorHttp })
  confirmar(@Req() peticion: { user: User }, @Param('id') id: string): Promise<PedidoDeRespuesta> {
    return this.pedidos.confirmar(peticion.user, id);
  }

  /** DP-125. J + R: `admin`, `backoffice` y `waiter`. */
  @Put(':id/send-to-kitchen')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('admin', 'backoffice', 'waiter')
  @ApiOperation({
    summary: 'Manda un pedido a cocina (T08, DP-125)',
    description:
      'Sin body. confirmed o pending pasan a in_kitchen con sentToKitchenAt (UTC, sin fracción). No recalcula ' +
      'table_session.total (C5, a propósito). No emite eventos.',
  })
  @ApiParam({ name: 'id', type: 'integer' })
  @ApiOkResponse({ type: PedidoDeRespuesta })
  @ApiResponse({ status: 400, description: 'El id no es un entero.', type: ErrorHttp })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  @ApiResponse({ status: 403, description: 'Rol fuera de admin, backoffice y waiter, o pedido de otro restaurante.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'El pedido no existe.', type: ErrorHttp })
  @ApiResponse({ status: 409, description: 'El pedido está in_kitchen o canceled.', type: ErrorHttp })
  mandarACocina(@Req() peticion: { user: User }, @Param('id') id: string): Promise<PedidoDeRespuesta> {
    return this.pedidos.mandarACocina(peticion.user, id);
  }

  /** DP-126. J, sin roles. Sin chequeo de restaurante para los roles distintos de user (se anota junto a O2). */
  @Put(':id/cancel')
  @UseGuards(JwtAuthGuard)
  @ApiOperation({
    summary: 'Cancela un pedido (T09, DP-126)',
    description:
      'J, sin roles. Un rol distinto de user cancela en cualquier estado menos canceled, sin controlar el restaurante. ' +
      'El comensal solo cancela pending o confirmed de una sesión en la que está. reason en la raíz del body (opcional). ' +
      'Fija canceledAt y recalcula table_session.total; no revierte lo pagado (C6).',
  })
  @ApiParam({ name: 'id', type: 'integer' })
  @ApiBody({ type: CancelarPedidoDto, required: false })
  @ApiOkResponse({ type: PedidoDeRespuesta })
  @ApiResponse({ status: 400, description: 'El id no es un entero o reason no es un texto.', type: ErrorHttp })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  @ApiResponse({ status: 403, description: 'Un comensal que no está en la sesión del pedido.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'El pedido no existe.', type: ErrorHttp })
  @ApiResponse({ status: 409, description: 'El pedido ya está cancelado, o un comensal intenta cancelar uno in_kitchen.', type: ErrorHttp })
  cancelar(@Req() peticion: { user: User }, @Param('id') id: string, @Body() cuerpo: unknown): Promise<PedidoDeRespuesta> {
    return this.pedidos.cancelar(peticion.user, id, cuerpo);
  }
}
