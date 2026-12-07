import { supportRequest } from '../../common/api/support-http';
import {
  AgentAvailabilityState,
  AgentInternalNote,
  AgentTicketMessage,
  SavedReplyItem,
  SupportAgentTicket,
  TicketAttachmentItem,
} from '../types/support-agent.types';

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.items)) return obj.items as T[];
    if (Array.isArray(obj.content)) return obj.content as T[];
  }
  return [];
}

export const supportAgentApi = {
  getInbox: async (status = 'ALL') => {
    const params = new URLSearchParams({ page: '0', size: '100' });
    if (status && status !== 'ALL') params.set('status', status);
    const res = await supportRequest<unknown>(`/api/v1/support/tickets/agent?${params.toString()}`);
    return { ...res, data: unwrapList<SupportAgentTicket>(res.data) };
  },
  getAvailability: () => supportRequest<AgentAvailabilityState>('/api/v1/support/agent/me/availability'),
  updateAvailability: (status: string) =>
    supportRequest<AgentAvailabilityState>('/api/v1/support/agent/me/availability', {
      method: 'PUT',
      body: JSON.stringify({ status }),
    }),
  getWorkload: () => supportRequest<{ activeTickets?: number; maxCapacity?: number }>('/api/v1/support/agent/me/workload'),
  getTransitions: (ref: string) =>
    supportRequest<string[]>(`/api/v1/support/lifecycle/tickets/${encodeURIComponent(ref)}/available-transitions`),
  transitionStatus: (ref: string, targetStatus: string, reason = '') =>
    supportRequest<unknown>(`/api/v1/support/lifecycle/tickets/${encodeURIComponent(ref)}/transitions`, {
      method: 'POST',
      body: JSON.stringify({ targetStatus, reason }),
    }),
  getMessages: async (ref: string) => {
    const res = await supportRequest<unknown>(
      `/api/v1/support/tickets/${encodeURIComponent(ref)}/conversation/messages?page=0&size=50`,
    );
    return { ...res, data: unwrapList<AgentTicketMessage>(res.data) };
  },
  postMessage: (ref: string, content: string) =>
    supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/conversation/messages`, {
      method: 'POST',
      body: JSON.stringify({
        content: content.trim(),
        clientIdempotencyKey: `msg_${Date.now()}_${Math.random().toString(36).slice(2, 9)}`,
      }),
    }),
  getInternalNotes: (ref: string) =>
    supportRequest<AgentInternalNote[]>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/internal-notes`),
  postInternalNote: (ref: string, content: string) =>
    supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/internal-notes`, {
      method: 'POST',
      body: JSON.stringify({ content: content.trim(), noteType: 'NOTE' }),
    }),
  getAttachments: (ref: string) =>
    supportRequest<TicketAttachmentItem[]>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/attachments`),
  getSavedReplies: () => supportRequest<SavedReplyItem[]>('/api/v1/support/saved-replies'),
  rerouteTicket: (ref: string, targetQueue: string, reason: string) =>
    supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/reroute`, {
      method: 'POST',
      body: JSON.stringify({ targetQueue, reason }),
    }),
};
