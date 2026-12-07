import { supportRequest } from '../../common/api/support-http';
import {
  ManagerAgentItem,
  ManagerBacklogTicket,
  ManagerHistoryItem,
  ManagerNoteItem,
  ManagerWorkloadSummary,
} from '../types/support-manager.types';

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.items)) return obj.items as T[];
    if (Array.isArray(obj.content)) return obj.content as T[];
  }
  return [];
}

export const supportManagerApi = {
  getWorkload: () => supportRequest<ManagerWorkloadSummary>('/api/v1/support/manager/workload'),
  getAvailability: () => supportRequest<ManagerAgentItem[]>('/api/v1/support/manager/agents/availability'),
  updateAvailability: (agentId: string | number, status: string) =>
    supportRequest<unknown>(`/api/v1/support/manager/agents/${agentId}/availability`, {
      method: 'PUT',
      body: JSON.stringify({ status, reason: 'Manager operational override' }),
    }),
  updateCapacity: (agentId: string | number, maxCapacity: number, reason: string) =>
    supportRequest<unknown>(`/api/v1/support/manager/agents/${agentId}/capacity`, {
      method: 'PUT',
      body: JSON.stringify({ maxCapacity, reason }),
    }),
  getBacklog: async (status = 'ALL') => {
    const params = new URLSearchParams({ page: '0', size: '50' });
    if (status && status !== 'ALL') params.set('status', status);
    const res = await supportRequest<unknown>(`/api/v1/support/tickets/agent?${params.toString()}`);
    return { ...res, data: unwrapList<ManagerBacklogTicket>(res.data) };
  },
  reassignTicket: (ref: string, agentUserId: number, reason: string) =>
    supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/assignment`, {
      method: 'PUT',
      body: JSON.stringify({ agentUserId, reason, expectedVersion: 1 }),
    }),
  closeTicket: (ref: string, reason = 'Closed by support manager') =>
    supportRequest<unknown>(`/api/v1/support/lifecycle/tickets/${encodeURIComponent(ref)}/transitions`, {
      method: 'POST',
      body: JSON.stringify({ targetStatus: 'CLOSED', reason }),
    }),
  getInternalNotes: (ref: string) =>
    supportRequest<ManagerNoteItem[]>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/internal-notes`),
  postNote: (ref: string, content: string) =>
    supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/internal-notes`, {
      method: 'POST',
      body: JSON.stringify({ content: content.trim(), noteType: 'NOTE' }),
    }),
  getOwnershipHistory: (ref: string) =>
    supportRequest<ManagerHistoryItem[]>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/ownership-history`),
};
