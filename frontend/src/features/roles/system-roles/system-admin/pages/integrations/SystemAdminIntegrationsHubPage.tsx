import React from 'react';
import { RefreshCw, Play } from 'lucide-react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationHubKpiCards } from '../../components/integrations/IntegrationHubKpiCards';
import { IntegrationServiceCards } from '../../components/integrations/IntegrationServiceCards';
import { IntegrationBottomActions } from '../../components/integrations/IntegrationBottomActions';
import { useSystemAdminIntegrationsHub } from '../../hooks/useSystemAdminIntegrationsHub';

export const SystemAdminIntegrationsHubPage: React.FC = () => {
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
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Integrations & Infrastructure">
      <div className="space-y-6">
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Integrations &amp; Infrastructure
            </h2>
            <p className="text-xs text-muted-foreground mt-1">
              Core external authenticators, storage endpoints, payment gateways, and telemetry probes
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              onClick={refresh}
              className="px-3 py-1.5 text-xs font-medium rounded-lg border border-border/40 bg-card hover:bg-muted text-foreground inline-flex items-center gap-1.5 transition-colors"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
              Refresh
            </button>
            <button
              onClick={testAll}
              disabled={testingAll}
              className="px-3 py-1.5 text-xs font-semibold rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 inline-flex items-center gap-1.5 disabled:opacity-50 transition-colors"
            >
              {testingAll ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
              Test All Endpoints
            </button>
          </div>
        </div>

        <IntegrationHubKpiCards health={health} overview={overview} loading={loading} />

        <IntegrationServiceCards
          googleOAuth={overview?.googleOAuth}
          database={overview?.database}
          smtp={overview?.smtp}
          restApi={overview?.restApi}
          loading={loading}
          onTest={handleTest}
        />

        <IntegrationBottomActions
          onSendProbeEmail={sendTestEmail}
          onRegenerateApiKey={regenerateApiKey}
        />
      </div>
    </AdminConsoleLayout>
  );
};
