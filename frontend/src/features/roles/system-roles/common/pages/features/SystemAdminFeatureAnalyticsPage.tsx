import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { FeatureAnalyticsPanel } from '../../../system-admin/components/features/analytics/FeatureAnalyticsPanel';
import { useFeatureAnalytics } from '../../../system-admin/hooks/useSystemAdminFeaturesSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminFeatureAnalyticsPageProps {
  activeRole?: string;
}

export const SystemAdminFeatureAnalyticsPage: React.FC<SystemAdminFeatureAnalyticsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    summary, timeseries, health, topFeatures, depFailures, errorAnalytics, recentEvents,
    environments, loading, error, environmentKey, setEnvironmentKey, timeRange, setTimeRange, refresh,
  } = useFeatureAnalytics();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Telemetry & Analytics">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Evaluation Telemetry &amp; Flag Analytics
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              High-throughput flag evaluation volume, latency distributions, and decision breakdown
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <div className="inline-flex rounded-xl border border-slate-200 bg-white p-0.5 text-xs">
              {(['1h', '24h', '7d', '30d'] as const).map((r) => (
                <button key={r} type="button" onClick={() => setTimeRange(r)} className={`px-2.5 py-1 rounded-lg font-semibold cursor-pointer ${timeRange === r ? 'bg-blue-600 text-white' : 'text-slate-600 hover:bg-slate-50'}`}>
                  {r}
                </button>
              ))}
            </div>
            <select value={environmentKey} onChange={(e) => setEnvironmentKey(e.target.value)} className="py-1.5 px-3 text-xs rounded-xl border border-slate-200 bg-white text-slate-700 font-semibold">
              <option value="ALL">All Environments</option>
              {environments.map((env) => <option key={env.id} value={env.key}>{env.name} ({env.key})</option>)}
            </select>
            <button type="button" onClick={refresh} className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 cursor-pointer">
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} /> Refresh
            </button>
          </div>
        </div>

        {error && <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}
        {!error && (
          <FeatureAnalyticsPanel
            summary={summary} timeseries={timeseries} health={health}
            topFeatures={topFeatures} depFailures={depFailures}
            errorAnalytics={errorAnalytics} recentEvents={recentEvents} loading={loading}
          />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeatureAnalyticsPage = SystemAdminFeatureAnalyticsPage;
