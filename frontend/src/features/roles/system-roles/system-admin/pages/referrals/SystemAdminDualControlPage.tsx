import React from 'react';
import { useSystemAdminReferralAudit } from '../../hooks/useSystemAdminReferralAudit';
import { ReferralDualControlTable } from '../../components/referrals/ReferralDualControlTable';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../sections';
import { CheckCircle2, RefreshCw } from 'lucide-react';

export const SystemAdminDualControlPage: React.FC = () => {
  const { dualControl, loading, error, actionSuccess, clearSuccess, refresh, actOnApproval } = useSystemAdminReferralAudit();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Dual-Control Approvals">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" /><span>{actionSuccess}</span></div>
            <button type="button" onClick={clearSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">Dismiss</button>
          </div>
        )}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Four-Eyes Dual-Control Approvals</h1>
            <p className="text-xs text-slate-500 mt-0.5">High-impact governance: policy adjustments, kill switch triggers, and manual payouts.</p>
          </div>
          <button type="button" onClick={refresh} className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
            <RefreshCw className="w-4 h-4" />
          </button>
        </div>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading pending approvals...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <ReferralDualControlTable requests={dualControl} onAction={actOnApproval} />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
