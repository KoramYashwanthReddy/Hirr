import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  EmergencyControlStatus,
  UpdateEmergencyControlPayload,
  EmergencyAuditItem,
  AutomationInvestigationItem,
} from '../types/system-admin-automations.types';

export const automationsEmergencyApi = {
  async getEmergencyStatus(): Promise<EmergencyControlStatus | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/workflows/emergency/status', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch { /* fallback */ }
    return null;
  },

  async updateEmergencyControl(payload: UpdateEmergencyControlPayload): Promise<EmergencyControlStatus | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/workflows/emergency/control', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch { /* fallback */ }
    return null;
  },

  async getEmergencyAudit(): Promise<EmergencyAuditItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/workflows/emergency/audit', headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (Array.isArray(data)) return data;
        if (data?.content) return data.content;
      }
    } catch { /* fallback */ }
    return [];
  },

  async getInvestigations(): Promise<AutomationInvestigationItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/support/monitoring/investigations', headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (Array.isArray(data)) return data;
        if (data?.content) return data.content;
      }
    } catch { /* fallback */ }
    return [];
  },
};
