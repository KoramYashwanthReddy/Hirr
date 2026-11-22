import { useState, useEffect, useCallback } from 'react';
import { SystemDiagnosticsReport } from '../types/system-admin-billing.types';
import { systemAdminDiagnosticsApi } from '../api/system-admin-diagnostics.api';

export const useSystemAdminDiagnostics = () => {
  const [report, setReport] = useState<SystemDiagnosticsReport | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadDiagnostics = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminDiagnosticsApi.getDiagnostics();
      setReport(data);
    } catch (err: any) {
      setError(err.message || 'Failed to fetch system diagnostics');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDiagnostics();
  }, [loadDiagnostics]);

  return {
    report,
    loading,
    error,
    refresh: loadDiagnostics,
  };
};
