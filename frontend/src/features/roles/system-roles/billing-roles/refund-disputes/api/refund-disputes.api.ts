import { ensureAdminAuthHeaders, adminFetch } from '../../../system-admin/api/system-admin.api';
import {
  ChargebackDisputeItem,
  DisputeRefundApprovalItem,
  RefundDisputesMetrics,
} from '../types/refund-disputes.types';
import { DEFAULT_REFUND_DISPUTES_METRICS } from '../data/refund-disputes.data';

type JsonRecord = Record<string, unknown>;

function mapDisputeStatus(raw: unknown): ChargebackDisputeItem['status'] {
  const s = String(raw ?? '').toUpperCase();
  if (s.includes('WON')) return 'DISPUTE_WON';
  if (s.includes('LOST')) return 'DISPUTE_LOST';
  if (s.includes('SUBMIT')) return 'SUBMITTED_TO_BANK';
  return 'EVIDENCE_REQUIRED';
}

function mapApprovalStatus(raw: unknown): DisputeRefundApprovalItem['status'] {
  const s = String(raw ?? '').toUpperCase();
  if (s.includes('APPROV') || s.includes('COMPLET')) return 'APPROVED';
  if (s.includes('REJECT') || s.includes('FAIL')) return 'REJECTED';
  return 'PENDING_APPROVAL';
}

export const refundDisputesApi = {
  fetchMetrics: async (): Promise<RefundDisputesMetrics> => {
    const headers = await ensureAdminAuthHeaders();
    try {
      const [metricsRes, refundsRes, disputesRes] = await Promise.all([
        adminFetch('/api/super-admin/billing/refunds/metrics', headers),
        adminFetch('/api/super-admin/billing/refunds/list', headers),
        adminFetch('/api/v1/support/billing/disputes', headers),
      ]);
      const metrics = metricsRes?.ok ? ((await metricsRes.json())?.data as JsonRecord) ?? {} : {};
      const refundsRaw = refundsRes?.ok ? (await refundsRes.json())?.data : null;
      const refundList = Array.isArray((refundsRaw as JsonRecord)?.content)
        ? ((refundsRaw as JsonRecord).content as JsonRecord[])
        : Array.isArray(refundsRaw) ? (refundsRaw as JsonRecord[]) : [];
      const disputesRaw = disputesRes?.ok ? (await disputesRes.json())?.data : null;
      const disputeList = Array.isArray((disputesRaw as JsonRecord)?.content)
        ? ((disputesRaw as JsonRecord).content as JsonRecord[])
        : Array.isArray(disputesRaw) ? (disputesRaw as JsonRecord[]) : [];

      const disputes: ChargebackDisputeItem[] = disputeList.length > 0
        ? disputeList.map((d, idx) => ({
            id: String(d.id ?? idx),
            disputeCaseNumber: String(d.reference ?? d.disputeReference ?? `DSP-${d.id ?? idx}`),
            originalChargeAmount: Number(d.amount ?? d.disputedAmount ?? 0),
            customerClaimReason: String(d.reason ?? d.category ?? 'Billing dispute'),
            cardNetwork: String(d.cardNetwork ?? 'VISA').toUpperCase() === 'MASTERCARD' ? 'MASTERCARD' : 'VISA',
            submissionDeadline: String(d.dueAt ?? d.deadline ?? '').slice(0, 10) || 'TBD',
            status: mapDisputeStatus(d.status),
          }))
        : DEFAULT_REFUND_DISPUTES_METRICS.disputes;

      const refundApprovals: DisputeRefundApprovalItem[] = refundList.length > 0
        ? refundList.map((r, idx) => ({
            id: String(r.id ?? idx),
            companyName: String(r.companyName ?? r.customerName ?? r.refundNo ?? `Refund #${r.id ?? idx}`),
            requestedAmount: Number(r.requestedAmount ?? r.amount ?? 0),
            reason: String(r.reason ?? 'Customer refund request'),
            riskScorePct: Number(r.riskScore ?? 15),
            requestedAt: String(r.requestedAt ?? r.createdAt ?? '').slice(0, 10) || 'Recent',
            status: mapApprovalStatus(r.approvalStatus ?? r.status),
          }))
        : DEFAULT_REFUND_DISPUTES_METRICS.refundApprovals;

      const disputedVol = Number(metrics.totalRefundedAmount ?? metrics.disputedVolume ?? 0);
      return {
        activeDisputesCount: disputes.length,
        disputedVolumeFormatted: disputedVol > 0 ? `₹${disputedVol.toLocaleString('en-IN')}` : DEFAULT_REFUND_DISPUTES_METRICS.disputedVolumeFormatted,
        chargebackWinRatePct: Number(metrics.winRatePct ?? DEFAULT_REFUND_DISPUTES_METRICS.chargebackWinRatePct),
        pendingRefundApprovalsCount: refundApprovals.filter((r) => r.status === 'PENDING_APPROVAL').length,
        disputes,
        refundApprovals,
      };
    } catch {
      return DEFAULT_REFUND_DISPUTES_METRICS;
    }
  },
  approveRefund: async (refundId: string): Promise<{ success: boolean; message: string }> => {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/super-admin/billing/refunds/${encodeURIComponent(refundId)}/approve`, headers, {
        method: 'POST',
        body: JSON.stringify({ notes: 'Approved via Refund & Disputes Console' }),
      });
      if (res?.ok) {
        return { success: true, message: `Refund ${refundId} approved and submitted to payment gateway.` };
      }
      return { success: false, message: `Approve refund returned HTTP ${res?.status ?? 'error'}.` };
    } catch {
      return { success: false, message: `Failed to approve refund ${refundId}.` };
    }
  },
};
