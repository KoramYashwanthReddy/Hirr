import React from 'react';
import { useSystemAdminReferrals } from '../../hooks/useSystemAdminReferrals';
import { ReferralCommandCenterKpis } from '../../components/referrals/ReferralCommandCenterKpis';
import { ReferralCampaignsTable } from '../../components/referrals/ReferralCampaignsTable';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../sections';
import { RefreshCw } from 'lucide-react';

export const SystemAdminReferralCommandCenterPage: React.FC = () => {
  const { overview, campaigns, loading, error, timePreset, setTimePreset, refresh } = useSystemAdminReferrals();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Referral Command Center">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Referral Command Center</h1>
            <p className="text-xs text-slate-500 mt-0.5">Platform aggregate oversight, attribution integrity, and operational exception tracking.</p>
          </div>
          <div className="flex items-center gap-2">
            <div className="flex items-center p-1 bg-slate-100 rounded-xl border border-slate-200 text-xs">
              {['7d', '30d', '90d', 'all'].map((p) => (
                <button
                  key={p}
                  type="button"
                  onClick={() => setTimePreset(p)}
                  className={`px-2.5 py-1 rounded-lg font-bold transition-colors cursor-pointer ${
                    timePreset === p ? 'bg-white text-blue-900 shadow-2xs' : 'text-slate-500 hover:text-slate-900'
                  }`}
                >
                  {p.toUpperCase()}
                </button>
              ))}
            </div>
            <button type="button" onClick={refresh} className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
              <RefreshCw className="w-4 h-4" />
            </button>
          </div>
        </div>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading referral telemetry...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <div className="space-y-6">
            <ReferralCommandCenterKpis overview={overview} />
            <ReferralCampaignsTable campaigns={campaigns} />
          </div>
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
