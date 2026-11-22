import { useState, useEffect, useCallback } from 'react';
import { ActivityLogItem, IntegrationLogData } from '../types/system-admin-integrations.types';
import { systemAdminIntegrationsLogsApi } from '../api/system-admin-integrations-logs.api';

export function useSystemAdminIntegrationLogs() {
  const [activities, setActivities] = useState<ActivityLogItem[]>([]);
  const [legacyLogs, setLegacyLogs] = useState<IntegrationLogData[]>([]);
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [act, leg] = await Promise.all([
        systemAdminIntegrationsLogsApi.getActivities(0, 50, searchQuery),
        systemAdminIntegrationsLogsApi.getLegacyLogs(),
      ]);
      setActivities(act);
      setLegacyLogs(leg);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load logs');
    } finally {
      setLoading(false);
    }
  }, [searchQuery]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  return {
    activities,
    legacyLogs,
    searchQuery,
    setSearchQuery,
    loading,
    error,
    refresh: loadData,
  };
}
