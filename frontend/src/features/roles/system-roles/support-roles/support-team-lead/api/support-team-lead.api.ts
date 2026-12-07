import { supportRequest } from '../../common/api/support-http';
import {
  OwnershipHistoryItem,
  TeamAgentAvailability,
  TeamLeadTicket,
  TeamQueueItem,
  TicketInternalNoteItem,
  TicketMessageItem,
} from '../types/support-team-lead.types';

function unwrapItems<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.items)) return obj.items as T[];
    if (Array.isArray(obj.content)) return obj.content as T[];
  }
  return [];
}

export const supportTeamLeadApi = {
  getQueues: () => supportRequest<TeamQueueItem[]>('/api/v1/support/queues'),
  getTickets: async (status = 'ALL') => {
    const params = new URLSearchParams({ page: '0', size: '100' });
    if (status && status !== 'ALL') params.set('status', status);
    const res = await supportRequest<unknown>(`/api/v1/support/tickets/agent?${params.toString()}`);
    return { ...res, data: unwrapItems<TeamLeadTicket>(res.data) };
  },
  getAvailability: () => supportRequest<TeamAgentAvailability[]>('/api/v1/support/manager/agents/availability'),
  getAssignmentRecommendation: (ref: string) =>
    supportRequest<Record<string, unknown>>(
      `/api/v1/support/tickets/${encodeURIComponent(ref)}/assignment-recommendations`,
    ),
  reassignTicket: (ref: string, payload: { agentUserId: number; targetTeamId?: string | null; reason: string }) =>
    supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/assignment`, {
      method: 'PUT',
      body: JSON.stringify({ ...payload, expectedVersion: 1 }),
    }),
  getMessages: async (ref: string) => {
    const res = await supportRequest<unknown>(
      `/api/v1/support/tickets/${encodeURIComponent(ref)}/conversation/messages?page=0&size=50`,
    );
    return { ...res, data: unwrapItems<TicketMessageItem>(res.data) };
  },
  getInternalNotes: (ref: string) =>
    supportRequest<TicketInternalNoteItem[]>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/internal-notes`),
  postInternalNote: (ref: string, content: string) =>
    supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/internal-notes`, {
      method: 'POST',
      body: JSON.stringify({ content: content.trim(), noteType: 'NOTE' }),
    }),
  getOwnershipHistory: (ref: string) =>
    supportRequest<OwnershipHistoryItem[]>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/ownership-history`),
};
