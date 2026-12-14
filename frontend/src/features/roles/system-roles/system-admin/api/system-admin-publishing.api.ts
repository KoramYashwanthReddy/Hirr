import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';

export interface PlanReleaseItem {
  id: number | string;
  planId: number | string;
  planName: string;
  versionNumber: string;
  status: string;
  validationStatus: string;
  scheduledAt?: string;
  updatedAt: string;
}

type JsonRecord = Record<string, unknown>;

export const systemAdminPublishingApi = {
  async listReleases(): Promise<PlanReleaseItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const [ovRes, plansRes] = await Promise.all([
        adminFetch('/api/super-admin/billing/publishing/overview', headers),
        adminFetch('/api/super-admin/subscription/plan-builder/plans', headers),
      ]);
      const ov = ovRes?.ok ? ((await ovRes.json())?.data as JsonRecord) ?? {} : {};
      const ovVersions = (ov.pendingVersions || ov.recentVersions || ov.versions) as JsonRecord[] | undefined;
      if (Array.isArray(ovVersions) && ovVersions.length > 0) {
        return ovVersions.map((r, idx) => ({
          id: (r.id as number | string) ?? idx,
          planId: (r.planId ?? r.id ?? idx) as number | string,
          planName: String(r.planName ?? r.name ?? `Plan #${r.planId ?? idx + 1}`),
          versionNumber: `v${r.versionNumber ?? r.version ?? 1}`,
          status: String(r.status ?? 'DRAFT').toUpperCase(),
          validationStatus: String(r.validationStatus ?? 'READY').toUpperCase(),
          scheduledAt: r.scheduledPublishAt ? String(r.scheduledPublishAt).slice(0, 16).replace('T', ' ') : undefined,
          updatedAt: String(r.updatedAt ?? r.createdAt ?? '').slice(0, 10) || '—',
        }));
      }
      const plansRaw = plansRes?.ok ? ((await plansRes.json())?.data as JsonRecord[]) ?? [] : [];
      const versionLists = await Promise.all(
        (Array.isArray(plansRaw) ? plansRaw : []).map(async (p) => {
          const vRes = await adminFetch(`/api/super-admin/subscription/plan-builder/plans/${p.id}/versions`, headers);
          const vList = vRes?.ok ? ((await vRes.json())?.data as JsonRecord[]) ?? [] : [];
          return (Array.isArray(vList) ? vList : []).map((v) => ({
            id: (v.id as number | string) ?? p.id as number,
            planId: p.id as number,
            planName: String(p.name ?? `Plan #${p.id}`),
            versionNumber: `v${v.versionNumber ?? 1}`,
            status: String(v.status ?? 'DRAFT').toUpperCase(),
            validationStatus: String(v.validationStatus ?? 'READY').toUpperCase(),
            scheduledAt: v.scheduledPublishAt ? String(v.scheduledPublishAt).slice(0, 16).replace('T', ' ') : undefined,
            updatedAt: String(v.updatedAt ?? v.createdAt ?? '').slice(0, 10) || '—',
          }));
        }),
      );
      return versionLists.flat();
    } catch {
      return [];
    }
  },

  async runVersionAction(
    _planId: number | string,
    versionId: number | string,
    action: 'validate' | 'publish' | 'deprecate',
  ): Promise<{ success: boolean; message: string }> {
    const headers = await ensureAdminAuthHeaders();
    const endpoint = action === 'publish' ? 'publish-now' : action;
    try {
      const res = await adminFetch(
        `/api/super-admin/billing/publishing/plans/${encodeURIComponent(String(versionId))}/${endpoint}`,
        headers,
        { method: 'POST' },
      );
      if (res?.ok) return { success: true, message: `Plan version ${action} completed.` };
      return { success: false, message: `Plan version ${action} failed (HTTP ${res?.status ?? 'error'}).` };
    } catch {
      return { success: false, message: `Network error executing ${action}.` };
    }
  },
};
