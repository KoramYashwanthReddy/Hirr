import React from 'react';
import { useSystemAdminReferrals } from '../../../system-admin/hooks/useSystemAdminReferrals';
import { ReferralCommandCenterKpis } from '../../../system-admin/components/referrals/ReferralCommandCenterKpis';
import { ReferralCampaignsTable } from '../../../system-admin/components/referrals/ReferralCampaignsTable';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw, AlertTriangle, ShieldCheck } from 'lucide-react';

export interface SystemReferralCommandCenterPageProps {
  activeRole?: string;
}

export const SystemReferralCommandCenterPage: React.FC<SystemReferralCommandCenterPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { overview, campaigns, loading, error, timePreset, setTimePreset, refresh } = useSystemAdminReferrals();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Referral Command Center">
      <main className={systemAdminStyles.main}>
        {/* Enterprise Header Section */}
        <section className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-2 border-b border-slate-200/80">
          <div className="space-y-1">
            <div className="flex items-center gap-2.5">
              <h1 className="font-['Space_Grotesk'] text-2xl font-bold text-slate-900 tracking-tight">
                Referral Command Center
              </h1>
              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-blue-50 text-blue-700 border border-blue-200">
                <ShieldCheck className="w-3.5 h-3.5" />
                Enterprise Telemetry
              </span>
            </div>
            <p className="font-['DM_Sans'] text-xs text-slate-500 max-w-2xl">
              Platform-wide attribution integrity, velocity analytics, conversion tracking, and operational exception management.
            </p>
          </div>

          <div className="flex items-center gap-2.5 self-start sm:self-center">
            {/* Time Window Presets */}
            <div
              className="flex items-center p-1 bg-slate-100/80 rounded-xl border border-slate-200 text-xs"
              role="radiogroup"
              aria-label="Time period selector"
            >
              {(['7d', '30d', '90d', 'all'] as const).map((p) => {
                const isSelected = timePreset === p;
                return (
                  <button
                    key={p}
                    type="button"
                    role="radio"
                    aria-checked={isSelected}
                    onClick={() => setTimePreset(p)}
                    className={`px-3 py-1.5 rounded-lg font-semibold text-xs transition-all cursor-pointer focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 ${
                      isSelected
                        ? 'bg-white text-blue-900 shadow-2xs font-bold'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    {p.toUpperCase()}
                  </button>
                );
              })}
            </div>

            {/* Refresh Action */}
            <button
              type="button"
              onClick={refresh}
              disabled={loading}
              aria-label="Refresh referral telemetry"
              className="p-2 rounded-xl border border-slate-200 bg-white text-slate-600 hover:bg-slate-50 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 transition-all cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed shadow-2xs"
            >
              <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin text-blue-600' : ''}`} />
            </button>
          </div>
        </section>

        {/* Dynamic Enterprise UI States */}
        {loading ? (
          <section
            className="p-12 text-center text-slate-500 bg-white rounded-2xl border border-slate-200 shadow-2xs"
            role="status"
            aria-live="polite"
          >
            <div className="w-9 h-9 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-3" />
            <p className="font-['Space_Grotesk'] text-sm font-semibold text-slate-800">
              Aggregating Referral Telemetry
            </p>
            <p className="font-['DM_Sans'] text-xs text-slate-400 mt-1">
              Synchronizing multi-tenant campaigns, conversion events, and ledger balances...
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
                <p className="font-semibold text-rose-900">Failed to Load Referral Telemetry</p>
                <p className="text-rose-700 mt-0.5">{error}</p>
              </div>
            </div>
            <button
              type="button"
              onClick={refresh}
              className="px-3.5 py-1.5 bg-rose-600 hover:bg-rose-700 text-white font-semibold rounded-lg transition-colors cursor-pointer text-xs self-start sm:self-auto shrink-0 shadow-2xs"
            >
              Retry Telemetry
            </button>
          </section>
        ) : (
          <section className="space-y-6">
            <ReferralCommandCenterKpis overview={overview} />
            <ReferralCampaignsTable campaigns={campaigns} />
          </section>
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAdminReferralCommandCenterPage = SystemReferralCommandCenterPage;
