import { useCallback, useEffect, useState } from 'react';
import { IamGovernanceApiError } from '../api/permissions-governance.api';
import { certificationApi, type CreateCampaignPayload } from '../api/certification.api';
import type {
  CampaignStatus,
  CertCampaign,
  CertDashboard,
  CertHistoryEntry,
  CertItem,
  ReviewDecision,
} from '../types/certification.types';

export function useCertification() {
  const [dashboard, setDashboard] = useState<CertDashboard | null>(null);
  const [campaigns, setCampaigns] = useState<CertCampaign[]>([]);
  const [selectedCampaignId, setSelectedCampaignId] = useState<number | null>(null);
  const [items, setItems] = useState<CertItem[]>([]);
  const [history, setHistory] = useState<CertHistoryEntry[] | null>(null);
  const [tenantFilter, setTenantFilter] = useState<number | null>(null);
  const [statusFilter, setStatusFilter] = useState<CampaignStatus | ''>('');
  const [decisionFilter, setDecisionFilter] = useState<ReviewDecision | ''>('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [permissionDenied, setPermissionDenied] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    setPermissionDenied(false);
    try {
      const [dash, camps] = await Promise.all([
        certificationApi.dashboard(tenantFilter),
        certificationApi.listCampaigns(tenantFilter, statusFilter),
      ]);
      setDashboard(dash);
      setCampaigns(camps.content);
      if (selectedCampaignId) {
        const itms = await certificationApi.listItems(selectedCampaignId, decisionFilter, tenantFilter);
        setItems(itms.content);
      }
    } catch (err) {
      if (err instanceof IamGovernanceApiError && err.status === 403) setPermissionDenied(true);
      setError(err instanceof Error ? err.message : 'Failed to load certification data');
    } finally {
      setLoading(false);
    }
  }, [decisionFilter, selectedCampaignId, statusFilter, tenantFilter]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const runMutation = useCallback(async <T>(label: string, fn: () => Promise<T>): Promise<T | null> => {
    setBusy(true);
    setError(null);
    setFeedback(null);
    setPermissionDenied(false);
    try {
      const res = await fn();
      setFeedback(label);
      await loadAll();
      return res;
    } catch (err) {
      if (err instanceof IamGovernanceApiError && err.status === 403) setPermissionDenied(true);
      setError(err instanceof Error ? err.message : 'Operation failed');
      return null;
    } finally {
      setBusy(false);
    }
  }, [loadAll]);

  const selectCampaign = useCallback(async (campaignId: number) => {
    setSelectedCampaignId(campaignId);
    setBusy(true);
    try {
      const itms = await certificationApi.listItems(campaignId, decisionFilter, tenantFilter);
      setItems(itms.content);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed to load campaign items'); }
    finally { setBusy(false); }
  }, [decisionFilter, tenantFilter]);

  const createCampaign = useCallback((p: CreateCampaignPayload) =>
    runMutation(`Created campaign ${p.campaignCode}`, () => certificationApi.createCampaign(p)), [runMutation]);

  const launchCampaign = useCallback((id: number, reviewerId: number, ver: number) =>
    runMutation(`Launched campaign #${id}`, () => certificationApi.launchCampaign(id, reviewerId, ver, tenantFilter)), [runMutation, tenantFilter]);

  const completeCampaign = useCallback((id: number) =>
    runMutation(`Completed campaign #${id}`, () => certificationApi.completeCampaign(id, tenantFilter)), [runMutation, tenantFilter]);

  const decideItem = useCallback((itemId: number, decision: ReviewDecision, reason: string, ver: number, escalateTo?: number) =>
    runMutation(`Recorded ${decision} on item #${itemId}`, () =>
      certificationApi.decideItem(itemId, decision, reason, ver, escalateTo, tenantFilter)), [runMutation, tenantFilter]);

  const bulkDecide = useCallback((entries: { itemId: number; expectedVersion: number }[], decision: ReviewDecision, reason: string) =>
    runMutation(`Bulk ${decision} on ${entries.length} items`, () =>
      certificationApi.bulkDecide(entries, decision, reason, tenantFilter)), [runMutation, tenantFilter]);

  const inspectHistory = useCallback(async (campaignId: number) => {
    setBusy(true);
    try {
      setHistory(await certificationApi.history(campaignId, tenantFilter));
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed to load history'); }
    finally { setBusy(false); }
  }, [tenantFilter]);

  return {
    dashboard, campaigns, selectedCampaignId, items, history,
    tenantFilter, setTenantFilter, statusFilter, setStatusFilter, decisionFilter, setDecisionFilter,
    loading, busy, error, feedback, permissionDenied, loadAll,
    selectCampaign, createCampaign, launchCampaign, completeCampaign, decideItem, bulkDecide,
    inspectHistory, clearHistory: () => setHistory(null),
  };
}
