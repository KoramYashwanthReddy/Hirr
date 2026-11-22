import { useState, useEffect, useCallback } from 'react';
import { CatalogFeatureItem } from '../types/system-admin-billing.types';
import { systemAdminCatalogApi } from '../api/system-admin-catalog.api';

export const useSystemAdminCatalog = () => {
  const [features, setFeatures] = useState<CatalogFeatureItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [categoryFilter, setCategoryFilter] = useState('');

  const loadCatalog = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminCatalogApi.getCatalog();
      setFeatures(data);
    } catch (err: any) {
      setError(err.message || 'Failed to load feature catalog');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadCatalog();
  }, [loadCatalog]);

  const filteredFeatures = categoryFilter
    ? features.filter((f) => f.category === categoryFilter)
    : features;

  return {
    features: filteredFeatures,
    allFeatures: features,
    loading,
    error,
    categoryFilter,
    setCategoryFilter,
    refresh: loadCatalog,
  };
};
