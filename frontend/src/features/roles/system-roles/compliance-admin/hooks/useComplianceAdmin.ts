import { useState, useEffect, useCallback } from 'react';
import { ComplianceOverviewData, StageAdjudicationResult } from '../types/compliance-admin.types';
import { complianceAdminApi } from '../api/compliance-admin.api';
import { DEFAULT_COMPLIANCE_DATA } from '../data/compliance-admin.data';

export const useComplianceAdmin = () => {
  const [data, setData] = useState<ComplianceOverviewData>(DEFAULT_COMPLIANCE_DATA);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isAdjudicating, setIsAdjudicating] = useState<boolean>(false);
  const [lastResult, setLastResult] = useState<StageAdjudicationResult | null>(null);

  const fetchData = useCallback(async () => {
    try {
      const res = await complianceAdminApi.getComplianceData();
      setData(res);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchData();
    const timer = setInterval(fetchData, 15000);
    return () => clearInterval(timer);
  }, [fetchData]);

  const adjudicateStage = async (
    stageId: string,
    decision: 'APPROVED' | 'REQUEST_MODIFICATION' | 'ESCALATE'
  ) => {
    setIsAdjudicating(true);
    try {
      const result = await complianceAdminApi.adjudicateStage(stageId, decision);
      setLastResult(result);
      await fetchData();
    } finally {
      setIsAdjudicating(false);
    }
  };

  return {
    data,
    isLoading,
    isAdjudicating,
    lastResult,
    refreshData: fetchData,
    adjudicateStage,
  };
};
