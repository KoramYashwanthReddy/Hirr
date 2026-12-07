import React, { useState } from 'react';
import { Plug, RefreshCw, Search } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStatGrid } from '../metrics/CompanyStatGrid';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { IntegrationConnectModal } from './IntegrationConnectModal';
import { IntegrationDetailModal } from './IntegrationDetailModal';
import { IntegrationApiKeysPanel } from './IntegrationApiKeysPanel';
import { IntegrationActivityPanel } from './IntegrationActivityPanel';
import { useCompanyIntegrations } from '../../hooks/useCompanyIntegrations';
import { KpiMetricItem } from '../../types/company-common.types';
import { IntegrationInstance, IntegrationProvider } from '../../types/company-integrations.types';

type IntegrationsTab = 'instances' | 'catalog' | 'api-keys' | 'activity';

export const CompanyIntegrationsWorkspace: React.FC = () => {
  const intg = useCompanyIntegrations();
  const [tab, setTab] = useState<IntegrationsTab>('instances');
  const [connectProvider, setConnectProvider] = useState<IntegrationProvider | null>(null);

  if (intg.error) {
    return (
      <CompanyStateBanner
        variant={intg.error.status === 403 ? 'forbidden' : 'error'}
        title="Unable to load integrations"
        message={intg.error.message}
        correlationId={intg.error.correlationId}
        onRetry={intg.reload}
      />
    );
  }

  const kpis: KpiMetricItem[] = [
    { label: 'Connected Instances', value: intg.instances.length, tone: 'blue' },
    { label: 'Overall Health', value: intg.health?.overallHealth || '—', tone: intg.health?.overallHealth === 'HEALTHY' ? 'green' : 'amber' },
    { label: 'Active Health Alerts', value: intg.health?.activeAlerts?.length ?? 0, tone: (intg.health?.activeAlerts?.length ?? 0) > 0 ? 'red' : 'default' },
    { label: 'Company API Keys', value: intg.apiKeys.length, tone: 'default' },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <Plug className="w-5 h-5 text-[#2563EB]" />
            <h2 className="font-display text-lg font-semibold tracking-tight">Integrations & Developer API</h2>
          </div>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] mt-0.5">
            Connect ATS, calendar, and messaging providers, manage company API keys, and monitor sync health.
          </p>
        </div>
        <div className="flex gap-2">
          <button type="button" onClick={intg.reload} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className="w-4 h-4" /> Refresh
          </button>
          <button type="button" onClick={() => setTab('catalog')} className={companyRoleStyles.primaryBtn}>
            <Plug className="w-4 h-4" /> Browse Catalog
          </button>
        </div>
      </div>

      <CompanyStatGrid items={kpis} />

      <div className="border-b border-[#E4E4E7] dark:border-[#27272A] flex gap-6 overflow-x-auto text-sm font-medium">
        {([
          ['instances', `Connected (${intg.instances.length})`],
          ['catalog', `Provider Catalog (${intg.providers.length})`],
          ['api-keys', `API Keys (${intg.apiKeys.length})`],
          ['activity', 'Health & Activity'],
        ] as const).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => setTab(key)}
            className={`pb-3 whitespace-nowrap border-b-2 transition-colors cursor-pointer ${
              tab === key
                ? 'border-[#2563EB] text-[#2563EB]'
                : 'border-transparent text-[#52525B] dark:text-[#A1A1AA] hover:text-[#09090B] dark:hover:text-[#FAFAFA]'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {intg.loading ? (
        <CompanyStateBanner variant="loading" title="Loading Integrations Workspace" />
      ) : (
        <>
          {tab === 'instances' && (
            <CompanyDataTable<IntegrationInstance>
              rows={intg.instances}
              getRowKey={(r) => r.id}
              emptyTitle="No connected integrations"
              emptyMessage="Browse the provider catalog to connect your ATS, calendar, or messaging workspace."
              emptyActionLabel="Browse Catalog"
              onEmptyAction={() => setTab('catalog')}
              columns={[
                {
                  key: 'name',
                  header: 'Integration',
                  render: (r) => (
                    <div>
                      <div className="font-medium">{r.name}</div>
                      <div className="text-xs text-[#71717A]">{r.providerName || r.providerId}</div>
                    </div>
                  ),
                },
                { key: 'cat', header: 'Category', render: (r) => r.providerCategory || '—' },
                { key: 'health', header: 'Health', render: (r) => <span className={companyRoleStyles.badge}>{r.healthStatus || r.lastValidationStatus || 'UNKNOWN'}</span> },
                { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
                {
                  key: 'manage',
                  header: 'Manage',
                  render: (r) => (
                    <button type="button" onClick={() => intg.openInstance(r)} className={companyRoleStyles.secondaryBtn}>
                      Manage
                    </button>
                  ),
                },
              ]}
            />
          )}

          {tab === 'catalog' && (
            <div className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                <div className="sm:col-span-2 relative">
                  <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-2.5" />
                  <input
                    type="search"
                    value={intg.catalogSearch}
                    onChange={(e) => intg.setCatalogSearch(e.target.value)}
                    placeholder="Search providers..."
                    className={`${companyRoleStyles.input} pl-9`}
                  />
                </div>
                <select value={intg.catalogCategory} onChange={(e) => intg.setCatalogCategory(e.target.value)} className={companyRoleStyles.input}>
                  <option value="">All Categories</option>
                  {intg.categories.map((c) => (
                    <option key={c.category} value={c.category}>
                      {c.displayName || c.category} ({c.count})
                    </option>
                  ))}
                </select>
              </div>
              <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                {intg.providers.map((p) => (
                  <div key={p.providerId} className={`${companyRoleStyles.card} flex flex-col justify-between gap-4`}>
                    <div>
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-display text-base font-semibold">{p.name}</span>
                        <span className={companyRoleStyles.badge}>{p.category}</span>
                      </div>
                      <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] mt-2">{p.description || 'Enterprise connector'}</p>
                    </div>
                    <button type="button" onClick={() => setConnectProvider(p)} className={companyRoleStyles.primaryBtn}>
                      <Plug className="w-4 h-4" /> Connect
                    </button>
                  </div>
                ))}
              </div>
            </div>
          )}

          {tab === 'api-keys' && (
            <IntegrationApiKeysPanel
              apiKeys={intg.apiKeys}
              onCreate={intg.createApiKey}
              onRotate={intg.rotateApiKey}
              onRevoke={intg.revokeApiKey}
            />
          )}

          {tab === 'activity' && (
            <IntegrationActivityPanel
              activities={intg.activities}
              alerts={intg.health?.activeAlerts || []}
              filterOptions={intg.filterOptions}
              onSearch={intg.searchActivities}
              onAckAlert={intg.ackAlert}
            />
          )}
        </>
      )}

      <IntegrationConnectModal
        provider={connectProvider}
        onLoadRequirements={intg.loadRequirements}
        onConnect={intg.connectProvider}
        onClose={() => setConnectProvider(null)}
      />

      <IntegrationDetailModal
        instance={intg.selectedInstance}
        syncRuns={intg.syncRuns}
        activityLogs={intg.instanceLogs}
        loading={intg.detailLoading}
        onClose={intg.closeInstance}
        onValidate={intg.validateInstance}
        onToggle={intg.toggleInstance}
        onSync={intg.triggerSync}
        onDisconnect={intg.disconnectInstance}
      />
    </div>
  );
};
