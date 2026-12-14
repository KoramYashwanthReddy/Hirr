import { useState, useEffect, useCallback } from 'react';
import { CatalogProvider } from '../types/system-admin-integrations.types';
import { systemAdminIntegrationsConnectorsApi } from '../api/system-admin-integrations-connectors.api';
import { IntegrationInstanceItem } from '../components/integrations/IntegrationInstancesPanel';

export function useSystemAdminIntegrationCatalog() {
  const [providers, setProviders] = useState<CatalogProvider[]>([]);
  const [instances, setInstances] = useState<IntegrationInstanceItem[]>([]);
  const [categories, setCategories] = useState<string[]>([]);
  const [selectedCategory, setSelectedCategory] = useState<string>('ALL');
  const [searchTerm, setSearchTerm] = useState<string>('');
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const loadCatalog = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [catList, provList, instList] = await Promise.all([
        systemAdminIntegrationsConnectorsApi.getCategories(),
        systemAdminIntegrationsConnectorsApi.getCatalog(selectedCategory, searchTerm),
        systemAdminIntegrationsConnectorsApi.getInstances(),
      ]);
      setCategories(catList);
      setProviders(provList);
      setInstances(instList);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load catalog');
    } finally {
      setLoading(false);
    }
  }, [selectedCategory, searchTerm]);

  useEffect(() => {
    loadCatalog();
  }, [loadCatalog]);

  const createInstance = async (payload: { providerId: string; name: string; scope: string }) => {
    setError(null);
    try {
      await systemAdminIntegrationsConnectorsApi.createInstance(payload);
      await loadCatalog();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to provision instance');
    }
  };

  const toggleInstance = async (id: number, action: 'enable' | 'disable' | 'decommission') => {
    setError(null);
    try {
      const success = await systemAdminIntegrationsConnectorsApi.toggleInstance(id, action);
      if (success) await loadCatalog();
      return success;
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : `Failed to ${action} instance`);
      return false;
    }
  };

  return {
    providers, instances, categories, selectedCategory, setSelectedCategory,
    searchTerm, setSearchTerm, loading, error, refresh: loadCatalog,
    createInstance, toggleInstance,
  };
}
