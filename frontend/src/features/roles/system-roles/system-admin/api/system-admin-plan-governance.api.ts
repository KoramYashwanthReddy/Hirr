import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { PlanFeatureConfigItem, PlanVersionDiffResult, PlanVersionRecord } from '../types/system-admin-plan-builder.types';

const BASE = '/api/super-admin/subscription/plan-builder';

async function unwrap<T>(res: Response | null, fallbackMsg: string): Promise<T> {
  if (!res) throw new Error(fallbackMsg);
  const body = (await res.json().catch(() => null)) as { data?: T; message?: string; success?: boolean } | null;
  if (!res.ok || body?.success === false) {
    throw new Error(body?.message || `${fallbackMsg} (HTTP ${res.status})`);
  }
  return (body?.data ?? body) as T;
}

export const systemAdminPlanGovernanceApi = {
  async getVersions(planId: number): Promise<PlanVersionRecord[]> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`${BASE}/plans/${planId}/versions`, headers);
    const data = await unwrap<PlanVersionRecord[]>(res, 'Failed to load plan versions');
    return Array.isArray(data) ? data : [];
  },

  async saveDraftVersion(planId: number, version: number, features: PlanFeatureConfigItem[], changeNotes: string): Promise<PlanVersionRecord> {
    const headers = await ensureAdminAuthHeaders();
    const q = changeNotes ? `?changeNotes=${encodeURIComponent(changeNotes)}` : '';
    const res = await adminFetch(`${BASE}/plans/${planId}/versions/draft${q}`, headers, {
      method: 'POST',
      body: JSON.stringify({ planId, version, features }),
    });
    return unwrap<PlanVersionRecord>(res, 'Failed to save draft version');
  },

  async previewDiff(planId: number, versionId: number): Promise<PlanVersionDiffResult> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`${BASE}/plans/${planId}/versions/${versionId}/preview`, headers);
    return unwrap<PlanVersionDiffResult>(res, 'Failed to load version diff');
  },

  async runVersionAction(
    planId: number,
    versionId: number,
    action: 'validate' | 'submit' | 'approve' | 'reject' | 'activate' | 'restore' | 'deprecate' | 'retire',
    param?: string,
  ): Promise<unknown> {
    const headers = await ensureAdminAuthHeaders();
    const qs = param ? `?reason=${encodeURIComponent(param)}&changeNotes=${encodeURIComponent(param)}` : '';
    const res = await adminFetch(`${BASE}/plans/${planId}/versions/${versionId}/${action}${qs}`, headers, {
      method: 'POST',
      body: action === 'approve' ? JSON.stringify({ notes: param || 'Approved via Plan Builder' }) : undefined,
    });
    return unwrap<unknown>(res, `Failed to ${action} version`);
  },
};
