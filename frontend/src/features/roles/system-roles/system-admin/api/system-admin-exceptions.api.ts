import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CreateExceptionPayload, SubscriptionExceptionItem } from '../types/system-admin-enterprise.types';

type JsonRecord = Record<string, unknown>;

function mapException(e: JsonRecord, idx: number): SubscriptionExceptionItem {
  return {
    id: (e.id as number | string) ?? idx,
    organizationId: (e.organizationId ?? e.companyId ?? '') as number | string,
    organizationName: String(e.organizationName ?? e.companyName ?? `Organization #${e.organizationId ?? idx + 1}`),
    exceptionType: String(e.exceptionType ?? e.type ?? 'QUOTA_OVERRIDE').toUpperCase(),
    featureOrMetric: String(e.featureOrMetric ?? e.featureCode ?? e.metricKey ?? 'ENTITLEMENT'),
    overrideValue: String(e.overrideValue ?? e.value ?? '—'),
    status: String(e.status ?? 'PENDING').toUpperCase(),
    requestedBy: e.requestedBy ? String(e.requestedBy) : undefined,
    reason: String(e.reason ?? '—'),
    expiresAt: e.expiresAt ? String(e.expiresAt).slice(0, 10) : undefined,
  };
}

export const systemAdminExceptionsApi = {
  async listExceptions(status?: string): Promise<SubscriptionExceptionItem[]> {
    const headers = await ensureAdminAuthHeaders();
    const q = status && status !== 'ALL' ? `?status=${encodeURIComponent(status)}` : '';
    try {
      const res = await adminFetch(`/api/v1/admin/subscription-exceptions${q}`, headers);
      if (res?.ok) {
        const body = (await res.json()) as { data?: JsonRecord | JsonRecord[] };
        const raw = body?.data;
        const list = Array.isArray((raw as JsonRecord)?.content)
          ? ((raw as JsonRecord).content as JsonRecord[])
          : Array.isArray(raw) ? raw : [];
        return list.map(mapException);
      }
    } catch {
      // Return empty list
    }
    return [];
  },

  async createException(payload: CreateExceptionPayload): Promise<{ success: boolean; error?: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/admin/subscription-exceptions', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      if (res?.ok) return { success: true };
      const body = (await res?.json().catch(() => null)) as { message?: string } | null;
      return { success: false, error: body?.message || `Failed to create exception (HTTP ${res?.status ?? 'error'})` };
    } catch {
      return { success: false, error: 'Network error while creating subscription exception.' };
    }
  },

  async reviewException(
    exceptionId: number | string,
    action: 'approve' | 'reject' | 'revoke',
    notes?: string,
  ): Promise<{ success: boolean; error?: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/admin/subscription-exceptions/${encodeURIComponent(String(exceptionId))}/${action}`, headers, {
        method: 'POST',
        body: JSON.stringify({ notes: notes || `Exception ${action} via Governance Console` }),
      });
      if (res?.ok) return { success: true };
      const body = (await res?.json().catch(() => null)) as { message?: string } | null;
      return { success: false, error: body?.message || `Exception ${action} failed` };
    } catch {
      return { success: false, error: `Network error executing ${action}` };
    }
  },
};
