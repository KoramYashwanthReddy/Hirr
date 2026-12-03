import React from 'react';
import { useSystemAdminReferralRisk } from '../../../system-admin/hooks/useSystemAdminReferralRisk';
import { ReferralEmergencyKillSwitchCard } from '../../../system-admin/components/referrals/ReferralEmergencyKillSwitchCard';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { CheckCircle2, ShieldAlert, AlertTriangle } from 'lucide-react';

export interface SystemReferralKillSwitchPageProps {
  activeRole?: string;
}

export const SystemReferralKillSwitchPage: React.FC<SystemReferralKillSwitchPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { killSwitch, loading, error, actionSuccess, clearSuccess, toggleEmergencyStop } = useSystemAdminReferralRisk();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Emergency Kill Switch">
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
                Referral Emergency Kill Switch &amp; Circuit Breakers
              </h1>
              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200">
                <ShieldAlert className="w-3.5 h-3.5" />
                Tier-0 Global Override
              </span>
            </div>
            <p className="font-['DM_Sans'] text-xs text-slate-500 max-w-2xl">
              Instant platform-wide circuit breakers to freeze reward accruals, isolate financial liabilities, and quarantine rogue tenants.
            </p>
          </div>
        </section>

        {/* Enterprise UI States */}
        {loading ? (
          <section
            className="p-12 text-center text-slate-500 bg-white rounded-2xl border border-slate-200 shadow-2xs"
            role="status"
            aria-live="polite"
          >
            <div className="w-9 h-9 border-2 border-rose-600 border-t-transparent rounded-full animate-spin mx-auto mb-3" />
            <p className="font-['Space_Grotesk'] text-sm font-semibold text-slate-800">
              Interrogating Circuit Breaker Telemetry
            </p>
            <p className="font-['DM_Sans'] text-xs text-slate-400 mt-1">
              Validating active emergency overrides, tamper-evident cryptographic states, and quorum approvals...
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
                <p className="font-semibold text-rose-900">Failed to Retrieve Kill-Switch Status</p>
                <p className="text-rose-700 mt-0.5">{error}</p>
              </div>
            </div>
          </section>
        ) : (
          <ReferralEmergencyKillSwitchCard state={killSwitch} onToggle={toggleEmergencyStop} />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAdminReferralKillSwitchPage = SystemReferralKillSwitchPage;
