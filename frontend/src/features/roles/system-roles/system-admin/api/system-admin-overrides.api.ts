import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CompanyOverrideItem } from '../types/system-admin-billing.types';

export const systemAdminOverridesApi = {
  async getOverrides(): Promise<CompanyOverrideItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/admin/subscription-exceptions', headers);
      if (res?.ok) {
        const body = await res.json();
        const raw = body.data ?? body;
        const list = Array.isArray(raw?.content) ? raw.content : Array.isArray(raw) ? raw : [];
        return list.map((item: Record<string, unknown>, idx: number) => ({
          id: Number(item.id ?? idx + 1),
          companyId: Number(item.organizationId ?? item.companyId ?? 0),
          companyName: String(item.organizationName ?? item.companyName ?? `Company #${item.organizationId ?? idx + 1}`),
          overrideType: (String(item.exceptionType ?? item.overrideType ?? 'CUSTOM_LIMIT') as CompanyOverrideItem['overrideType']),
          featureKey: String(item.featureOrMetric ?? item.featureKey ?? 'ENTITLEMENT'),
          overrideValue: String(item.overrideValue ?? item.value ?? ''),
          reason: String(item.reason ?? ''),
          expiresAt: item.expiresAt ? String(item.expiresAt) : undefined,
        }));
      }
    } catch {
      // return empty
    }
    return [];
  },

  async createOverride(data: Partial<CompanyOverrideItem>): Promise<{ success: boolean; error?: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/super-admin/billing/entitlements/overrides', headers, {
        method: 'POST',
        body: JSON.stringify({
          billingAccountId: data.companyId,
          companyId: data.companyId,
          featureCode: data.featureKey,
          overrideType: data.overrideType || 'CUSTOM_LIMIT',
          overrideValue: data.overrideValue,
          reason: data.reason,
          expiresAt: data.expiresAt,
        }),
      });
      if (res?.ok) return { success: true };
      const body = (await res?.json().catch(() => null)) as { message?: string } | null;
      return { success: false, error: body?.message || `Failed to create override (HTTP ${res?.status ?? 'error'})` };
    } catch (err) {
      return { success: false, error: err instanceof Error ? err.message : 'Failed to create override' };
    }
  },

  async deleteOverride(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/super-admin/billing/entitlements/overrides/${id}`, headers, {
        method: 'DELETE',
      });
      return Boolean(res?.ok);
    } catch {
      return false;
    }
  },
};
