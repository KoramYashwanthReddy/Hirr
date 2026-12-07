import { useState, useEffect, useCallback } from 'react';
import { securityIamApi } from '../api/security-iam.api';
import { IamSecuritySummary, PrivilegedPolicy, PrivilegedAccessRequest } from '../types/system-admin-security.types';

export function useSecurityIam() {
  const [summary, setSummary] = useState<IamSecuritySummary | null>(null);
  const [policies, setPolicies] = useState<PrivilegedPolicy[]>([]);
  const [loading, setLoading] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [sumData, polData] = await Promise.all([
        securityIamApi.getSummary().catch(() => null),
        securityIamApi.getPolicies().catch(() => []),
      ]);
      setSummary(sumData);
      setPolicies(polData);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const requestElevation = async (payload: {
    targetUserId: number;
    targetUserEmail: string;
    requestedRole: string;
    purpose: string;
    durationHours?: number;
  }): Promise<PrivilegedAccessRequest> => {
    const request = await securityIamApi.requestPrivilegedAccess(payload);
    await loadData();
    return request;
  };

  const assignApprovedRole = async (payload: {
    approvedRequestId: string;
    targetUserId: number;
    targetUserEmail: string;
    newRole: string;
    credential: string;
    reason: string;
  }) => {
    await securityIamApi.assignApprovedRole(payload);
    await loadData();
  };

  const approveElevation = async (requestId: string) => {
    await securityIamApi.approvePrivilegedAccess(requestId);
    await loadData();
  };

  return {
    summary,
    policies,
    loading,
    refresh: loadData,
    requestElevation,
    approveElevation,
    assignApprovedRole,
  };
}
