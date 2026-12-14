import React, { useCallback, useEffect, useState } from 'react';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { BreakdownRow, RetentionSummary, RevenueAnalyticsSummary, systemAdminRevenueAnalyticsApi } from '../../../../system-admin/api/system-admin-revenue-analytics.api';
import { RevenueAnalyticsPanel } from '../../../../system-admin/components/billing/RevenueAnalyticsPanel';
import { TrendingUp, RefreshCw } from 'lucide-react';

export interface SystemAdminRevenueAnalyticsPageProps {
  activeRole?: string;
}

export const SystemAdminRevenueAnalyticsPage: React.FC<SystemAdminRevenueAnalyticsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const [period, setPeriod] = useState('30d');
  const [data, setData] = useState<{ revenue: RevenueAnalyticsSummary; retention: RetentionSummary; byPlan: BreakdownRow[] } | null>(null);
  const [loading, setLoading] = useState(true);
  const [feedback, setFeedback] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setData(await systemAdminRevenueAnalyticsApi.fetchAnalytics(period));
    setLoading(false);
  }, [period]);

  useEffect(() => { load(); }, [load]);

  const handleSnapshot = async () => {
    const ok = await systemAdminRevenueAnalyticsApi.generateSnapshot();
    setFeedback(ok ? 'Revenue & retention snapshot generated.' : 'Failed to generate snapshot.');
    if (ok) await load();
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Revenue & Retention Analytics">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <TrendingUp className="w-5 h-5 text-blue-600" />
            <div>
              <h1 className="text-xl font-bold text-slate-900 tracking-tight">Revenue, MRR/ARR &amp; Retention Analytics</h1>
              <p className="text-xs text-slate-500 mt-0.5">Executive recurring revenue movement, net dollar retention, and plan breakdown.</p>
            </div>
          </div>
          <div className="flex items-center gap-2">
            <select value={period} onChange={(e) => setPeriod(e.target.value)} className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold">
              <option value="30d">Last 30 Days</option>
              <option value="90d">Last 90 Days</option>
              <option value="365d">Last 12 Months</option>
            </select>
            <button type="button" onClick={handleSnapshot} className="px-3.5 py-2 rounded-xl bg-blue-600 text-white text-xs font-bold hover:bg-blue-700 cursor-pointer flex items-center gap-1.5">
              <RefreshCw className="w-3.5 h-3.5" /> Generate Snapshot
            </button>
          </div>
        </div>
        {feedback && <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 text-xs">{feedback}</div>}
        {loading || !data ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200 text-xs">Loading revenue &amp; retention analytics…</div>
        ) : (
          <RevenueAnalyticsPanel revenue={data.revenue} retention={data.retention} byPlan={data.byPlan} />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
