import { supportRequest } from '../../common/api/support-http';
import {
  TechnicalEvidenceItem,
  TechnicalHistoryItem,
  TechnicalNoteItem,
  TechnicalSupportTicket,
} from '../types/technical-support.types';

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.tickets)) return obj.tickets as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];
  }
  return [];
}

export const technicalSupportApi = {
  getTickets: async () => {
    const res = await supportRequest<unknown>('/api/v1/support/tickets/agent?page=0&size=50');
    const all = unwrapList<TechnicalSupportTicket>(res.data);
    const filtered = all.filter((t) => {
      const cat = (t.category || '').toUpperCase();
      const sub = (t.subject || '').toUpperCase();
      return (
        cat.includes('TECH') ||
        cat.includes('BUG') ||
        cat.includes('API') ||
        cat.includes('INTEGRATION') ||
        cat.includes('SYSTEM') ||
        sub.includes('ERROR') ||
        sub.includes('FAIL') ||
        cat === 'GENERAL' ||
        !cat
      );
    });
    return { ...res, data: filtered };
  },
  getHistory: (ref: string) =>
    supportRequest<TechnicalHistoryItem[]>(
      `/api/v1/support/tickets/${encodeURIComponent(ref)}/ownership-history`,
    ),
  getNotes: (ref: string) =>
    supportRequest<TechnicalNoteItem[]>(
      `/api/v1/support/tickets/${encodeURIComponent(ref)}/internal-notes`,
    ),
  postTechnicalNote: (ref: string, content: string) =>
    supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ref)}/notes`, {
      method: 'POST',
      body: JSON.stringify({ content: content.trim(), noteType: 'TECHNICAL_INVESTIGATION', isInternal: true }),
    }),
  transitionStatus: (ref: string, targetStatus: string, reason: string) =>
    supportRequest<unknown>(`/api/v1/support/lifecycle/tickets/${encodeURIComponent(ref)}/transitions`, {
      method: 'POST',
      body: JSON.stringify({ targetStatus, reason: reason.trim() || 'Technical specialist transition' }),
    }),
  getEvidence: (ref: string) =>
    supportRequest<TechnicalEvidenceItem[]>(
      `/api/v1/support/tickets/${encodeURIComponent(ref)}/attachments/evidence`,
    ),
};
