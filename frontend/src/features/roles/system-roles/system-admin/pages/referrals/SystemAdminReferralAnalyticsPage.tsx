import React from 'react';
import { useSystemAdminReferralAnalytics } from '../../hooks/useSystemAdminReferralAnalytics';
import { ReferralAnalyticsFunnelSection } from '../../components/referrals/ReferralAnalyticsFunnelSection';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../sections';
import { RefreshCw } from 'lucide-react';

export const SystemAdminReferralAnalyticsPage: React.FC = () => {
  const { funnel, distribution, loading, error, refresh } = useSystemAdminReferralAnalytics();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Referral Analytics">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Referral Analytics &amp; Conversion Funnel</h1>
            <p className="text-xs text-slate-500 mt-0.5">End-to-end stage conversion rates, candidate drop-offs, and channel attribution.</p>
          </div>
          <button type="button" onClick={refresh} className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
            <RefreshCw className="w-4 h-4" />
          </button>
        </div>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Analyzing funnel velocity...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <ReferralAnalyticsFunnelSection funnel={funnel} distribution={distribution} />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
