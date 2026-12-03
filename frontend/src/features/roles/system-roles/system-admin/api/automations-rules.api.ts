import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  AutomationRuleItem,
  AutomationStats,
  CreateAutomationRulePayload,
} from '../types/system-admin-automations.types';

export const automationsRulesApi = {
  async getRules(): Promise<AutomationRuleItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/automations', headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (Array.isArray(data)) return data;
        if (data?.content) return data.content;
      }
    } catch { /* fallback */ }
    return [];
  },

  async getRuleById(id: number): Promise<AutomationRuleItem | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/automations/${id}`, headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch { /* fallback */ }
    return null;
  },

  async getStats(): Promise<AutomationStats | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/automations/stats', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch { /* fallback */ }
    return null;
  },

  async createRule(payload: CreateAutomationRulePayload): Promise<AutomationRuleItem | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/automations', headers, {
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

  async updateRule(id: number, payload: Partial<CreateAutomationRulePayload>): Promise<AutomationRuleItem | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/automations/${id}`, headers, {
        method: 'PUT',
        body: JSON.stringify(payload),
      });
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch { /* fallback */ }
    return null;
  },

  async toggleRule(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/automations/${id}/toggle`, headers, {
        method: 'POST',
      });
      return res?.ok || false;
    } catch { return false; }
  },

  async deleteRule(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/automations/${id}`, headers, {
        method: 'DELETE',
      });
      return res?.ok || false;
    } catch { return false; }
  },
};
