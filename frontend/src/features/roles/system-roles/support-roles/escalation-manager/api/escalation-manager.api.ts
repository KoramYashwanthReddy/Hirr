import { supportRequest } from '../../common/api/support-http';
import { EscalationRecord, EscalationWorkspaceMetrics } from '../types/escalation-manager.types';

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];
  }
  return [];
}

export const escalationManagerApi = {
  getMetrics: () => supportRequest<EscalationWorkspaceMetrics>('/api/v1/support/escalation-workspace/metrics'),
  getEscalations: async (status = 'ALL') => {
    const params = new URLSearchParams({ page: '0', size: '50' });
    if (status && status !== 'ALL') params.set('status', status);
    const res = await supportRequest<unknown>(`/api/v1/support/escalations?${params.toString()}`);
    return { ...res, data: unwrapList<EscalationRecord>(res.data) };
  },
  createEscalation: (payload: { ticketReference: string; title: string; priority: string; reason: string }) =>
    supportRequest<EscalationRecord>('/api/v1/support/escalations', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  accept: (id: string | number, accepted: boolean, reason: string) =>
    supportRequest<unknown>(`/api/v1/support/escalations/${id}/acceptance`, {
      method: 'POST',
      body: JSON.stringify({ accepted, reason }),
    }),
  acknowledge: (id: string | number) =>
    supportRequest<unknown>(`/api/v1/support/escalations/${id}/acknowledgement`, {
      method: 'POST',
      body: JSON.stringify({ note: 'Acknowledged by Escalation Manager' }),
    }),
  toggleSlaPause: (id: string | number, pause: boolean, reason: string) =>
    supportRequest<unknown>(`/api/v1/support/escalations/${id}/sla-pause`, {
      method: 'POST',
      body: JSON.stringify({ pause, reason }),
    }),
  resolve: (id: string | number, summary: string) =>
    supportRequest<unknown>(`/api/v1/support/escalations/${id}/resolution`, {
      method: 'POST',
      body: JSON.stringify({ resolutionSummary: summary }),
    }),
  close: (id: string | number, reason: string) =>
    supportRequest<unknown>(`/api/v1/support/escalations/${id}/closure`, {
      method: 'POST',
      body: JSON.stringify({ closureReason: reason }),
    }),
};
