import React from 'react';
import { useSystemAdminReferralFinance } from '../../hooks/useSystemAdminReferralFinance';
import { ReferralFinancialLedgerTable } from '../../components/referrals/ReferralFinancialLedgerTable';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../sections';
import { RefreshCw } from 'lucide-react';

export const SystemAdminReferralFinancialPage: React.FC = () => {
  const { ledger, reconciliation, runReconciliation, loading, error, refresh } =
    useSystemAdminReferralFinance();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Financial &amp; Liability Ledger">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Referral Financial &amp; Liability Ledger</h1>
            <p className="text-xs text-slate-500 mt-0.5">Authoritative balance reconciliation, escrow reserves, and monthly payout commitments.</p>
          </div>
          <button type="button" onClick={refresh} className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
            <RefreshCw className="w-4 h-4" />
          </button>
        </div>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Reconciling escrow balances...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <ReferralFinancialLedgerTable
            ledger={ledger}
            reconciliation={reconciliation}
            onRunReconciliation={runReconciliation}
          />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
