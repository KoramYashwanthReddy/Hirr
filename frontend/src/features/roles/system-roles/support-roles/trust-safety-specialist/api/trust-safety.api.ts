import { supportRequest } from '../../common/api/support-http';
import {
  TrustSafetyDashboardMetrics,
  TrustSafetyInvestigation,
  TrustSafetyNote,
} from '../types/trust-safety.types';

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];
  }
  return [];
}

export const trustSafetyApi = {
  getDashboard: () => supportRequest<TrustSafetyDashboardMetrics>('/api/v1/support/trust-safety/dashboard'),
  getInvestigations: async (status = 'ALL') => {
    const params = new URLSearchParams({ page: '0', size: '50' });
    if (status && status !== 'ALL') params.set('status', status);
    const res = await supportRequest<unknown>(`/api/v1/support/trust-safety/investigations?${params.toString()}`);
    return { ...res, data: unwrapList<TrustSafetyInvestigation>(res.data) };
  },
  createInvestigation: (payload: { title: string; category: string; severity: string; description: string }) =>
    supportRequest<TrustSafetyInvestigation>('/api/v1/support/trust-safety/investigations', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  getNotes: (id: string | number) =>
    supportRequest<TrustSafetyNote[]>(
      `/api/v1/support/trust-safety/investigations/${encodeURIComponent(String(id))}/notes`,
    ),
  addNote: (id: string | number, content: string) =>
    supportRequest<unknown>(
      `/api/v1/support/trust-safety/investigations/${encodeURIComponent(String(id))}/notes`,
      { method: 'POST', body: JSON.stringify({ content: content.trim(), confidential: true }) },
    ),
  escalate: (id: string | number, reason: string) =>
    supportRequest<unknown>(
      `/api/v1/support/trust-safety/investigations/${encodeURIComponent(String(id))}/escalate`,
      { method: 'POST', body: JSON.stringify({ reason }) },
    ),
  close: (id: string | number, resolutionSummary: string) =>
    supportRequest<unknown>(
      `/api/v1/support/trust-safety/investigations/${encodeURIComponent(String(id))}/close`,
      { method: 'POST', body: JSON.stringify({ resolutionSummary }) },
    ),
  reopen: (id: string | number, reason: string) =>
    supportRequest<unknown>(
      `/api/v1/support/trust-safety/investigations/${encodeURIComponent(String(id))}/reopen`,
      { method: 'POST', body: JSON.stringify({ reason }) },
    ),
};
