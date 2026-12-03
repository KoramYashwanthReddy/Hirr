import { useCallback, useEffect, useState } from 'react';
import { complianceGovernanceApi } from '../api/compliance-governance.api';
import type {
  ComplianceControlItem,
  ComplianceDashboardData,
  ComplianceEvidenceItem,
  ComplianceHistoryItem,
  CompliancePolicyItem,
  CreateComplianceControlPayload,
  CreateCompliancePolicyPayload,
  EffectivenessStatus,
  FrameworkCode,
  ImplementationState,
  SourceModule,
} from '../types/compliance-governance.types';

export function useComplianceGovernance(initialTenantId?: number) {
  const [tenantId, setTenantId] = useState<number | undefined>(initialTenantId);
  const [frameworkFilter, setFrameworkFilter] = useState<FrameworkCode | undefined>(undefined);
  const [stateFilter, setStateFilter] = useState<ImplementationState | undefined>(undefined);
  const [dashboard, setDashboard] = useState<ComplianceDashboardData | null>(null);
  const [policies, setPolicies] = useState<CompliancePolicyItem[]>([]);
  const [controls, setControls] = useState<ComplianceControlItem[]>([]);
  const [evidence, setEvidence] = useState<ComplianceEvidenceItem[]>([]);
  const [selectedControl, setSelectedControl] = useState<ComplianceControlItem | null>(null);
  const [history, setHistory] = useState<ComplianceHistoryItem[]>([]);
  const [exportNotice, setExportNotice] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const reload = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [dash, pols, ctrls, evs] = await Promise.all([
        complianceGovernanceApi.getDashboard(tenantId),
        complianceGovernanceApi.listPolicies(tenantId),
        complianceGovernanceApi.listControls({ tenantId, frameworkCode: frameworkFilter, state: stateFilter, page: 0, size: 50 }),
        complianceGovernanceApi.listEvidence({ tenantId, page: 0, size: 50 }),
      ]);
      setDashboard(dash);
      setPolicies(pols);
      setControls(ctrls.content);
      setEvidence(evs.content);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load compliance governance workspace');
    } finally {
      setLoading(false);
    }
  }, [tenantId, frameworkFilter, stateFilter]);

  useEffect(() => { void reload(); }, [reload]);

  const runAction = useCallback(async (fn: () => Promise<void>) => {
    setBusy(true);
    setError(null);
    try {
      await fn();
      await reload();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Compliance operation failed');
    } finally {
      setBusy(false);
    }
  }, [reload]);

  const openControlHistory = useCallback(async (control: ComplianceControlItem) => {
    setSelectedControl(control);
    try {
      setHistory(await complianceGovernanceApi.getHistory(control.id));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load control history');
    }
  }, []);

  const exportControlPackage = useCallback(async (controlId: number) => {
    setBusy(true);
    try {
      const res = await complianceGovernanceApi.exportPackage(controlId);
      setExportNotice(`Exported ${res.evidenceCount} evidence records (SHA-256 ${res.packageDigest.slice(0, 12)}...)`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Export failed');
    } finally {
      setBusy(false);
    }
  }, []);

  return {
    tenantId, setTenantId, frameworkFilter, setFrameworkFilter, stateFilter, setStateFilter,
    dashboard, policies, controls, evidence, selectedControl, setSelectedControl, history,
    exportNotice, loading, busy, error, reload, openControlHistory, exportControlPackage,
    createPolicy: (p: CreateCompliancePolicyPayload) => runAction(async () => { await complianceGovernanceApi.createPolicy(p); }),
    approvePolicy: (id: number, v: number) => runAction(async () => { await complianceGovernanceApi.approvePolicy(id, v); }),
    createControl: (c: CreateComplianceControlPayload) => runAction(async () => { await complianceGovernanceApi.createControl(c); }),
    collectEvidence: (id: number, src: SourceModule) => runAction(async () => { await complianceGovernanceApi.collectEvidence(id, src); }),
    validateEvidence: (id: number, ok: boolean, v: number) =>
      runAction(async () => { await complianceGovernanceApi.validateEvidence(id, ok, 'Independent compliance review', v); }),
    toggleLegalHold: (id: number, hold: boolean, v: number) =>
      runAction(async () => { await complianceGovernanceApi.toggleLegalHold(id, hold, 'Audit legal-hold toggle', v); }),
    assessControl: (id: number, eff: EffectivenessStatus) =>
      runAction(async () => { await complianceGovernanceApi.assessControl(id, eff); }),
  };
}
