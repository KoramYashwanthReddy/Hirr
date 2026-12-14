import React from 'react';
import { useSystemAdminReconciliation } from '../../../../system-admin/hooks/useSystemAdminReconciliation';
import { ReconciliationLedgerTable } from '../../../../system-admin/components/billing/ReconciliationLedgerTable';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { Scale, Activity } from 'lucide-react';

export interface SystemAdminReconciliationPageProps {
  activeRole?: string;
}

export const SystemAdminReconciliationPage: React.FC<SystemAdminReconciliationPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { reconciliations, webhooks, loading, running, error, feedback, clearFeedback, activeTab, setActiveTab, triggerRun } = useSystemAdminReconciliation();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Reconciliation & Webhook Audit">
      <main className={systemAdminStyles.main}>
        {feedback && (
          <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 text-xs flex items-center justify-between">
            <span>{feedback}</span>
            <button type="button" onClick={clearFeedback} className="font-bold hover:underline cursor-pointer">Dismiss</button>
          </div>
        )}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <Scale className="w-5 h-5 text-blue-600" />
            <div>
              <h1 className="text-xl font-bold text-slate-900 tracking-tight">Financial Reconciliation & Dispute Ledger</h1>
              <p className="text-xs text-slate-500 mt-0.5">Automated settlement reconciliation and immutable webhook audit log.</p>
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={triggerRun}
              disabled={running}
              className="px-3.5 py-2 rounded-xl bg-blue-600 text-white text-xs font-bold hover:bg-blue-700 disabled:opacity-60 cursor-pointer flex items-center gap-1.5"
            >
              <Activity className="w-3.5 h-3.5" />
              {running ? 'Running Scan…' : 'Trigger Reconciliation Run'}
            </button>
            <div className="flex items-center gap-1.5 p-1 rounded-xl bg-slate-100 border border-slate-200">
            <button type="button" onClick={() => setActiveTab('RECONCILIATION')} className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-colors cursor-pointer ${activeTab === 'RECONCILIATION' ? 'bg-white text-blue-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'}`}>
              Ledger Reconciliation
            </button>
            <button type="button" onClick={() => setActiveTab('WEBHOOKS')} className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-colors cursor-pointer ${activeTab === 'WEBHOOKS' ? 'bg-white text-blue-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'}`}>
              Webhook Logs ({webhooks.length})
            </button>
            </div>
          </div>
        </div>

        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Checking gateway reconciliation status...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : activeTab === 'RECONCILIATION' ? (
          <ReconciliationLedgerTable records={reconciliations} />
        ) : (
          <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-3">
            <p className="text-xs font-bold text-slate-700 font-mono uppercase">Inbound Webhook Execution Log</p>
            {webhooks.length === 0 ? (
              <p className="text-xs text-slate-400 py-6 text-center">No webhook event logs recorded.</p>
            ) : (
              <div className="space-y-2">
                {webhooks.map((w) => (
                  <div key={w.id} className="p-3 rounded-xl bg-slate-50 border border-slate-200/70 flex items-center justify-between text-xs">
                    <div>
                      <span className="font-mono font-bold text-slate-800">{w.eventType}</span>
                      <p className="text-[10px] text-slate-400 font-mono">ID: {w.eventId} · Provider: {w.provider}</p>
                    </div>
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
                      {w.status}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemReconciliationPage = SystemAdminReconciliationPage;
