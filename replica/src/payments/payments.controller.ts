import { Body, Controller, Delete, ForbiddenException, Get, Param, Post, Req, UseGuards } from '@nestjs/common';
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
import { EventoSolicitudDeCobro, EventoSolicitudEliminada } from '../sse/eventos';
import type { User } from '../users/user.entity';
import { SolicitudDeCobroEntrada } from './dto';
import { PaymentsService } from './payments.service';

@ApiTags('payments')
@ApiBearerAuth()
@Controller('payments')
export class PaymentsController {
  constructor(private readonly pagos: PaymentsService) {}

  /** DP-79. J, sin roles. */
  @Post('in-person-request')
  @UseGuards(JwtAuthGuard)
  @ApiOperation({
    summary: 'El comensal pide pagar en persona (DP-79)',
    description:
      'J. Guarda el body sin validar en Redis (si trae {body: "<JSON>"}, el de adentro) con un id uuid v4 que genera la ' +
      'réplica, con vencimiento REDIS_EXPIRATION_TIME, y emite in-person-payment-request al restaurante del body. ' +
      'El único rechazo de negocio es 400 si falta restaurantId.',
  })
  @ApiBody({ type: SolicitudDeCobroEntrada })
  @ApiCreatedResponse({ type: EventoSolicitudDeCobro })
  @ApiResponse({ status: 400, description: 'Falta restaurantId.', type: ErrorHttp })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  crear(@Body() cuerpo: unknown): Promise<Record<string, unknown>> {
    return this.pagos.crearSolicitud(cuerpo);
  }

  /** T06 (DP-81). J, sin `RolesGuard`: las solicitudes del restaurante del usuario. */
  @Get('in-person-requests')
  @UseGuards(JwtAuthGuard)
  @ApiOperation({
    summary: 'Solicitudes de cobro del restaurante del usuario (T06)',
    description:
      'Las solicitudes guardadas en Redis (SCAN), incluidas las de MercadoPago, sin orden garantizado. Sin ' +
      'solicitudes, []. Un valor que no es JSON se omite. Un usuario sin restaurante recibe 403 (DP-64).',
  })
  @ApiOkResponse({ type: [EventoSolicitudDeCobro] })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  @ApiResponse({ status: 403, description: 'El usuario no tiene restaurante.', type: ErrorHttp })
  solicitudes(@Req() peticion: { user: User }): Promise<Record<string, unknown>[]> {
    const restaurante = peticion.user.restaurant;
    if (restaurante === null || restaurante === undefined) {
      throw new ForbiddenException('El usuario no tiene restaurante: no hay solicitudes que leer');
    }
    return this.pagos.solicitudesDe(restaurante.id);
  }

  /** T13 (DP-159). J + R: un solo `DEL` de la clave del restaurante del usuario. */
  @Delete('in-person-requests/:requestId')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('admin', 'waiter', 'backoffice')
  @ApiOperation({
    summary: 'Elimina una solicitud de cobro del restaurante del usuario (T13, DP-159)',
    description:
      'J + R (admin, waiter, backoffice). Un solo DEL de in-person-request:restaurant-<restaurante del usuario>:<requestId>. ' +
      'Si borró la clave, emite in-person-payment-request-deleted (data {requestId, restaurantId}) y responde 200 con ese ' +
      'mismo objeto; si no había nada (de otro restaurante, inexistente, vencida o ya eliminada), 404 y ningún evento. ' +
      'Un usuario sin restaurante recibe 403.',
  })
  @ApiParam({ name: 'requestId', type: 'string', description: 'Id de la solicitud: un uuid o mp-…; no se valida su forma.' })
  @ApiOkResponse({ type: EventoSolicitudEliminada })
  @ApiResponse({ status: 401, description: 'Sin JWT válido.', type: ErrorHttp })
  @ApiResponse({ status: 403, description: 'El rol no tiene acceso, o el usuario no tiene restaurante.', type: ErrorHttp })
  @ApiResponse({ status: 404, description: 'La solicitud no existe en el restaurante del usuario.', type: ErrorHttp })
  eliminar(@Req() peticion: { user: User }, @Param('requestId') requestId: string): Promise<EventoSolicitudEliminada> {
    const restaurante = peticion.user.restaurant;
    if (restaurante === null || restaurante === undefined) {
      throw new ForbiddenException('El usuario no tiene restaurante: no hay solicitudes que eliminar');
    }
    return this.pagos.eliminarSolicitud(restaurante.id, requestId);
  }
}
