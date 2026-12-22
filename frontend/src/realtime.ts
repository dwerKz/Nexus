import { useCallback, useEffect, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';
import type { IMessage } from '@stomp/stompjs';
import type { AuthSession } from './api';
import type { ChatMessage } from './chat';

export interface RealtimeHandlers {
  onNexus?: (notification: NexusNotification) => void;
  onChat?: (message: ChatMessage) => void;
  onAdminChat?: (message: ChatMessage) => void;
  onError?: (message: string) => void;
}

export interface NexusNotification {
  type: string;
  hostId: string;
  timestamp: string;
  payload: unknown;
}

export interface Realtime {
  sendChat: (text: string, userId?: string) => boolean;
  close: () => void;
}

function socketUrl(): string {
  const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
  return `${scheme}://${window.location.host}/ws`;
}

function parse<T>(message: IMessage): T | null {
  try {
    return JSON.parse(message.body) as T;
  } catch {
    return null;
  }
}

export function connectRealtime(
  session: AuthSession,
  handlers: RealtimeHandlers,
  onStatus: (connected: boolean) => void
): Realtime {
  const client = new Client({
    brokerURL: socketUrl(),
    connectHeaders: { Authorization: `Bearer ${session.token}` },
    reconnectDelay: 5000,
  });

  client.onConnect = () => {
    onStatus(true);
    client.subscribe('/user/queue/errors', (message) => {
      const body = parse<{ message: string }>(message);
      if (body) {
        handlers.onError?.(body.message);
      }
    });
    if (session.role === 'ADMIN' || session.role === 'ANALYST') {
      client.subscribe('/topic/nexus', (message) => {
        const body = parse<NexusNotification>(message);
        if (body) handlers.onNexus?.(body);
      });
      if (session.role === 'ADMIN') {
        client.subscribe('/topic/admin/chat', (message) => {
          const body = parse<ChatMessage>(message);
          if (body) {
            handlers.onAdminChat?.(body);
          }
        });
      }
      return;
    }
    client.subscribe('/user/queue/chat', (message) => {
      const body = parse<ChatMessage>(message);
      if (body) {
        handlers.onChat?.(body);
      }
    });
  };
  client.onWebSocketClose = () => onStatus(false);
  client.onStompError = (frame) => {
    onStatus(false);
    handlers.onError?.(frame.headers['message'] || 'The real-time connection was refused');
  };
  client.activate();

  return {
    sendChat: (text, userId) => {
      if (!client.connected) {
        return false;
      }
      client.publish({ destination: '/app/chat.send', body: JSON.stringify({ text, userId }) });
      return true;
    },
    close: () => {
      client.deactivate();
    },
  };
}

export function useRealtime(session: AuthSession, handlers: RealtimeHandlers) {
  const handlersRef = useRef(handlers);
  handlersRef.current = handlers;
  const realtimeRef = useRef<Realtime | null>(null);
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    const realtime = connectRealtime(
      session,
      {
        onNexus: (notification) => handlersRef.current.onNexus?.(notification),
        onChat: (message) => handlersRef.current.onChat?.(message),
        onAdminChat: (message) => handlersRef.current.onAdminChat?.(message),
        onError: (message) => handlersRef.current.onError?.(message),
      },
      setConnected
    );
    realtimeRef.current = realtime;
    return () => {
      realtime.close();
      realtimeRef.current = null;
      setConnected(false);
    };
  }, [session]);

  const send = useCallback((text: string, userId?: string) => realtimeRef.current?.sendChat(text, userId) ?? false, []);

  return { connected, send };
}
