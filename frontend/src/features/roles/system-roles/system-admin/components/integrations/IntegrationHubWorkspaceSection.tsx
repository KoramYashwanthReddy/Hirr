import React, { useState } from 'react';
import { RefreshCw, Play, AlertTriangle, Settings2 } from 'lucide-react';
import { useSystemAdminIntegrationsHub } from '../../hooks/useSystemAdminIntegrationsHub';
import { IntegrationHubKpiCards } from './IntegrationHubKpiCards';
import { IntegrationServiceCards } from './IntegrationServiceCards';
import { IntegrationConfigureDrawer } from './IntegrationConfigureDrawer';
import { IntegrationPlatformApiKeysCard } from './IntegrationPlatformApiKeysCard';

export const IntegrationHubWorkspaceSection: React.FC = () => {
  const {
    overview, health, loading, error, testingAll,
    refresh, testAll, testDatabase, sendTestEmail, toggleGoogleOAuth, regenerateApiKey,
  } = useSystemAdminIntegrationsHub();

  const [drawerItem, setDrawerItem] = useState<{
    id: string; name: string; category: string; status: string; endpoint?: string; speed?: string; desc?: string;
  } | null>(null);

  const handleTest = async (key: string) => {
    if (key === 'database') return testDatabase();
    if (key === 'smtp') {
      setDrawerItem({
        id: 'smtp',
        name: overview?.smtp?.name ?? 'SMTP Email Gateway',
        category: 'Email Delivery',
        status: overview?.smtp?.status ?? 'UNCONFIGURED',
        endpoint: overview?.smtp?.smtpHost ? `${overview.smtp.smtpHost}:${overview.smtp.smtpPort ?? ''}` : '—',
        speed: overview?.smtp?.connectionSpeed,
        desc: overview?.smtp?.description,
      });
      return;
    }
    return testAll();
  };

  return (
    <>
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
            Integrations &amp; Infrastructure
          </h1>
          <p className="text-xs text-slate-500 mt-1">
            Core external authenticators, storage endpoints, payment gateways, and telemetry probes
          </p>
        </div>
        <div className="flex items-center gap-2 shrink-0 flex-wrap">
          <button
            type="button"
            onClick={() => setDrawerItem({
              id: 'google-oauth',
              name: overview?.googleOAuth?.name ?? 'Google OAuth 2.0',
              category: 'Identity & Auth',
              status: overview?.googleOAuth?.status ?? 'UNCONFIGURED',
              endpoint: overview?.googleOAuth?.redirectUri ?? overview?.googleOAuth?.baseUrl,
              speed: overview?.googleOAuth?.connectionSpeed,
              desc: overview?.googleOAuth?.description,
            })}
            className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
          >
            <Settings2 className="w-3.5 h-3.5" />
            Inspect OAuth / SMTP
          </button>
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

      {error && (
        <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-800 flex items-center justify-between gap-3">
          <span className="flex items-center gap-2"><AlertTriangle className="w-4 h-4 shrink-0" /> {error}</span>
          <button type="button" onClick={refresh} className="px-2.5 py-1 rounded-lg bg-white border border-rose-300 font-semibold cursor-pointer">Retry</button>
        </div>
      )}

      <IntegrationHubKpiCards health={health} overview={overview} loading={loading} />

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

      <IntegrationPlatformApiKeysCard />

      <IntegrationConfigureDrawer
        item={drawerItem}
        onClose={() => setDrawerItem(null)}
        onTest={handleTest}
        onSendProbeEmail={sendTestEmail}
        onToggleStatus={toggleGoogleOAuth}
      />
    </>
  );
};
