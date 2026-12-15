import type { AuthSession } from './api';
import { request } from './api';

export type MessageSource = 'USER' | 'ADMIN' | 'BOT_RULE' | 'BOT_AI';

export interface ChatMessage {
  messageId: string;
  conversationUserId: string;
  username: string | null;
  source: MessageSource;
  senderName: string | null;
  text: string;
  sentAt: string;
}

export interface ConversationSummary {
  userId: string;
  username: string | null;
  lastMessage: string | null;
  lastMessageAt: string;
}

export interface OverconsumptionAlert {
  type: string;
  deviceId: string;
  deviceName: string | null;
  userId: string;
  hourStart: string;
  totalKwh: number;
  maxConsumption: number;
  occurredAt: string;
}

export function mergeMessage(list: ChatMessage[], message: ChatMessage): ChatMessage[] {
  if (list.some((item) => item.messageId === message.messageId)) {
    return list;
  }
  return [...list, message].sort((a, b) => Date.parse(a.sentAt) - Date.parse(b.sentAt));
}

export function formatTime(value: string): string {
  return new Date(value).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

export function describeAlert(alert: OverconsumptionAlert): string {
  const device = alert.deviceName || 'A device';
  return `${device} used ${alert.totalKwh} kWh in the hour starting at ${formatTime(alert.hourStart)}, above its maximum of ${alert.maxConsumption}.`;
}

export function fetchHistory(session: AuthSession, userId: string) {
  return request<ChatMessage[]>(`/support/history?userId=${encodeURIComponent(userId)}`, session);
}

export function fetchConversations(session: AuthSession) {
  return request<ConversationSummary[]>('/support/conversations', session);
}
