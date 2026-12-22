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

export function mergeMessage(list: ChatMessage[], message: ChatMessage): ChatMessage[] {
  if (list.some((item) => item.messageId === message.messageId)) {
    return list;
  }
  return [...list, message].sort((a, b) => Date.parse(a.sentAt) - Date.parse(b.sentAt));
}

export function formatTime(value: string): string {
  return new Date(value).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

export function fetchHistory(session: AuthSession, userId: string) {
  return request<ChatMessage[]>(`/support/history?userId=${encodeURIComponent(userId)}`, session);
}

export function fetchConversations(session: AuthSession) {
  return request<ConversationSummary[]>('/support/conversations', session);
}
