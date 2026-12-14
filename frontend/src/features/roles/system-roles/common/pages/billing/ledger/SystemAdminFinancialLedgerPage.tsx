import React, { useCallback, useEffect, useState } from 'react';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { LedgerAdjustmentItem, LedgerEntryItem, systemAdminLedgerApi } from '../../../../system-admin/api/system-admin-ledger.api';
import { FinancialLedgerPanel } from '../../../../system-admin/components/billing/FinancialLedgerPanel';
import { BookOpen } from 'lucide-react';

export interface SystemAdminFinancialLedgerPageProps {
  activeRole?: string;
}

export const SystemAdminFinancialLedgerPage: React.FC<SystemAdminFinancialLedgerPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const [data, setData] = useState<{ entries: LedgerEntryItem[]; adjustments: LedgerAdjustmentItem[] }>({ entries: [], adjustments: [] });
  const [loading, setLoading] = useState(true);
  const [feedback, setFeedback] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setData(await systemAdminLedgerApi.fetchLedger());
    setLoading(false);
  }, []);

  useEffect(() => { load(); }, [load]);

  const handleCreate = async (accountId: number, type: string, amount: number, reason: string) => {
    const ok = await systemAdminLedgerApi.createAdjustment(accountId, type, amount, reason);
    setFeedback(ok ? 'Ledger adjustment submitted.' : 'Failed to submit adjustment.');
    if (ok) await load();
    return ok;
  };

  const handleReview = async (id: number | string, action: 'approve' | 'reverse') => {
    const ok = await systemAdminLedgerApi.reviewAdjustment(id, action);
    setFeedback(ok ? `Adjustment ${action}d.` : `Failed to ${action} adjustment.`);
    if (ok) await load();
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Financial Ledger & Adjustments">
      <main className={systemAdminStyles.main}>
        <div className="flex items-center gap-2.5">
          <BookOpen className="w-5 h-5 text-blue-600" />
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Financial Ledger &amp; Journal Adjustments</h1>
            <p className="text-xs text-slate-500 mt-0.5">Immutable billing journal entries, manual credit/debit adjustments, and dual-control approvals.</p>
          </div>
        </div>
        {feedback && <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 text-xs">{feedback}</div>}
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200 text-xs">Loading financial ledger…</div>
        ) : (
          <FinancialLedgerPanel entries={data.entries} adjustments={data.adjustments} onCreateAdjustment={handleCreate} onReviewAdjustment={handleReview} />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
