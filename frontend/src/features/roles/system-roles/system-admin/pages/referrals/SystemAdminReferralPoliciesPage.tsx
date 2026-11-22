import React from 'react';
import { useSystemAdminReferralPolicies } from '../../hooks/useSystemAdminReferralPolicies';
import { ReferralPoliciesTable } from '../../components/referrals/ReferralPoliciesTable';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../sections';
import { RefreshCw, CheckCircle2 } from 'lucide-react';

export const SystemAdminReferralPoliciesPage: React.FC = () => {
  const { policies, loading, error, actionSuccess, clearSuccess, publishPolicy, refresh } =
    useSystemAdminReferralPolicies();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Referral Policies">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" /><span>{actionSuccess}</span></div>
            <button type="button" onClick={clearSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">Dismiss</button>
          </div>
        )}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Referral Policies &amp; Governance Rules</h1>
            <p className="text-xs text-slate-500 mt-0.5">Define qualification periods, reward structures, and anti-abuse safeguards.</p>
          </div>
          <button type="button" onClick={refresh} className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
            <RefreshCw className="w-4 h-4" />
          </button>
        </div>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading policy registry...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <ReferralPoliciesTable policies={policies} onPublish={publishPolicy} />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
