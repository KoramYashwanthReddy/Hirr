import React, { useState } from 'react';
import { CheckCircle2, History, Receipt, RotateCcw, Sparkles, XCircle } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStatGrid } from '../metrics/CompanyStatGrid';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { KpiMetricItem } from '../../types/company-common.types';
import {
  CancellationPreview,
  CustomerTransaction,
  SubscriptionHistoryEvent,
  SubscriptionSummary,
} from '../../types/company-billing.types';

export interface SubscriptionOverviewPanelProps {
  subscription: SubscriptionSummary | null;
  history: SubscriptionHistoryEvent[];
  transactions?: CustomerTransaction[];
  onOpenUpgradeModal: () => void;
  onPreviewCancel: () => Promise<CancellationPreview>;
  onCancel: (reason: string) => Promise<void>;
  onReverseCancel: () => Promise<void>;
}

export const SubscriptionOverviewPanel: React.FC<SubscriptionOverviewPanelProps> = ({
  subscription,
  history,
  transactions = [],
  onOpenUpgradeModal,
  onPreviewCancel,
  onCancel,
  onReverseCancel,
}) => {
  const [busy, setBusy] = useState(false);
  const [cancelPreview, setCancelPreview] = useState<CancellationPreview | null>(null);
  const [cancelReason, setCancelReason] = useState('');
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const sub = subscription || {};
  const kpis: KpiMetricItem[] = [
    { label: 'Active Plan', value: sub.planName || 'None', subtext: sub.billingInterval || undefined, tone: 'blue' },
    { label: 'Subscription Status', value: sub.status || 'UNKNOWN', tone: sub.status === 'ACTIVE' ? 'green' : 'amber' },
    {
      label: 'Current Rate',
      value: sub.currentPrice !== undefined && sub.currency ? `${sub.currency} ${sub.currentPrice}` : '—',
      subtext: sub.autoRenew ? 'Auto-renew enabled' : 'Auto-renew off',
    },
    {
      label: 'Seats / Renewal',
      value: sub.maxSeats ? `${sub.seatCount ?? 0} / ${sub.maxSeats}` : (sub.renewalDate ? new Date(sub.renewalDate).toLocaleDateString() : '—'),
      subtext: sub.nextBillingDate ? `Next bill: ${new Date(sub.nextBillingDate).toLocaleDateString()}` : undefined,
    },
  ];

  const run = async (fn: () => Promise<void>, successMsg: string) => {
    setBusy(true);
    setError(null);
    setFeedback(null);
    try {
      await fn();
      setFeedback(successMsg);
      setCancelPreview(null);
    } catch (err) {
      setError((err as { message?: string })?.message || 'Action could not be completed.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-6">
      <CompanyStatGrid items={kpis} />
      {feedback && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700">{feedback}</div>}
      {error && <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700">{error}</div>}

      <section className={`${companyRoleStyles.card} space-y-4`}>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h3 className={companyRoleStyles.sectionTitle}>Plan Entitlements & Lifecycle</h3>
            {sub.pendingPlanName && (
              <p className="text-xs text-amber-600 mt-0.5">Scheduled change to {sub.pendingPlanName}</p>
            )}
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button type="button" onClick={onOpenUpgradeModal} className={companyRoleStyles.primaryBtn}>
              <Sparkles className="w-4 h-4" /> {sub.status === 'CANCELED' || sub.status === 'NONE' ? 'Subscribe / Upgrade Plan' : 'Upgrade Plan'}
            </button>
            {sub.canReverseCancellation && (
              <button type="button" disabled={busy} onClick={() => run(onReverseCancel, 'Cancellation reversed.')} className={companyRoleStyles.secondaryBtn}>
                <RotateCcw className="w-4 h-4" /> Resume Subscription
              </button>
            )}
            {sub.canCancel && !sub.isCancelScheduled && (
              <button type="button" disabled={busy} onClick={async () => setCancelPreview(await onPreviewCancel())} className={`${companyRoleStyles.secondaryBtn} text-red-600`}>
                <XCircle className="w-4 h-4" /> Cancel Subscription
              </button>
            )}
          </div>
        </div>

        {(sub.features || []).length > 0 && (
          <div className="flex flex-wrap gap-2">
            {sub.features!.map((f) => (
              <span key={f} className={`${companyRoleStyles.badge} gap-1.5`}>
                <CheckCircle2 className="w-3.5 h-3.5 text-[#2563EB]" /> {f}
              </span>
            ))}
          </div>
        )}

        {cancelPreview && (
          <div className="p-4 rounded-xl border border-red-200 dark:border-red-900 bg-red-50/50 dark:bg-red-950/20 space-y-3 text-xs">
            <div className="font-semibold text-red-700 dark:text-red-300">Confirm Subscription Cancellation</div>
            <p>{cancelPreview.message || `Effective date: ${cancelPreview.effectiveDate || 'End of billing period'}`}</p>
            <input value={cancelReason} onChange={(e) => setCancelReason(e.target.value)} placeholder="Reason for cancellation (optional)" className={companyRoleStyles.input} />
            <div className="flex gap-2">
              <button type="button" disabled={busy} onClick={() => run(() => onCancel(cancelReason || 'Customer requested'), 'Cancellation scheduled.')} className="px-3.5 py-2 rounded-lg text-xs font-medium bg-red-600 text-white hover:bg-red-700 cursor-pointer">
                Confirm Cancellation
              </button>
              <button type="button" onClick={() => setCancelPreview(null)} className={companyRoleStyles.secondaryBtn}>Keep Plan</button>
            </div>
          </div>
        )}
      </section>

      {history.length > 0 && (
        <section className={companyRoleStyles.card}>
          <div className="flex items-center gap-2 mb-3">
            <History className="w-4 h-4 text-[#2563EB]" />
            <h3 className={companyRoleStyles.sectionTitle}>Subscription Lifecycle History</h3>
          </div>
          <ul className="space-y-2 text-xs">
            {history.slice(0, 10).map((ev, i) => (
              <li key={ev.id ?? i} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] flex justify-between gap-3">
                <span><strong>{ev.eventType || 'EVENT'}</strong> — {ev.description || `${ev.previousStatus || ''} → ${ev.newStatus || ''}`}</span>
                <span className="font-mono text-[#71717A]">{ev.createdAt ? new Date(ev.createdAt).toLocaleDateString() : '—'}</span>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className={companyRoleStyles.card}>
        <div className="flex items-center gap-2 mb-3">
          <Receipt className="w-4 h-4 text-[#2563EB]" />
          <h3 className={companyRoleStyles.sectionTitle}>Payment Transactions</h3>
        </div>
        <CompanyDataTable<CustomerTransaction>
          rows={transactions}
          getRowKey={(r) => r.id}
          emptyTitle="No payment transactions"
          emptyMessage="Subscription payment transactions and receipts will appear here."
          columns={[
            { key: 'no', header: 'Transaction #', render: (r) => <span className="font-mono text-xs">{r.transactionNo || r.id}</span> },
            { key: 'plan', header: 'Plan / Type', render: (r) => r.planName || r.transactionType || '—' },
            { key: 'amount', header: 'Amount', render: (r) => <span className="font-mono text-xs">{r.currency || ''} {r.amount ?? 0}</span> },
            { key: 'provider', header: 'Provider', render: (r) => <span className="text-xs text-[#71717A]">{r.provider || '—'}</span> },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status || '—'}</span> },
            { key: 'date', header: 'Date', render: (r) => <span className="font-mono text-xs text-[#71717A]">{r.createdAt ? new Date(r.createdAt).toLocaleDateString() : '—'}</span> },
          ]}
        />
      </section>
    </div>
  );
};
