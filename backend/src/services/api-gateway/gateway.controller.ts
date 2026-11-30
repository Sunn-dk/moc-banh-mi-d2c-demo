import {
  All,
  Body,
  Controller,
  Get,
  Headers,
  Post,
  Req,
  Res,
  UnauthorizedException,
} from '@nestjs/common';
import { Request, Response } from 'express';
import { INTERNAL_SERVICE_KEY, SERVICE_URLS } from '../../shared/http/internal-client';
import { RealtimeGateway } from './realtime.gateway';
import { SIMULATOR_HTML } from './simulator-ui';

/**
 * API Gateway (Port 3000):
 * - Điểm vào duy nhất cho Android App (http://10.0.2.2:3000)
 * - Định tuyến request tới đúng Microservice: Catalog (3001), Order (3002), Delivery (3003)
 * - Nhận internal realtime event phát qua Socket.IO & phục vụ Web 3PL Simulator tại /simulator
 */
@Controller()
export class GatewayController {
  constructor(private readonly realtime: RealtimeGateway) {}

  @Get('health')
  async health() {
    const check = async (name: string, url: string) => {
      try {
        const res = await fetch(`${url}/docs-json`);
        return { name, url, status: res.ok ? 'UP' : 'DEGRADED' };
      } catch {
        return { name, url, status: 'DOWN' };
      }
    };
    const services = await Promise.all([
      check('catalog-service', SERVICE_URLS.CATALOG),
      check('order-service', SERVICE_URLS.ORDER),
      check('delivery-service', SERVICE_URLS.DELIVERY),
    ]);
    return { gateway: 'UP', timestamp: new Date().toISOString(), services };
  }

  @Get('simulator')
  serveSimulator(@Res() res: Response) {
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    res.send(SIMULATOR_HTML);
  }

  @Post('internal/realtime/emit')
  emitInternal(
    @Headers('x-internal-key') key: string,
    @Body() body: { rooms: string[]; eventName: string; payload: Record<string, unknown> },
  ) {
    if (key !== INTERNAL_SERVICE_KEY) throw new UnauthorizedException('Invalid internal key');
    this.realtime.emitToRooms(body.rooms ?? [], body.eventName, body.payload ?? {});
    return { emitted: true };
  }

  private resolveUpstream(path: string): string | null {
    if (
      path.startsWith('/api/auth') ||
      path.startsWith('/api/stores') ||
      path.startsWith('/api/menu') ||
      path.startsWith('/api/vouchers')
    ) {
      return SERVICE_URLS.CATALOG;
    }
    if (
      path.startsWith('/api/cart') ||
      path.startsWith('/api/orders') ||
      path.startsWith('/api/reviews')
    ) {
      return SERVICE_URLS.ORDER;
    }
    if (path.startsWith('/api/delivery') || path.startsWith('/webhooks/delivery')) {
      return SERVICE_URLS.DELIVERY;
    }
    return null;
  }

  @All(['api/*path', 'webhooks/*path'])
  async proxy(@Req() req: Request, @Res() res: Response) {
    const targetBase = this.resolveUpstream(req.originalUrl);
    if (!targetBase) {
      return res.status(404).json({ message: `No microservice route for ${req.originalUrl}` });
    }

    const forwardHeaders: Record<string, string> = {};
    if (req.headers.authorization) forwardHeaders['Authorization'] = req.headers.authorization;
    if (req.headers['content-type']) {
      forwardHeaders['Content-Type'] = String(req.headers['content-type']);
    }
    if (req.headers['x-internal-key']) {
      forwardHeaders['x-internal-key'] = String(req.headers['x-internal-key']);
    }

    const hasBody = !['GET', 'HEAD'].includes(req.method.toUpperCase());
    try {
      const upstreamRes = await fetch(`${targetBase}${req.originalUrl}`, {
        method: req.method,
        headers: forwardHeaders,
        body: hasBody && req.body !== undefined ? JSON.stringify(req.body) : undefined,
      });
      const text = await upstreamRes.text();
      res.status(upstreamRes.status);
      res.setHeader(
        'Content-Type',
        upstreamRes.headers.get('content-type') || 'application/json; charset=utf-8',
      );
      return res.send(text);
    } catch (err) {
      return res.status(502).json({
        message: `Microservice unavailable (${targetBase}): ${(err as Error).message}`,
      });
    }
  }
}
