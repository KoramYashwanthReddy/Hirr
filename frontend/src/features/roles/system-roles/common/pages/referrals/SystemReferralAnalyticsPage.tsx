import React from 'react';
import { useSystemAdminReferralAnalytics } from '../../../system-admin/hooks/useSystemAdminReferralAnalytics';
import { ReferralAnalyticsFunnelSection } from '../../../system-admin/components/referrals/ReferralAnalyticsFunnelSection';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw, TrendingUp, AlertTriangle } from 'lucide-react';

export interface SystemReferralAnalyticsPageProps {
  activeRole?: string;
}

export const SystemReferralAnalyticsPage: React.FC<SystemReferralAnalyticsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { funnel, distribution, loading, error, refresh } = useSystemAdminReferralAnalytics();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Referral Analytics & Funnel">
      <main className={systemAdminStyles.main}>
        {/* Enterprise Header Section */}
        <section className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-2 border-b border-slate-200/80">
          <div className="space-y-1">
            <div className="flex items-center gap-2.5">
              <h1 className="font-['Space_Grotesk'] text-2xl font-bold text-slate-900 tracking-tight">
                Referral Analytics &amp; Conversion Funnel
              </h1>
              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-indigo-50 text-indigo-700 border border-indigo-200">
                <TrendingUp className="w-3.5 h-3.5" />
                Conversion Intelligence
              </span>
            </div>
            <p className="font-['DM_Sans'] text-xs text-slate-500 max-w-2xl">
              End-to-end stage conversion rates, candidate funnel velocity, channel attribution, and drop-off analysis.
            </p>
          </div>

          <button
            type="button"
            onClick={refresh}
            disabled={loading}
            aria-label="Refresh analytics funnel"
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
            <div className="w-9 h-9 border-2 border-indigo-600 border-t-transparent rounded-full animate-spin mx-auto mb-3" />
            <p className="font-['Space_Grotesk'] text-sm font-semibold text-slate-800">
              Calculating Funnel Velocity &amp; Distribution
            </p>
            <p className="font-['DM_Sans'] text-xs text-slate-400 mt-1">
              Analyzing candidate touchpoints, referrer attribution, and conversion milestones...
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
                <p className="font-semibold text-rose-900">Analytics Aggregation Failed</p>
                <p className="text-rose-700 mt-0.5">{error}</p>
              </div>
            </div>
            <button
              type="button"
              onClick={refresh}
              className="px-3.5 py-1.5 bg-rose-600 hover:bg-rose-700 text-white font-semibold rounded-lg transition-colors cursor-pointer text-xs self-start sm:self-auto shrink-0 shadow-2xs"
            >
              Retry Analytics
            </button>
          </section>
        ) : (
          <ReferralAnalyticsFunnelSection funnel={funnel} distribution={distribution} />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAdminReferralAnalyticsPage = SystemReferralAnalyticsPage;
