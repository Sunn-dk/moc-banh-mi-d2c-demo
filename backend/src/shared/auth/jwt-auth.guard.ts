import {
  CanActivate,
  ExecutionContext,
  Injectable,
  UnauthorizedException,
} from '@nestjs/common';
import { JwtService } from '@nestjs/jwt';

export interface AuthUserPayload {
  sub: string;
  phone: string;
  role: 'CUSTOMER' | 'MERCHANT' | 'ADMIN';
  fullName: string;
}

/** Guard xác thực Bearer JWT trong header Authorization và gắn thông tin người dùng vào request. */
@Injectable()
export class JwtAuthGuard implements CanActivate {
  constructor(private readonly jwtService: JwtService) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    const request = context.switchToHttp().getRequest();
    const authHeader: string | undefined = request.headers?.authorization;
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      throw new UnauthorizedException('Thiếu token xác thực (Bearer token).');
    }
    const token = authHeader.slice(7).trim();
    try {
      const payload = await this.jwtService.verifyAsync<AuthUserPayload>(token, {
        secret: process.env.JWT_SECRET || 'd2c-fnb-tdtu-local-dev-jwt-secret-key',
      });
      request.user = payload;
      return true;
    } catch {
      throw new UnauthorizedException('Token không hợp lệ hoặc đã hết hạn.');
    }
  }
}
