import { useState, useEffect, useCallback } from 'react';
import { GovernanceSummary, GovernanceAuditLog } from '../types/system-admin-integrations.types';
import { systemAdminIntegrationsGovernanceApi } from '../api/system-admin-integrations-governance.api';

export function useSystemAdminIntegrationGovernance() {
  const [summary, setSummary] = useState<GovernanceSummary | null>(null);
  const [auditLogs, setAuditLogs] = useState<GovernanceAuditLog[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [verifying, setVerifying] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [sum, logs] = await Promise.all([
        systemAdminIntegrationsGovernanceApi.getSummary(),
        systemAdminIntegrationsGovernanceApi.getAuditLogs(0, 50),
      ]);
      setSummary(sum);
      setAuditLogs(logs);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load governance data');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const applyLegalHold = async (id: number) => {
    const ok = await systemAdminIntegrationsGovernanceApi.applyLegalHold(id);
    if (ok) await loadData();
    return ok;
  };

  const verifyIntegrity = async () => {
    setVerifying(true);
    try {
      const res = await systemAdminIntegrationsGovernanceApi.verifyIntegrity();
      await loadData();
      return res;
    } finally {
      setVerifying(false);
    }
  };

  return {
    summary,
    auditLogs,
    loading,
    verifying,
    error,
    refresh: loadData,
    applyLegalHold,
    verifyIntegrity,
  };
}
