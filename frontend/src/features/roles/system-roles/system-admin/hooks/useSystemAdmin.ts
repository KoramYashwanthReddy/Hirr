import { useState, useEffect, useCallback } from 'react';
import {
  SystemClusterMetrics,
  RunbookExecutionResult,
  SystemAdminDashboardMetrics,
} from '../types/system-admin.types';
import { systemAdminApi } from '../api/system-admin.api';
import {
  DEFAULT_CLUSTER_METRICS,
  DEFAULT_SYSTEM_ADMIN_DASHBOARD_METRICS,
} from '../data/system-admin.data';

export const useSystemAdmin = () => {
  const [dashboardMetrics, setDashboardMetrics] = useState<SystemAdminDashboardMetrics>(
    DEFAULT_SYSTEM_ADMIN_DASHBOARD_METRICS
  );
  const [metrics, setMetrics] = useState<SystemClusterMetrics>(DEFAULT_CLUSTER_METRICS);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isExecuting, setIsExecuting] = useState<boolean>(false);
  const [lastResult, setLastResult] = useState<RunbookExecutionResult | null>(null);

  const fetchDashboard = useCallback(async () => {
    setIsLoading(true);
    try {
      const data = await systemAdminApi.getDashboardMetrics();
      setDashboardMetrics(data);
    } finally {
      setIsLoading(false);
    }
  }, []);

  const fetchClusterMetrics = useCallback(async () => {
    try {
      const data = await systemAdminApi.getClusterMetrics();
      setMetrics(data);
    } catch {}
  }, []);

  useEffect(() => {
    fetchDashboard();
  }, [fetchDashboard]);

  const triggerRunbook = async (runbookId: string) => {
    setIsExecuting(true);
    try {
      const result = await systemAdminApi.executeRunbook(runbookId);
      setLastResult(result);
    } finally {
      setIsExecuting(false);
    }
  };

  return {
    dashboardMetrics,
    metrics,
    isLoading,
    isExecuting,
    lastResult,
    refreshDashboard: fetchDashboard,
    refreshMetrics: fetchClusterMetrics,
    triggerRunbook,
  };
};
