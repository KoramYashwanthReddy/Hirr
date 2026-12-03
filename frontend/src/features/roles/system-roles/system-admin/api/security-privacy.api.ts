import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  PrivacySummary,
  PrivacyRequest,
} from '../types/system-admin-security.types';

export const securityPrivacyApi = {
  getSummary: async (): Promise<PrivacySummary> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/privacy/summary', headers);
    if (!res || !res.ok) throw new Error('Failed to load privacy summary');
    const json = await res.json();
    return json?.data || json;
  },

  listRequests: async (requestType?: string, status?: string): Promise<PrivacyRequest[]> => {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams();
    if (requestType) params.append('requestType', requestType);
    if (status) params.append('status', status);
    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await adminFetch(`/api/v1/support/privacy/requests${qs}`, headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  submitRequest: async (payload: {
    subjectIdentifier: string;
    requestType: string;
    details?: string;
  }): Promise<PrivacyRequest> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/privacy/requests', headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (!res || !res.ok) throw new Error('Failed to submit privacy request');
    const json = await res.json();
    return json?.data || json;
  },

  generateDeletionPreview: async (targetSubjectIdentifier: string) => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/privacy/deletion-preview', headers, {
      method: 'POST',
      body: JSON.stringify({
        targetSubjectIdentifier,
        actionType: 'HARD_DELETE',
      }),
    });
    if (!res || !res.ok) throw new Error('Failed to generate deletion preview');
    const json = await res.json();
    return json?.data || json;
  },

  getCategories: async () => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/privacy/categories', headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },
};
