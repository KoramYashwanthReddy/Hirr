import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  IncidentSummary,
  SecurityIncident,
} from '../types/system-admin-security.types';

export const securityIncidentsApi = {
  getSummary: async (): Promise<IncidentSummary> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/incidents/summary', headers);
    if (!res || !res.ok) throw new Error('Failed to load incident summary');
    const json = await res.json();
    return json?.data || json;
  },

  listIncidents: async (status?: string, severity?: string): Promise<SecurityIncident[]> => {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    if (severity) params.append('severity', severity);
    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await adminFetch(`/api/v1/support/incidents${qs}`, headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  createIncident: async (payload: {
    title: string;
    severity: string;
    category: string;
    summary: string;
    companyId?: number;
  }): Promise<SecurityIncident> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/incidents', headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (!res || !res.ok) throw new Error('Failed to create incident');
    const json = await res.json();
    return json?.data || json;
  },

  transitionLifecycle: async (
    reference: string,
    targetState: string,
    reason: string
  ): Promise<SecurityIncident> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/support/incidents/${encodeURIComponent(reference)}/transition`, headers, {
      method: 'POST',
      body: JSON.stringify({ targetState, transitionReason: reason }),
    });
    if (!res || !res.ok) throw new Error('Failed to transition incident state');
    const json = await res.json();
    return json?.data || json;
  },

  executeContainment: async (reference: string, actionType: string, targetEntity: string) => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/support/incidents/${encodeURIComponent(reference)}/containment`, headers, {
      method: 'POST',
      body: JSON.stringify({ actionType, targetEntity }),
    });
    if (!res || !res.ok) throw new Error('Containment execution failed');
    const json = await res.json();
    return json?.data || json;
  },
};
