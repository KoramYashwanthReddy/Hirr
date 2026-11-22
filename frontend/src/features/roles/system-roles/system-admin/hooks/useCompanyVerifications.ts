import { useState, useEffect, useCallback } from 'react';
import { CompanyVerificationItem } from '../types/system-admin.types';
import { systemAdminVerificationsApi } from '../api/system-admin-verifications.api';

export const useCompanyVerifications = () => {
  const [verifications, setVerifications] = useState<CompanyVerificationItem[]>([]);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(1);
  const [page, setPage] = useState<number>(0);
  const [search, setSearch] = useState<string>('');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [riskFilter, setRiskFilter] = useState<string>('ALL');
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const fetchQueue = useCallback(async () => {
    setIsLoading(true);
    try {
      const res = await systemAdminVerificationsApi.getVerificationQueue({
        page,
        size: 12,
        search,
        status: statusFilter,
        riskLevel: riskFilter,
      });
      setVerifications(res.content);
      setTotalElements(res.totalElements);
      setTotalPages(res.totalPages);
    } finally {
      setIsLoading(false);
    }
  }, [page, search, statusFilter, riskFilter]);

  useEffect(() => {
    fetchQueue();
  }, [fetchQueue]);

  const setPageSafe = (p: number) => {
    if (p >= 0 && p < Math.max(1, totalPages)) setPage(p);
  };

  const pendingCount = verifications.filter((v) =>
    ['PENDING', 'SUBMITTED', 'UNDER_REVIEW', 'IN_REVIEW', 'ACTION_REQUIRED'].includes(v.status)
  ).length;

  const highRiskCount = verifications.filter((v) => v.riskLevel === 'HIGH').length;

  return {
    verifications,
    totalElements,
    totalPages,
    page,
    search,
    statusFilter,
    riskFilter,
    isLoading,
    pendingCount,
    highRiskCount,
    setPage: setPageSafe,
    setSearch,
    setStatusFilter,
    setRiskFilter,
    refresh: fetchQueue,
  };
};
