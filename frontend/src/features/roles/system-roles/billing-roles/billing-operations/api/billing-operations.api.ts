import { ensureAdminAuthHeaders, adminFetch } from '../../../system-admin/api/system-admin.api';
import { BillingOpsMetrics, UncollectedInvoiceItem } from '../types/billing-operations.types';
import { DEFAULT_BILLING_OPS_METRICS } from '../data/billing-operations.data';

type JsonRecord = Record<string, unknown>;

function mapDunningStage(raw: unknown): UncollectedInvoiceItem['dunningStage'] {
  const s = String(raw ?? '').toUpperCase();
  if (s.includes('GRACE')) return 'GRACE_PERIOD';
  if (s.includes('3')) return 'STAGE_3';
  if (s.includes('2')) return 'STAGE_2';
  return 'STAGE_1';
}

function mapInvoiceStatus(raw: unknown): UncollectedInvoiceItem['status'] {
  const s = String(raw ?? '').toUpperCase();
  if (s.includes('FAIL')) return 'FAILED_RETRY';
  if (s.includes('PENDING')) return 'PENDING_CAPTURE';
  return 'OVERDUE';
}

export const billingOperationsApi = {
  fetchMetrics: async (): Promise<BillingOpsMetrics> => {
    const headers = await ensureAdminAuthHeaders();
    try {
      const [overviewRes, casesRes, reconRes] = await Promise.all([
        adminFetch('/api/super-admin/billing/operations/overview', headers),
        adminFetch('/api/super-admin/billing/recovery/cases', headers),
        adminFetch('/api/super-admin/billing/reconciliation/metrics', headers),
      ]);
      const overview = overviewRes?.ok ? ((await overviewRes.json())?.data as JsonRecord) ?? {} : {};
      const casesRaw = casesRes?.ok ? (await casesRes.json())?.data : null;
      const casesList = Array.isArray((casesRaw as JsonRecord)?.content)
        ? ((casesRaw as JsonRecord).content as JsonRecord[])
        : Array.isArray(casesRaw) ? (casesRaw as JsonRecord[]) : [];
      const recon = reconRes?.ok ? ((await reconRes.json())?.data as JsonRecord) ?? {} : {};

      const invoices: UncollectedInvoiceItem[] = casesList.length > 0
        ? casesList.slice(0, 20).map((c, idx) => ({
            id: String(c.id ?? idx),
            companyName: String(c.companyName ?? c.customerName ?? `Tenant #${c.companyId ?? idx + 1}`),
            invoiceNumber: String(c.invoiceNumber ?? c.reference ?? `INV-${c.id ?? idx}`),
            amountDue: Number(c.amountDue ?? c.amount ?? 0),
            dueDate: String(c.nextRetryAt ?? c.dueDate ?? '').slice(0, 10) || 'Pending',
            dunningStage: mapDunningStage(c.stage ?? c.status),
            status: mapInvoiceStatus(c.status),
          }))
        : DEFAULT_BILLING_OPS_METRICS.invoices;

      const uncollected = Number(overview.uncollectedAmount ?? overview.overdueAmount ?? 0);
      const reconciledToday = Number(recon.reconciledTodayAmount ?? recon.matchedAmount ?? 0);
      return {
        uncollectedTotalFormatted: uncollected > 0 ? `₹${uncollected.toLocaleString('en-IN')}` : DEFAULT_BILLING_OPS_METRICS.uncollectedTotalFormatted,
        pendingInvoicesCount: Number(overview.pendingInvoices ?? overview.openRecoveryCases ?? invoices.length),
        dunningRecoveryRatePct: Number(overview.recoveryRatePercent ?? DEFAULT_BILLING_OPS_METRICS.dunningRecoveryRatePct),
        invoices,
        reconciliation: {
          reconciledTodayFormatted: reconciledToday > 0 ? `₹${reconciledToday.toLocaleString('en-IN')}` : DEFAULT_BILLING_OPS_METRICS.reconciliation.reconciledTodayFormatted,
          gatewayDiscrepancyCount: Number(recon.openDiscrepancies ?? recon.discrepancyCount ?? DEFAULT_BILLING_OPS_METRICS.reconciliation.gatewayDiscrepancyCount),
          unallocatedCreditsCount: Number(recon.unallocatedCredits ?? DEFAULT_BILLING_OPS_METRICS.reconciliation.unallocatedCreditsCount),
          settlementBatchStatus: String(recon.batchStatus ?? 'SETTLED').toUpperCase() === 'PENDING_BATCH' ? 'PENDING_BATCH' : 'SETTLED',
        },
      };
    } catch {
      return DEFAULT_BILLING_OPS_METRICS;
    }
  },
  triggerManualCapture: async (invoiceId: string): Promise<{ success: boolean; message: string }> => {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/super-admin/billing/operations/actions', headers, {
        method: 'POST',
        body: JSON.stringify({ action: 'RETRY_PAYMENT', targetId: invoiceId, targetType: 'INVOICE' }),
      });
      if (res?.ok) {
        return { success: true, message: `Manual capture for invoice ${invoiceId} dispatched via primary gateway.` };
      }
      return { success: false, message: `Manual capture returned HTTP ${res?.status ?? 'error'}.` };
    } catch {
      return { success: false, message: `Failed to dispatch manual capture for invoice ${invoiceId}.` };
    }
  },
};
