import { useState, useEffect, useCallback } from 'react';
import { SecurityThreatData, SecurityOperationResult } from '../types/security-admin.types';
import { securityAdminApi } from '../api/security-admin.api';
import { DEFAULT_SECURITY_DATA } from '../data/security-admin.data';

export const useSecurityAdmin = () => {
  const [data, setData] = useState<SecurityThreatData>(DEFAULT_SECURITY_DATA);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isExecuting, setIsExecuting] = useState<boolean>(false);
  const [lastResult, setLastResult] = useState<SecurityOperationResult | null>(null);

  const fetchData = useCallback(async () => {
    try {
      const result = await securityAdminApi.getSecurityData();
      setData(result);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchData();
    const interval = setInterval(fetchData, 15000);
    return () => clearInterval(interval);
  }, [fetchData]);

  const triggerKeyRotation = async (keyId: string) => {
    setIsExecuting(true);
    try {
      const res = await securityAdminApi.rotateSigningKeys(keyId);
      setLastResult(res);
      await fetchData();
    } finally {
      setIsExecuting(false);
    }
  };

  const triggerQuarantine = async (incidentId: string) => {
    setIsExecuting(true);
    try {
      const res = await securityAdminApi.quarantineIncident(incidentId);
      setLastResult(res);
      await fetchData();
    } finally {
      setIsExecuting(false);
    }
  };

  return {
    data,
    isLoading,
    isExecuting,
    lastResult,
    refreshData: fetchData,
    triggerKeyRotation,
    triggerQuarantine,
  };
};
