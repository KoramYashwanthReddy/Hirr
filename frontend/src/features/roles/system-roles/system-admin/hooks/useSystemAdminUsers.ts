import { useState, useEffect, useCallback } from 'react';
import { SystemAdminUserItem } from '../types/system-admin.types';
import { systemAdminApi } from '../api/system-admin.api';

export const useSystemAdminUsers = () => {
  const [users, setUsers] = useState<SystemAdminUserItem[]>([]);
  const [totalCount, setTotalCount] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(1);
  const [page, setPage] = useState<number>(0);
  const [size] = useState<number>(10);
  const [query, setQuery] = useState<string>('');
  const [roleFilter, setRoleFilter] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const fetchUsers = useCallback(async () => {
    setIsLoading(true);
    try {
      const data = await systemAdminApi.getUsers({ page, size, query });
      let filtered = data.content;
      if (roleFilter !== 'ALL') {
        filtered = filtered.filter((u) => u.role === roleFilter);
      }
      if (statusFilter !== 'ALL') {
        filtered = filtered.filter((u) => u.status === statusFilter);
      }
      setUsers(filtered);
      setTotalCount(data.totalElements);
      setTotalPages(data.totalPages);
    } finally {
      setIsLoading(false);
    }
  }, [page, size, query, roleFilter, statusFilter]);

  useEffect(() => {
    fetchUsers();
  }, [fetchUsers]);

  const handleSearch = (newQuery: string) => {
    setQuery(newQuery);
    setPage(0);
  };

  const handleRoleChange = (role: string) => {
    setRoleFilter(role);
    setPage(0);
  };

  const handleStatusChange = (status: string) => {
    setStatusFilter(status);
    setPage(0);
  };

  return {
    users,
    totalCount,
    totalPages,
    page,
    size,
    query,
    roleFilter,
    statusFilter,
    isLoading,
    setPage,
    setQuery: handleSearch,
    setRoleFilter: handleRoleChange,
    setStatusFilter: handleStatusChange,
    refresh: fetchUsers,
  };
};
