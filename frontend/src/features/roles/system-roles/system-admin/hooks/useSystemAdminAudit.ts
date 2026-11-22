import { useState, useEffect, useCallback } from 'react';
import {
  AuditLogItem,
  AuditLogStats,
  AuditVerificationResult,
} from '../types/system-admin.types';
import { systemAdminAuditApi } from '../api/system-admin-audit.api';

export const useSystemAdminAudit = () => {
  const [logs, setLogs] = useState<AuditLogItem[]>([]);
  const [stats, setStats] = useState<AuditLogStats | null>(null);
  const [verification, setVerification] = useState<AuditVerificationResult | null>(null);
  const [isVerifying, setIsVerifying] = useState<boolean>(false);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(1);
  const [page, setPage] = useState<number>(0);
  const [query, setQuery] = useState<string>('');
  const [typeFilter, setTypeFilter] = useState<string>('ALL');
  const [actionFilter, setActionFilter] = useState<string>('ALL');
  const [selectedLog, setSelectedLog] = useState<AuditLogItem | null>(null);

  const fetchLogs = useCallback(async () => {
    setIsLoading(true);
    try {
      const [logsRes, statsRes] = await Promise.all([
        systemAdminAuditApi.getAuditLogs({
          page,
          size: 15,
          query,
          type: typeFilter,
          action: actionFilter,
        }),
        systemAdminAuditApi.getAuditLogStats(),
      ]);
      setLogs(logsRes.content);
      setTotalElements(logsRes.totalElements);
      setTotalPages(logsRes.totalPages);
      setStats(statsRes);
    } finally {
      setIsLoading(false);
    }
  }, [page, query, typeFilter, actionFilter]);

  useEffect(() => {
    fetchLogs();
  }, [fetchLogs]);

  const verifyChain = async () => {
    setIsVerifying(true);
    try {
      const res = await systemAdminAuditApi.verifyAuditIntegrity();
      setVerification(res);
    } finally {
      setIsVerifying(false);
    }
  };

  const exportAuditData = (format: 'json' | 'csv') => {
    if (!logs.length) return;
    let content = '';
    let mime = 'application/json';
    let filename = `audit-export-${new Date().toISOString().slice(0, 10)}`;

    if (format === 'json') {
      content = JSON.stringify(logs, null, 2);
      filename += '.json';
    } else {
      mime = 'text/csv';
      filename += '.csv';
      const headers = ['ID', 'EventRef', 'Timestamp', 'ActorEmail', 'Action', 'Category', 'Target', 'IP', 'SHA-256'];
      const rows = logs.map((l) => [
        l.id,
        `"${l.eventRef || ''}"`,
        `"${l.timestamp || ''}"`,
        `"${l.actorEmail || ''}"`,
        `"${l.action || ''}"`,
        `"${l.category || ''}"`,
        `"${l.target || ''}"`,
        `"${l.ipAddress || ''}"`,
        `"${l.integrityHash || ''}"`,
      ]);
      content = [headers.join(','), ...rows.map((r) => r.join(','))].join('\n');
    }

    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  const setPageSafe = (p: number) => {
    if (p >= 0 && p < Math.max(1, totalPages)) setPage(p);
  };

  return {
    logs,
    stats,
    verification,
    isVerifying,
    isLoading,
    totalElements,
    totalPages,
    page,
    query,
    typeFilter,
    actionFilter,
    selectedLog,
    setSelectedLog,
    setPage: setPageSafe,
    setQuery,
    setTypeFilter,
    setActionFilter,
    verifyChain,
    exportAuditData,
    refresh: fetchLogs,
  };
};
