import { supportRequest } from '../../common/api/support-http';
import {
  QualityAuditRunItem,
  QualityAuditSummary,
  QualityAuditTicket,
} from '../types/quality-auditor.types';

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];
  }
  return [];
}

export const qualityAuditorApi = {
  getSummary: () => supportRequest<QualityAuditSummary>('/api/v1/support/audit/summary'),
  getRuns: async () => {
    const res = await supportRequest<unknown>('/api/v1/support/audit/runs');
    return { ...res, data: unwrapList<QualityAuditRunItem>(res.data) };
  },
  getTickets: async () => {
    const res = await supportRequest<unknown>('/api/v1/support/tickets/agent?page=0&size=50');
    return { ...res, data: unwrapList<QualityAuditTicket>(res.data) };
  },
  getOwnershipHistory: (ref: string) =>
    supportRequest<Record<string, unknown>[]>(
      `/api/v1/support/tickets/${encodeURIComponent(ref)}/ownership-history`,
    ),
};
