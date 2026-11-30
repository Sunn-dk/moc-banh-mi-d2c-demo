import { Injectable, Logger } from '@nestjs/common';

// Địa chỉ nội bộ giữa 4 Microservices (có thể cấu hình qua .env khi deploy phân tán)
export const SERVICE_URLS = {
  GATEWAY: process.env.GATEWAY_URL || 'http://127.0.0.1:3000',
  CATALOG: process.env.CATALOG_SERVICE_URL || 'http://127.0.0.1:3001',
  ORDER: process.env.ORDER_SERVICE_URL || 'http://127.0.0.1:3002',
  DELIVERY: process.env.DELIVERY_SERVICE_URL || 'http://127.0.0.1:3003',
};

export const INTERNAL_SERVICE_KEY =
  process.env.INTERNAL_SERVICE_KEY || 'd2c-fnb-internal-mesh-key';

@Injectable()
export class InternalHttpClient {
  private readonly logger = new Logger(InternalHttpClient.name);

  async request<T>(
    baseUrl: string,
    path: string,
    options: {
      method?: 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE';
      body?: unknown;
      authHeader?: string;
    } = {},
  ): Promise<T> {
    const url = `${baseUrl}${path}`;
    const headers: Record<string, string> = {
      'Content-Type': 'application/json',
      'x-internal-key': INTERNAL_SERVICE_KEY,
    };
    if (options.authHeader) {
      headers['Authorization'] = options.authHeader;
    }

    const res = await fetch(url, {
      method: options.method ?? 'GET',
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    });

    const text = await res.text();
    const data = text ? JSON.parse(text) : null;

    if (!res.ok) {
      const msg = data?.message || `Internal call failed (${res.status}) -> ${url}`;
      this.logger.warn(`Inter-service HTTP ${res.status}: ${options.method ?? 'GET'} ${url}`);
      throw new Error(Array.isArray(msg) ? msg.join(', ') : msg);
    }
    return data as T;
  }

  /** Gửi sự kiện realtime sang API Gateway (best-effort, không làm fail luồng chính). */
  async emitRealtimeEvent(event: {
    rooms: string[];
    eventName: string;
    payload: Record<string, unknown>;
  }): Promise<void> {
    try {
      await this.request(SERVICE_URLS.GATEWAY, '/internal/realtime/emit', {
        method: 'POST',
        body: event,
      });
    } catch (err) {
      this.logger.warn(`Realtime emit skipped: ${(err as Error).message}`);
    }
  }
}
