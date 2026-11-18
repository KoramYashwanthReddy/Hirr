import { useState, useEffect, useCallback } from 'react';
import { SystemClusterMetrics, RunbookExecutionResult } from '../types/system-admin.types';
import { systemAdminApi } from '../api/system-admin.api';
import { DEFAULT_CLUSTER_METRICS } from '../data/system-admin.data';

export const useSystemAdmin = () => {
  const [metrics, setMetrics] = useState<SystemClusterMetrics>(DEFAULT_CLUSTER_METRICS);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isExecuting, setIsExecuting] = useState<boolean>(false);
  const [lastResult, setLastResult] = useState<RunbookExecutionResult | null>(null);

  const fetchMetrics = useCallback(async () => {
    try {
      const data = await systemAdminApi.getClusterMetrics();
      setMetrics(data);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchMetrics();
    const timer = setInterval(fetchMetrics, 15000);
    return () => clearInterval(timer);
  }, [fetchMetrics]);

  const triggerRunbook = async (runbookId: string) => {
    setIsExecuting(true);
    try {
      const result = await systemAdminApi.executeRunbook(runbookId);
      setLastResult(result);
      await fetchMetrics();
    } finally {
      setIsExecuting(false);
    }
  };

  return {
    metrics,
    isLoading,
    isExecuting,
    lastResult,
    refreshMetrics: fetchMetrics,
    triggerRunbook,
  };
};
