import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CreateContractPayload, EnterpriseContractItem } from '../types/system-admin-enterprise.types';

type JsonRecord = Record<string, unknown>;

function mapContract(c: JsonRecord, idx: number): EnterpriseContractItem {
  return {
    id: (c.id as number | string) ?? idx,
    contractNumber: String(c.contractNumber ?? c.reference ?? `ENT-${c.id ?? idx + 1}`),
    organizationId: (c.organizationId ?? c.companyId ?? '') as number | string,
    organizationName: String(c.organizationName ?? c.companyName ?? `Organization #${c.organizationId ?? idx + 1}`),
    status: String(c.status ?? 'DRAFT').toUpperCase(),
    currency: String(c.currency ?? 'INR'),
    annualContractValue: Number(c.annualContractValue ?? c.acv ?? c.contractValue ?? 0),
    billingCycle: String(c.billingCycle ?? 'ANNUAL').toUpperCase(),
    effectiveFrom: String(c.effectiveFrom ?? c.startDate ?? '').slice(0, 10) || '—',
    effectiveTo: String(c.effectiveTo ?? c.endDate ?? '').slice(0, 10) || '—',
    createdAt: c.createdAt ? String(c.createdAt) : undefined,
  };
}

export const systemAdminContractsApi = {
  async listContracts(status?: string): Promise<EnterpriseContractItem[]> {
    const headers = await ensureAdminAuthHeaders();
    const q = status && status !== 'ALL' ? `?status=${encodeURIComponent(status)}` : '';
    try {
      const res = await adminFetch(`/api/v1/admin/enterprise-contracts${q}`, headers);
      if (res?.ok) {
        const body = (await res.json()) as { data?: JsonRecord | JsonRecord[] };
        const raw = body?.data;
        const list = Array.isArray((raw as JsonRecord)?.content)
          ? ((raw as JsonRecord).content as JsonRecord[])
          : Array.isArray(raw) ? raw : [];
        return list.map(mapContract);
      }
    } catch {
      // Return empty list
    }
    return [];
  },

  async createContract(payload: CreateContractPayload): Promise<{ success: boolean; error?: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/admin/enterprise-contracts', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      if (res?.ok) return { success: true };
      const body = (await res?.json().catch(() => null)) as { message?: string } | null;
      return { success: false, error: body?.message || `Failed to create contract (HTTP ${res?.status ?? 'error'})` };
    } catch {
      return { success: false, error: 'Network error while creating enterprise contract.' };
    }
  },

  async runLifecycleAction(
    contractId: number | string,
    action: 'submit' | 'approve' | 'reject' | 'publish' | 'suspend' | 'resume' | 'terminate',
    reason?: string,
  ): Promise<{ success: boolean; error?: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/admin/enterprise-contracts/${encodeURIComponent(String(contractId))}/${action}`, headers, {
        method: 'POST',
        body: JSON.stringify({ reason: reason || `Contract ${action} via Enterprise Console` }),
      });
      if (res?.ok) return { success: true };
      const body = (await res?.json().catch(() => null)) as { message?: string } | null;
      return { success: false, error: body?.message || `Contract ${action} failed` };
    } catch {
      return { success: false, error: `Network error executing ${action}` };
    }
  },
};
