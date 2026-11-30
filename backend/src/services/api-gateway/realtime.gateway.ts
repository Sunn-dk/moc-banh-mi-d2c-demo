import { Logger } from '@nestjs/common';
import {
  ConnectedSocket,
  MessageBody,
  OnGatewayConnection,
  SubscribeMessage,
  WebSocketGateway,
  WebSocketServer,
} from '@nestjs/websockets';
import { Server, Socket } from 'socket.io';

/** Socket.IO Realtime Hub trên API Gateway: đồng bộ tức thì tới App Khách & App Bếp. */
@WebSocketGateway({ cors: { origin: '*' } })
export class RealtimeGateway implements OnGatewayConnection {
  @WebSocketServer()
  server: Server;

  private readonly logger = new Logger(RealtimeGateway.name);

  handleConnection(client: Socket) {
    this.logger.log(`Socket connected: ${client.id}`);
  }

  @SubscribeMessage('join')
  handleJoin(@ConnectedSocket() client: Socket, @MessageBody() data: { room: string }) {
    if (data?.room) {
      client.join(data.room);
      this.logger.log(`Socket ${client.id} joined room=${data.room}`);
    }
    return { joined: data?.room };
  }

  emitToRooms(rooms: string[], eventName: string, payload: Record<string, unknown>) {
    if (!this.server) return;
    for (const room of rooms) {
      this.server.to(room).emit(eventName, payload);
    }
    this.logger.log(`Emitted "${eventName}" -> rooms=[${rooms.join(', ')}]`);
  }
}
