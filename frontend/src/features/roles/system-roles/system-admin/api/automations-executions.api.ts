import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  AutomationExecutionItem,
  WorkflowDryRunPayload,
  WorkflowDryRunResult,
  AutomationCatalogItem,
} from '../types/system-admin-automations.types';

export const automationsExecutionsApi = {
  async getExecutions(params?: {
    page?: number;
    size?: number;
    status?: string;
  }): Promise<{ content: AutomationExecutionItem[]; totalElements: number }> {
    const headers = await ensureAdminAuthHeaders();
    const q = new URLSearchParams();
    if (params?.page !== undefined) q.set('page', String(params.page));
    if (params?.size !== undefined) q.set('size', String(params.size));
    if (params?.status && params.status !== 'ALL') q.set('status', params.status);

    try {
      const res = await adminFetch(`/api/v1/system-roles/automations/executions?${q.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (data?.content) return { content: data.content, totalElements: data.totalElements ?? data.content.length };
        if (Array.isArray(data)) return { content: data, totalElements: data.length };
      }
    } catch { /* fallback */ }
    return { content: [], totalElements: 0 };
  },

  async retryExecution(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/automations/executions/${id}/retry`, headers, {
        method: 'POST',
      });
      return res?.ok || false;
    } catch { return false; }
  },

  async executeDryRun(payload: WorkflowDryRunPayload): Promise<WorkflowDryRunResult | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/workflows/dry-run', headers, {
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

  async getCatalog(): Promise<AutomationCatalogItem | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/workflows/catalog', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch { /* fallback */ }
    return null;
  },

  async validateDefinition(payload: Record<string, unknown>): Promise<{ valid: boolean; errors?: string[] }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/workflows/validate', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      if (res?.ok) return (await res.json()).data || (await res.json());
    } catch { /* fallback */ }
    return { valid: false, errors: ['Failed to reach validation service'] };
  },
};
