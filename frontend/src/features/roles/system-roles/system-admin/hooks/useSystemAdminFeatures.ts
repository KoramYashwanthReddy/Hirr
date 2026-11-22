import { useState, useEffect, useCallback } from 'react';
import { FeatureFlagDefinition } from '../types/system-admin-billing.types';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';

export const useSystemAdminFeatures = () => {
  const [features, setFeatures] = useState<FeatureFlagDefinition[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadFeatures = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminFeaturesApi.getFeatures();
      setFeatures(data);
    } catch (err: any) {
      setError(err.message || 'Failed to load feature flags');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadFeatures();
  }, [loadFeatures]);

  const toggle = async (id: number, currentEnabled: boolean) => {
    const ok = await systemAdminFeaturesApi.toggleFeature(id, !currentEnabled);
    if (ok) {
      setActionSuccess(`Feature flag updated.`);
      await loadFeatures();
    } else {
      setError('Failed to update feature flag state.');
    }
  };

  return {
    features,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    refresh: loadFeatures,
    toggleFeature: toggle,
  };
};
