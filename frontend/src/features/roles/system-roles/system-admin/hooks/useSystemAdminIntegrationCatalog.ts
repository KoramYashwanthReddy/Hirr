import { useState, useEffect, useCallback } from 'react';
import { CatalogProvider } from '../types/system-admin-integrations.types';
import { systemAdminIntegrationsConnectorsApi } from '../api/system-admin-integrations-connectors.api';

export function useSystemAdminIntegrationCatalog() {
  const [providers, setProviders] = useState<CatalogProvider[]>([]);
  const [categories, setCategories] = useState<string[]>([]);
  const [selectedCategory, setSelectedCategory] = useState<string>('ALL');
  const [searchTerm, setSearchTerm] = useState<string>('');
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const loadCatalog = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [catList, provList] = await Promise.all([
        systemAdminIntegrationsConnectorsApi.getCategories(),
        systemAdminIntegrationsConnectorsApi.getCatalog(selectedCategory, searchTerm),
      ]);
      setCategories(catList);
      setProviders(provList);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load catalog');
    } finally {
      setLoading(false);
    }
  }, [selectedCategory, searchTerm]);

  useEffect(() => {
    loadCatalog();
  }, [loadCatalog]);

  const toggleInstance = async (id: number, action: 'enable' | 'disable' | 'decommission') => {
    const success = await systemAdminIntegrationsConnectorsApi.toggleInstance(id, action);
    if (success) {
      await loadCatalog();
    }
    return success;
  };

  return {
    providers,
    categories,
    selectedCategory,
    setSelectedCategory,
    searchTerm,
    setSearchTerm,
    loading,
    error,
    refresh: loadCatalog,
    toggleInstance,
  };
}
