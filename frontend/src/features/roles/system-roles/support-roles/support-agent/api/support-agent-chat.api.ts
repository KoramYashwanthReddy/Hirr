import { supportRequest } from '../../common/api/support-http';
import { LiveChatMessage, LiveChatSession } from '../types/support-agent.types';

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.items)) return obj.items as T[];
    if (Array.isArray(obj.content)) return obj.content as T[];
  }
  return [];
}

export const supportAgentChatApi = {
  getQueue: async () => {
    const res = await supportRequest<unknown>('/api/v1/support/chat/queue?page=0&size=20');
    return { ...res, data: unwrapList<LiveChatSession>(res.data) };
  },
  getActiveChats: async () => {
    const res = await supportRequest<unknown>('/api/v1/support/chat/agent/active');
    return { ...res, data: unwrapList<LiveChatSession>(res.data) };
  },
  acceptChat: (sessionId: string | number) =>
    supportRequest<LiveChatSession>(`/api/v1/support/chat/sessions/${encodeURIComponent(String(sessionId))}/accept`, {
      method: 'POST',
    }),
  getMessages: async (sessionId: string | number) => {
    const res = await supportRequest<unknown>(
      `/api/v1/support/chat/sessions/${encodeURIComponent(String(sessionId))}/messages?page=0&size=50`,
    );
    return { ...res, data: unwrapList<LiveChatMessage>(res.data) };
  },
  sendMessage: (sessionId: string | number, content: string) =>
    supportRequest<unknown>(
      `/api/v1/support/chat/sessions/${encodeURIComponent(String(sessionId))}/messages`,
      { method: 'POST', body: JSON.stringify({ content: content.trim() }) },
    ),
  convertToTicket: (sessionId: string | number) =>
    supportRequest<unknown>(
      `/api/v1/support/chat/sessions/${encodeURIComponent(String(sessionId))}/convert-to-ticket`,
      { method: 'POST' },
    ),
  endChat: (sessionId: string | number) =>
    supportRequest<unknown>(`/api/v1/support/chat/sessions/${encodeURIComponent(String(sessionId))}/end`, {
      method: 'POST',
    }),
};
