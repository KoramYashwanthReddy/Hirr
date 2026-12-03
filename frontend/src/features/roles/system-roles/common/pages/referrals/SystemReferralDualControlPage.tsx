import React from 'react';
import { useSystemAdminReferralAudit } from '../../../system-admin/hooks/useSystemAdminReferralAudit';
import { ReferralDualControlTable } from '../../../system-admin/components/referrals/ReferralDualControlTable';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { CheckCircle2, RefreshCw, KeyRound, AlertTriangle } from 'lucide-react';

export interface SystemReferralDualControlPageProps {
  activeRole?: string;
}

export const SystemReferralDualControlPage: React.FC<SystemReferralDualControlPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { dualControl, loading, error, actionSuccess, clearSuccess, refresh, actOnApproval } = useSystemAdminReferralAudit();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Dual-Control Approvals">
      <main className={systemAdminStyles.main}>
        {/* Enterprise Success Banner */}
        {actionSuccess && (
          <section
            className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between shadow-2xs"
            role="status"
          >
            <div className="flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
              <span className="font-medium">{actionSuccess}</span>
            </div>
            <button
              type="button"
              onClick={clearSuccess}
              className="text-[11px] font-bold text-emerald-700 hover:text-emerald-900 hover:underline cursor-pointer"
            >
              Dismiss
            </button>
          </section>
        )}

        {/* Enterprise Header Section */}
        <section className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-2 border-b border-slate-200/80">
          <div className="space-y-1">
            <div className="flex items-center gap-2.5">
              <h1 className="font-['Space_Grotesk'] text-2xl font-bold text-slate-900 tracking-tight">
                Four-Eyes Dual-Control Approvals
              </h1>
              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-blue-50 text-blue-700 border border-blue-200">
                <KeyRound className="w-3.5 h-3.5" />
                Quorum Governance
              </span>
            </div>
            <p className="font-['DM_Sans'] text-xs text-slate-500 max-w-2xl">
              High-impact governance: policy adjustments, kill switch triggers, manual payouts, and quorum-enforced multi-party authorizations.
            </p>
          </div>

          <button
            type="button"
            onClick={refresh}
            disabled={loading}
            aria-label="Refresh approvals queue"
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
            <div className="w-9 h-9 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-3" />
            <p className="font-['Space_Grotesk'] text-sm font-semibold text-slate-800">
              Loading Pending Authorizations
            </p>
            <p className="font-['DM_Sans'] text-xs text-slate-400 mt-1">
              Verifying cryptographic approval signatures, threshold quorum requirements, and separation-of-duties rules...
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
                <p className="font-semibold text-rose-900">Failed to Retrieve Approval Requests</p>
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
          <ReferralDualControlTable requests={dualControl} onAction={actOnApproval} />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemDualControlPage = SystemReferralDualControlPage;
export const SystemAdminDualControlPage = SystemReferralDualControlPage;
