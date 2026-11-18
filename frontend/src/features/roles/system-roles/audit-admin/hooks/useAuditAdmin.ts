import { useState, useEffect, useCallback } from 'react';
import { AuditLogEntry, TamperProofChainState, ChainVerificationResult } from '../types/audit-admin.types';
import { auditAdminApi } from '../api/audit-admin.api';
import { DEFAULT_CHAIN_STATE, DEFAULT_AUDIT_LOGS } from '../data/audit-admin.data';

export const useAuditAdmin = () => {
  const [logs, setLogs] = useState<AuditLogEntry[]>(DEFAULT_AUDIT_LOGS);
  const [chainState, setChainState] = useState<TamperProofChainState>(DEFAULT_CHAIN_STATE);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isVerifying, setIsVerifying] = useState<boolean>(false);
  const [verificationResult, setVerificationResult] = useState<ChainVerificationResult | null>(null);

  const fetchAuditData = useCallback(async () => {
    try {
      const [logsData, chainData] = await Promise.all([
        auditAdminApi.getAuditLogs(),
        auditAdminApi.getChainState(),
      ]);
      setLogs(logsData);
      setChainState(chainData);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchAuditData();
    const timer = setInterval(fetchAuditData, 15000);
    return () => clearInterval(timer);
  }, [fetchAuditData]);

  const verifyChain = async () => {
    setIsVerifying(true);
    try {
      const res = await auditAdminApi.verifyChainIntegrity();
      setVerificationResult(res);
      await fetchAuditData();
    } finally {
      setIsVerifying(false);
    }
  };

  return {
    logs,
    chainState,
    isLoading,
    isVerifying,
    verificationResult,
    refreshAuditData: fetchAuditData,
    verifyChain,
  };
};
