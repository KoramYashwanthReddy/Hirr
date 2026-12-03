import React from 'react';
import { useSystemAdminReferralFinance } from '../../../system-admin/hooks/useSystemAdminReferralFinance';
import { ReferralFinancialLedgerTable } from '../../../system-admin/components/referrals/ReferralFinancialLedgerTable';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw, Landmark, AlertTriangle } from 'lucide-react';

export interface SystemReferralFinancialPageProps {
  activeRole?: string;
}

export const SystemReferralFinancialPage: React.FC<SystemReferralFinancialPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { ledger, reconciliation, runReconciliation, loading, error, refresh } =
    useSystemAdminReferralFinance();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Financial &amp; Liability Ledger">
      <main className={systemAdminStyles.main}>
        {/* Enterprise Header Section */}
        <section className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-2 border-b border-slate-200/80">
          <div className="space-y-1">
            <div className="flex items-center gap-2.5">
              <h1 className="font-['Space_Grotesk'] text-2xl font-bold text-slate-900 tracking-tight">
                Referral Financial &amp; Liability Ledger
              </h1>
              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                <Landmark className="w-3.5 h-3.5" />
                Statutory Escrow Oversight
              </span>
            </div>
            <p className="font-['DM_Sans'] text-xs text-slate-500 max-w-2xl">
              Authoritative non-monetary credit accounting, double-entry escrow reserves, payout liability forecasts, and settlement reconciliation.
            </p>
          </div>

          <button
            type="button"
            onClick={refresh}
            disabled={loading}
            aria-label="Refresh financial ledger"
            className="p-2 rounded-xl border border-slate-200 bg-white text-slate-600 hover:bg-slate-50 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 transition-all cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed shadow-2xs self-start sm:self-center"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin text-blue-600' : ''}`} />
          </button>
        </section>

        {/* Enterprise UI States */}
        {loading ? (
          <section
            className="p-12 text-center text-slate-500 bg-white rounded-2xl border border-slate-200 shadow-2xs"
            role="status"
            aria-live="polite"
          >
            <div className="w-9 h-9 border-2 border-emerald-600 border-t-transparent rounded-full animate-spin mx-auto mb-3" />
            <p className="font-['Space_Grotesk'] text-sm font-semibold text-slate-800">
              Reconciling Escrow &amp; Double-Entry Balances
            </p>
            <p className="font-['DM_Sans'] text-xs text-slate-400 mt-1">
              Verifying platform liabilities, mature reward locks, and financial ledger integrity...
            </p>
          </section>
        ) : error ? (
          <section
            className="p-5 bg-rose-50 border border-rose-200 rounded-2xl text-rose-800 text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-3 shadow-2xs"
            role="alert"
          >
            <div className="flex items-center gap-3">
              <AlertTriangle className="w-5 h-5 text-rose-600 shrink-0" />
              <div>
                <p className="font-semibold text-rose-900">Ledger Reconciliation Failed</p>
                <p className="text-rose-700 mt-0.5">{error}</p>
              </div>
            </div>
            <button
              type="button"
              onClick={refresh}
              className="px-3.5 py-1.5 bg-rose-600 hover:bg-rose-700 text-white font-semibold rounded-lg transition-colors cursor-pointer text-xs self-start sm:self-auto shrink-0 shadow-2xs"
            >
              Retry
            </button>
          </section>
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

export const SystemAdminReferralFinancialPage = SystemReferralFinancialPage;
