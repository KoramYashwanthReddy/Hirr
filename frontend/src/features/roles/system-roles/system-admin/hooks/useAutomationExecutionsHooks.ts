import { useState, useEffect, useCallback } from 'react';
import { systemAdminAutomationsApi } from '../api/system-admin-automations.api';
import {
  AutomationExecutionItem,
  WorkflowDryRunPayload,
  WorkflowDryRunResult,
  AutomationCatalogItem,
} from '../types/system-admin-automations.types';

export const useAutomationExecutions = () => {
  const [executions, setExecutions] = useState<AutomationExecutionItem[]>([]);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [status, setStatus] = useState('ALL');
  const [page, setPage] = useState(0);
  const [retryingId, setRetryingId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminAutomationsApi.getExecutions({ page, size: 15, status });
      setExecutions(res.content);
      setTotal(res.totalElements);
    } catch {
      setError('Failed to load execution stream.');
    } finally {
      setLoading(false);
    }
  }, [page, status]);

  useEffect(() => { load(); }, [load]);

  const retry = async (id: number) => {
    setRetryingId(id);
    try {
      const ok = await systemAdminAutomationsApi.retryExecution(id);
      if (ok) await load();
      return ok;
    } finally {
      setRetryingId(null);
    }
  };

  return {
    executions,
    total,
    loading,
    error,
    status,
    setStatus,
    page,
    setPage,
    retryingId,
    refresh: load,
    retry,
  };
};

export const useAutomationDryRun = () => {
  const [running, setRunning] = useState(false);
  const [result, setResult] = useState<WorkflowDryRunResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  const runSimulation = async (payload: WorkflowDryRunPayload) => {
    setRunning(true);
    setError(null);
    try {
      const res = await systemAdminAutomationsApi.executeDryRun(payload);
      setResult(res);
      return res;
    } catch {
      setError('Dry-run simulation failed.');
      return null;
    } finally {
      setRunning(false);
    }
  };

  return { running, result, error, runSimulation, clearResult: () => setResult(null) };
};

export const useAutomationCatalog = () => {
  const [catalog, setCatalog] = useState<AutomationCatalogItem | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    systemAdminAutomationsApi.getCatalog()
      .then(setCatalog)
      .finally(() => setLoading(false));
  }, []);

  return { catalog, loading };
};
