import React from 'react';
import { RefreshCw, Play } from 'lucide-react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationHubKpiCards } from '../../../system-admin/components/integrations/IntegrationHubKpiCards';
import { IntegrationServiceCards } from '../../../system-admin/components/integrations/IntegrationServiceCards';
import { useSystemAdminIntegrationsHub } from '../../../system-admin/hooks/useSystemAdminIntegrationsHub';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';

export interface SystemAdminIntegrationsHubPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationsHubPage: React.FC<SystemAdminIntegrationsHubPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    overview, health, loading, testingAll,
    refresh, testAll, testDatabase, sendTestEmail, regenerateApiKey,
  } = useSystemAdminIntegrationsHub();

  const handleTest = async (key: string) => {
    if (key === 'database') return testDatabase();
    if (key === 'smtp') return sendTestEmail('probe@hyrrapp.com');
    if (key === 'google-oauth') return testAll();
    return testAll();
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Integrations & Infrastructure">
      <main className={systemAdminStyles.main}>
        {/* Page Header */}
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Integrations &amp; Infrastructure
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Core external authenticators, storage endpoints, payment gateways, and telemetry probes
            </p>
          </div>
          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={refresh}
              className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
              Refresh
            </button>
            <button
              type="button"
              onClick={testAll}
              disabled={testingAll}
              className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 disabled:opacity-50 transition-colors shadow-xs cursor-pointer"
            >
              {testingAll ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
              Test All Endpoints
            </button>
          </div>
        </div>

        {/* KPI Cards Row */}
        <IntegrationHubKpiCards health={health} overview={overview} loading={loading} />

        {/* Service Integration Cards Grid */}
        <IntegrationServiceCards
          googleOAuth={overview?.googleOAuth}
          database={overview?.database}
          smtp={overview?.smtp}
          restApi={overview?.restApi}
          loading={loading}
          onTest={handleTest}
          onSendProbeEmail={sendTestEmail}
          onRegenerateApiKey={regenerateApiKey}
        />

        {/* System Admin Standard Telemetry Footer */}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationsHubPage = SystemAdminIntegrationsHubPage;
