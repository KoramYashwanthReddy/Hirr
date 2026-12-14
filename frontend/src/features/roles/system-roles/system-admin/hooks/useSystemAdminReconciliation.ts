import { useState, useEffect } from 'react';
import { systemAdminReconciliationApi } from '../api/system-admin-reconciliation.api';
import { ReconciliationItem, WebhookEventItem } from '../types/system-admin-billing.types';

export const useSystemAdminReconciliation = () => {
  const [reconciliations, setReconciliations] = useState<ReconciliationItem[]>([]);
  const [webhooks, setWebhooks] = useState<WebhookEventItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<'RECONCILIATION' | 'WEBHOOKS'>('RECONCILIATION');

  const loadData = async () => {
    setLoading(true);
    setError(null);
    try {
      const [recs, whs] = await Promise.all([
        systemAdminReconciliationApi.getReconciliationLogs(),
        systemAdminReconciliationApi.getWebhookLogs(),
      ]);
      setReconciliations(recs);
      setWebhooks(whs);
    } catch {
      setError('Unable to load payment reconciliation or webhook audit logs.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const triggerRun = async () => {
    setRunning(true);
    setFeedback(null);
    const res = await systemAdminReconciliationApi.triggerRun();
    setFeedback(res.message);
    if (res.success) await loadData();
    setRunning(false);
  };

  return {
    reconciliations,
    webhooks,
    loading,
    running,
    error,
    feedback,
    clearFeedback: () => setFeedback(null),
    activeTab,
    setActiveTab,
    reload: loadData,
    triggerRun,
  };
};
