import { ensureAdminAuthHeaders, adminFetch } from '../../../system-admin/api/system-admin.api';
import { RevenueTaxMetrics, StatutoryTaxNexusItem } from '../types/revenue-tax.types';
import { DEFAULT_REVENUE_TAX_METRICS } from '../data/revenue-tax.data';

type JsonRecord = Record<string, unknown>;

function mapTaxType(raw: unknown): StatutoryTaxNexusItem['taxType'] {
  const s = String(raw ?? '').toUpperCase();
  if (s.includes('EU')) return 'EU_VAT';
  if (s.includes('UK')) return 'UK_VAT';
  if (s.includes('US')) return 'US_SALES_TAX';
  return 'INDIA_GST';
}

export const revenueTaxApi = {
  fetchMetrics: async (): Promise<RevenueTaxMetrics> => {
    const headers = await ensureAdminAuthHeaders();
    try {
      const [revRes, taxMetricsRes, jurisdictionsRes] = await Promise.all([
        adminFetch('/api/super-admin/billing/analytics/summary', headers),
        adminFetch('/api/v1/billing/admin/tax/metrics', headers),
        adminFetch('/api/v1/billing/admin/tax/jurisdictions', headers),
      ]);
      const rev = revRes?.ok ? ((await revRes.json())?.data as JsonRecord) ?? {} : {};
      const taxMetrics = taxMetricsRes?.ok ? ((await taxMetricsRes.json())?.data as JsonRecord) ?? {} : {};
      const jurRaw = jurisdictionsRes?.ok ? (await jurisdictionsRes.json())?.data : null;
      const jurList = Array.isArray((jurRaw as JsonRecord)?.content)
        ? ((jurRaw as JsonRecord).content as JsonRecord[])
        : Array.isArray(jurRaw) ? (jurRaw as JsonRecord[]) : [];

      const taxNexus: StatutoryTaxNexusItem[] = jurList.length > 0
        ? jurList.map((j, idx) => ({
            id: String(j.id ?? idx),
            jurisdiction: String(j.name ?? j.countryCode ?? j.code ?? 'Jurisdiction'),
            taxType: mapTaxType(j.taxType ?? j.taxSystem),
            ratePct: Number(j.defaultRate ?? j.ratePercent ?? 18),
            nexusEstablished: Boolean(j.active ?? true),
            complianceStatus: String(j.status ?? 'ACTIVE').toUpperCase() === 'ACTIVE' ? 'CURRENT' : 'FILING_PENDING',
          }))
        : DEFAULT_REVENUE_TAX_METRICS.taxNexus;

      const mrr = Number(rev.currentMrr ?? 0);
      const deferred = Number(rev.deferredRevenue ?? 0);
      return {
        monthlyRecognizedRevenueFormatted: mrr > 0 ? `₹${mrr.toLocaleString('en-IN')}` : DEFAULT_REVENUE_TAX_METRICS.monthlyRecognizedRevenueFormatted,
        deferredRevenueBalanceFormatted: deferred > 0 ? `₹${deferred.toLocaleString('en-IN')}` : DEFAULT_REVENUE_TAX_METRICS.deferredRevenueBalanceFormatted,
        activeTaxJurisdictionsCount: Number(taxMetrics.activeJurisdictions ?? taxNexus.length),
        effectiveTaxRatePct: Number(taxMetrics.effectiveRatePct ?? DEFAULT_REVENUE_TAX_METRICS.effectiveTaxRatePct),
        waterfall: DEFAULT_REVENUE_TAX_METRICS.waterfall,
        taxNexus,
      };
    } catch {
      return DEFAULT_REVENUE_TAX_METRICS;
    }
  },
  recalculateAmortization: async (): Promise<{ success: boolean; message: string }> => {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/super-admin/billing/analytics/snapshots/generate', headers, {
        method: 'POST',
      });
      if (res?.ok) {
        return { success: true, message: 'Revenue snapshot & deferred amortization recalculated successfully.' };
      }
      return { success: false, message: `Recalculation returned HTTP ${res?.status ?? 'error'}.` };
    } catch {
      return { success: false, message: 'Failed to trigger revenue snapshot recalculation.' };
    }
  },
};
