import { useState, useEffect, useCallback } from 'react';
import { FeatureFlagItem } from '../types/system-admin-features.types';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';

export const useSystemAdminFeatures = () => {
  const [features, setFeatures] = useState<FeatureFlagItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadFeatures = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminFeaturesApi.getFeatures();
      setFeatures(data.content);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Failed to load feature flags';
      setError(msg);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadFeatures();
  }, [loadFeatures]);

  const toggle = async (id: number, currentEnabled: boolean) => {
    const nextStatus = currentEnabled ? 'DISABLED' : 'ENABLED';
    const ok = await systemAdminFeaturesApi.toggleFeature(id, nextStatus);
    if (ok) {
      setActionSuccess('Feature flag updated.');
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
