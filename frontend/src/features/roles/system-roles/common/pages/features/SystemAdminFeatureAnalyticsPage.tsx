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
  const { summary, timeseries, environments, loading, environmentKey, setEnvironmentKey, refresh } =
    useFeatureAnalytics();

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
          <div className="flex items-center gap-3">
            <select
              value={environmentKey}
              onChange={(e) => setEnvironmentKey(e.target.value)}
              className="py-1.5 px-3 text-xs rounded-xl border border-slate-200 bg-white text-slate-700 font-semibold focus:outline-none"
            >
              <option value="ALL">All Environments</option>
              {environments.map((env) => (
                <option key={env.id} value={env.key}>
                  {env.name} ({env.key})
                </option>
              ))}
            </select>
            <button
              type="button"
              onClick={refresh}
              className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
              Refresh
            </button>
          </div>
        </div>

        <FeatureAnalyticsPanel summary={summary} timeseries={timeseries} loading={loading} />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeatureAnalyticsPage = SystemAdminFeatureAnalyticsPage;
