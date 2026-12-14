import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';

export interface TaxJurisdictionItem {
  id: number | string;
  code: string;
  name: string;
  taxSystem: string;
  defaultRate: number;
  status: string;
}

export interface TaxRuleItem {
  id: number | string;
  jurisdictionCode: string;
  ruleName: string;
  ratePercent: number;
  status: string;
}

type JsonRecord = Record<string, unknown>;

export const systemAdminTaxApi = {
  async fetchTaxData(): Promise<{ jurisdictions: TaxJurisdictionItem[]; rules: TaxRuleItem[] }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const [jurRes, rulesRes] = await Promise.all([
        adminFetch('/api/v1/billing/admin/tax/jurisdictions', headers),
        adminFetch('/api/v1/billing/admin/tax/rules', headers),
      ]);
      const jurRaw = jurRes?.ok ? (await jurRes.json())?.data : null;
      const rulesRaw = rulesRes?.ok ? (await rulesRes.json())?.data : null;
      const jurList = Array.isArray((jurRaw as JsonRecord)?.content) ? ((jurRaw as JsonRecord).content as JsonRecord[]) : Array.isArray(jurRaw) ? (jurRaw as JsonRecord[]) : [];
      const rulesList = Array.isArray((rulesRaw as JsonRecord)?.content) ? ((rulesRaw as JsonRecord).content as JsonRecord[]) : Array.isArray(rulesRaw) ? (rulesRaw as JsonRecord[]) : [];
      return {
        jurisdictions: jurList.map((j, idx) => ({
          id: (j.id as number | string) ?? idx,
          code: String(j.code ?? j.countryCode ?? `JUR-${idx + 1}`),
          name: String(j.name ?? 'Jurisdiction'),
          taxSystem: String(j.taxSystem ?? j.taxType ?? 'GST'),
          defaultRate: Number(j.defaultRate ?? j.ratePercent ?? 18),
          status: String(j.status ?? 'ACTIVE').toUpperCase(),
        })),
        rules: rulesList.map((r, idx) => ({
          id: (r.id as number | string) ?? idx,
          jurisdictionCode: String(r.jurisdictionCode ?? r.countryCode ?? 'IN'),
          ruleName: String(r.ruleName ?? r.name ?? `Rule #${idx + 1}`),
          ratePercent: Number(r.ratePercent ?? r.rate ?? 18),
          status: String(r.status ?? 'DRAFT').toUpperCase(),
        })),
      };
    } catch {
      return { jurisdictions: [], rules: [] };
    }
  },

  async simulateTax(amount: number, countryCode: string, taxId?: string): Promise<JsonRecord | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/billing/admin/tax/simulate', headers, {
        method: 'POST',
        body: JSON.stringify({ amount, countryCode, customerTaxId: taxId || undefined }),
      });
      if (res?.ok) return ((await res.json())?.data as JsonRecord) ?? null;
    } catch {
      // ignore
    }
    return null;
  },

  async runRuleAction(ruleId: number | string, action: 'publish' | 'retire'): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/billing/admin/tax/rules/${encodeURIComponent(String(ruleId))}/${action}`, headers, { method: 'POST' });
      return Boolean(res?.ok);
    } catch {
      return false;
    }
  },
};
