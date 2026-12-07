import { useCallback, useEffect, useState } from 'react';
import { companyIntegrationsApi } from '../api/company-integrations.api';
import { CompanyApiError } from '../types/company-common.types';
import {
  ActivityFilterOptions,
  ApiKeyMetadata,
  CreateApiKeyPayload,
  IntegrationActivityLog,
  IntegrationCategoryCount,
  IntegrationHealthSummary,
  IntegrationInstance,
  IntegrationProvider,
  SynchronizationRun,
} from '../types/company-integrations.types';

export function useCompanyIntegrations() {
  const [instances, setInstances] = useState<IntegrationInstance[]>([]);
  const [providers, setProviders] = useState<IntegrationProvider[]>([]);
  const [categories, setCategories] = useState<IntegrationCategoryCount[]>([]);
  const [health, setHealth] = useState<IntegrationHealthSummary | null>(null);
  const [apiKeys, setApiKeys] = useState<ApiKeyMetadata[]>([]);
  const [activities, setActivities] = useState<IntegrationActivityLog[]>([]);
  const [filterOptions, setFilterOptions] = useState<ActivityFilterOptions>({});
  const [catalogSearch, setCatalogSearch] = useState('');
  const [catalogCategory, setCatalogCategory] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);

  const [selectedInstance, setSelectedInstance] = useState<IntegrationInstance | null>(null);
  const [syncRuns, setSyncRuns] = useState<SynchronizationRun[]>([]);
  const [instanceLogs, setInstanceLogs] = useState<IntegrationActivityLog[]>([]);
  const [detailLoading, setDetailLoading] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [inst, cat, cats, hlth, keys, acts, fOpts] = await Promise.all([
        companyIntegrationsApi.listInstances(),
        companyIntegrationsApi.getCatalog(catalogSearch, catalogCategory).catch(() => []),
        companyIntegrationsApi.getCategories().catch(() => []),
        companyIntegrationsApi.getHealthSummary().catch(() => null),
        companyIntegrationsApi.listApiKeys().catch(() => []),
        companyIntegrationsApi.searchActivities().catch(() => []),
        companyIntegrationsApi.getActivityFilterOptions().catch(() => ({})),
      ]);
      setInstances(inst);
      setProviders(cat);
      setCategories(cats);
      setHealth(hlth);
      setApiKeys(keys);
      setActivities(acts);
      setFilterOptions(fOpts);
    } catch (err) {
      const apiErr = err as CompanyApiError;
      setError({
        status: apiErr?.status || 500,
        message: apiErr?.message || 'Unable to load integrations.',
        correlationId: apiErr?.correlationId,
      });
    } finally {
      setLoading(false);
    }
  }, [catalogSearch, catalogCategory]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const openInstance = useCallback(async (inst: IntegrationInstance) => {
    setSelectedInstance(inst);
    setDetailLoading(true);
    try {
      const [runs, logs] = await Promise.all([
        companyIntegrationsApi.getSyncRuns(inst.id).catch(() => []),
        companyIntegrationsApi.getInstanceActivity(inst.id).catch(() => []),
      ]);
      setSyncRuns(runs);
      setInstanceLogs(logs);
    } finally {
      setDetailLoading(false);
    }
  }, []);

  return {
    instances,
    providers,
    categories,
    health,
    apiKeys,
    activities,
    filterOptions,
    catalogSearch,
    setCatalogSearch,
    catalogCategory,
    setCatalogCategory,
    loading,
    error,
    selectedInstance,
    syncRuns,
    instanceLogs,
    detailLoading,
    openInstance,
    closeInstance: () => setSelectedInstance(null),
    reload: loadAll,
    loadRequirements: (providerId: string) => companyIntegrationsApi.loadWizardRequirements(providerId),
    connectProvider: async (pid: string, name: string, cfg: Record<string, unknown>) => {
      await companyIntegrationsApi.createInstance(pid, name, cfg);
      await loadAll();
    },
    validateInstance: (id: number) => companyIntegrationsApi.validateInstance(id),
    toggleInstance: async (id: number, enable: boolean) => { await companyIntegrationsApi.toggleInstance(id, enable); await loadAll(); },
    disconnectInstance: async (id: number) => { await companyIntegrationsApi.disconnectInstance(id); setSelectedInstance(null); await loadAll(); },
    triggerSync: async (id: number) => { await companyIntegrationsApi.triggerSync(id); setSyncRuns(await companyIntegrationsApi.getSyncRuns(id)); },
    ackAlert: async (aid: string) => { await companyIntegrationsApi.ackAlert(aid); await loadAll(); },
    createApiKey: async (p: CreateApiKeyPayload) => { const res = await companyIntegrationsApi.createApiKey(p); await loadAll(); return res; },
    rotateApiKey: async (id: number) => { const res = await companyIntegrationsApi.rotateApiKey(id); await loadAll(); return res; },
    revokeApiKey: async (id: number) => { await companyIntegrationsApi.revokeApiKey(id); await loadAll(); },
    searchActivities: async (cat: string, out: string, q: string) => { setActivities(await companyIntegrationsApi.searchActivities(cat, out, q)); },
  };
}
