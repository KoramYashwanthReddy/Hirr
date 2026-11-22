import { useState, useEffect, useCallback } from 'react';
import { SystemAdminCompanyItem } from '../types/system-admin.types';
import { systemAdminCompaniesApi } from '../api/system-admin-companies.api';

export const useSystemAdminCompanies = () => {
  const [companies, setCompanies] = useState<SystemAdminCompanyItem[]>([]);
  const [totalCount, setTotalCount] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(1);
  const [page, setPage] = useState<number>(0);
  const [size] = useState<number>(12);
  const [query, setQuery] = useState<string>('');
  const [tierFilter, setTierFilter] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const fetchCompanies = useCallback(async () => {
    setIsLoading(true);
    try {
      const data = await systemAdminCompaniesApi.getCompanies({ page, size, query });
      let filtered = data.content;
      if (tierFilter !== 'ALL') {
        filtered = filtered.filter((c) => c.tier === tierFilter);
      }
      if (statusFilter !== 'ALL') {
        filtered = filtered.filter((c) => c.verificationStatus === statusFilter);
      }
      setCompanies(filtered);
      setTotalCount(data.totalElements);
      setTotalPages(data.totalPages);
    } finally {
      setIsLoading(false);
    }
  }, [page, size, query, tierFilter, statusFilter]);

  useEffect(() => {
    fetchCompanies();
  }, [fetchCompanies]);

  const handleSearch = (newQuery: string) => {
    setQuery(newQuery);
    setPage(0);
  };

  const handleTierChange = (tier: string) => {
    setTierFilter(tier);
    setPage(0);
  };

  const handleStatusChange = (status: string) => {
    setStatusFilter(status);
    setPage(0);
  };

  return {
    companies,
    totalCount,
    totalPages,
    page,
    size,
    query,
    tierFilter,
    statusFilter,
    isLoading,
    setPage,
    setQuery: handleSearch,
    setTierFilter: handleTierChange,
    setStatusFilter: handleStatusChange,
    refresh: fetchCompanies,
  };
};
