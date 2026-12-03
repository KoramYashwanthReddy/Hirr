import { useState, useEffect, useCallback } from 'react';
import { securitySupplyChainApi } from '../api/security-supplychain.api';
import { SupplyChainSummary, VulnerabilityFinding } from '../types/system-admin-security.types';

export function useSecuritySupplyChain() {
  const [summary, setSummary] = useState<SupplyChainSummary | null>(null);
  const [vulnerabilities, setVulnerabilities] = useState<VulnerabilityFinding[]>([]);
  const [loading, setLoading] = useState(false);
  const [severity, setSeverity] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [sumData, vulData] = await Promise.all([
        securitySupplyChainApi.getSummary().catch(() => null),
        securitySupplyChainApi.listVulnerabilities(severity || undefined).catch(() => []),
      ]);
      setSummary(sumData);
      setVulnerabilities(vulData);
    } finally {
      setLoading(false);
    }
  }, [severity]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const triageVulnerability = async (cveId: string, decision: string, justification: string) => {
    await securitySupplyChainApi.triageVulnerability({ cveId, triageDecision: decision, justification });
    await loadData();
  };

  const runScan = async () => {
    await securitySupplyChainApi.runScan();
    await loadData();
  };

  return {
    summary,
    vulnerabilities,
    loading,
    severity,
    setSeverity,
    refresh: loadData,
    triageVulnerability,
    runScan,
  };
}
