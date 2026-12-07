import { useState, useEffect, useCallback } from 'react';
import { AuditLogEntry, TamperProofChainState, ChainVerificationResult } from '../types/audit-admin.types';
import { auditAdminApi } from '../api/audit-admin.api';

export const useAuditAdmin = () => {
  const [logs, setLogs] = useState<AuditLogEntry[]>([]);
  const [chainState, setChainState] = useState<TamperProofChainState | null>(null);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isVerifying, setIsVerifying] = useState(false);
  const [verificationResult, setVerificationResult] = useState<ChainVerificationResult | null>(null);

  const fetchAuditData = useCallback(async () => {
    setIsLoading(true);
    try {
      const [events, summary] = await Promise.all([
        auditAdminApi.getAuditLogs(page), auditAdminApi.getChainState(),
      ]);
      setLogs(events.content);
      setTotalPages(events.totalPages);
      setChainState(summary);
      setError(null);
    } catch (cause) {
      setLogs([]);
      setChainState(null);
      setError(cause instanceof Error ? cause.message : 'Audit data could not be loaded');
    } finally {
      setIsLoading(false);
    }
  }, [page]);

  useEffect(() => { void fetchAuditData(); }, [fetchAuditData]);

  const verifyChain = async () => {
    setIsVerifying(true);
    try {
      setVerificationResult(await auditAdminApi.verifyChainIntegrity());
      setError(null);
    } catch (cause) {
      setVerificationResult(null);
      setError(cause instanceof Error ? cause.message : 'Integrity check failed');
    } finally {
      setIsVerifying(false);
    }
  };

  return { logs, chainState, page, totalPages, setPage, error, isLoading,
    isVerifying, verificationResult, refreshAuditData: fetchAuditData, verifyChain };
};
