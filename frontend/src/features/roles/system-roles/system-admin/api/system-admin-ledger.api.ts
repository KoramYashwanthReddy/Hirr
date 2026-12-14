import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';

export interface LedgerEntryItem {
  id: number | string;
  entryNumber: string;
  billingAccountId: number | string;
  entryType: string;
  amount: number;
  currency: string;
  description: string;
  createdAt: string;
}

export interface LedgerAdjustmentItem {
  id: number | string;
  billingAccountId: number | string;
  adjustmentType: string;
  amount: number;
  currency: string;
  reason: string;
  status: string;
}

type JsonRecord = Record<string, unknown>;

export const systemAdminLedgerApi = {
  async fetchLedger(): Promise<{ entries: LedgerEntryItem[]; adjustments: LedgerAdjustmentItem[] }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const [entRes, adjRes] = await Promise.all([
        adminFetch('/api/v1/billing/admin/ledger/entries', headers),
        adminFetch('/api/v1/billing/admin/ledger/adjustments', headers),
      ]);
      const entRaw = entRes?.ok ? (await entRes.json())?.data : null;
      const adjRaw = adjRes?.ok ? (await adjRes.json())?.data : null;
      const entList = Array.isArray((entRaw as JsonRecord)?.content) ? ((entRaw as JsonRecord).content as JsonRecord[]) : Array.isArray(entRaw) ? (entRaw as JsonRecord[]) : [];
      const adjList = Array.isArray((adjRaw as JsonRecord)?.content) ? ((adjRaw as JsonRecord).content as JsonRecord[]) : Array.isArray(adjRaw) ? (adjRaw as JsonRecord[]) : [];
      return {
        entries: entList.map((e, idx) => ({
          id: (e.id as number | string) ?? idx,
          entryNumber: String(e.entryNumber ?? e.reference ?? `LED-${e.id ?? idx + 1}`),
          billingAccountId: (e.billingAccountId ?? '—') as number | string,
          entryType: String(e.entryType ?? 'CHARGE').toUpperCase(),
          amount: Number(e.amount ?? 0),
          currency: String(e.currency ?? 'INR'),
          description: String(e.description ?? 'Ledger entry'),
          createdAt: String(e.createdAt ?? '').slice(0, 10) || '—',
        })),
        adjustments: adjList.map((a, idx) => ({
          id: (a.id as number | string) ?? idx,
          billingAccountId: (a.billingAccountId ?? '—') as number | string,
          adjustmentType: String(a.adjustmentType ?? 'CREDIT').toUpperCase(),
          amount: Number(a.amount ?? 0),
          currency: String(a.currency ?? 'INR'),
          reason: String(a.reason ?? 'Manual adjustment'),
          status: String(a.status ?? 'PENDING').toUpperCase(),
        })),
      };
    } catch {
      return { entries: [], adjustments: [] };
    }
  },

  async createAdjustment(billingAccountId: number, adjustmentType: string, amount: number, reason: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/billing/admin/ledger/adjustments', headers, {
        method: 'POST',
        body: JSON.stringify({ billingAccountId, adjustmentType, amount, reason }),
      });
      return Boolean(res?.ok);
    } catch {
      return false;
    }
  },

  async reviewAdjustment(id: number | string, action: 'approve' | 'reverse'): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/billing/admin/ledger/adjustments/${encodeURIComponent(String(id))}/${action}`, headers, {
        method: 'POST',
        body: JSON.stringify({ notes: `Ledger adjustment ${action} via Finance Console` }),
      });
      return Boolean(res?.ok);
    } catch {
      return false;
    }
  },
};
