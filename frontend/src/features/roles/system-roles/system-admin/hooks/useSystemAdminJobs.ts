import { useState, useEffect, useCallback } from 'react';
import {
  SystemAdminJobItem,
  SystemAdminJobStats,
} from '../types/system-admin.types';
import { systemAdminJobsApi } from '../api/system-admin-jobs.api';

export const useSystemAdminJobs = () => {
  const [jobs, setJobs] = useState<SystemAdminJobItem[]>([]);
  const [stats, setStats] = useState<SystemAdminJobStats | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(1);
  const [page, setPage] = useState<number>(0);
  const [search, setSearch] = useState<string>('');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [jobTypeFilter, setJobTypeFilter] = useState<string>('ALL');
  const [selectedJob, setSelectedJob] = useState<SystemAdminJobItem | null>(null);

  const fetchJobs = useCallback(async () => {
    setIsLoading(true);
    try {
      const [jobsRes, statsRes] = await Promise.all([
        systemAdminJobsApi.getJobs({
          page,
          size: 12,
          search,
          status: statusFilter,
          jobType: jobTypeFilter,
        }),
        systemAdminJobsApi.getJobStats(),
      ]);
      setJobs(jobsRes.content);
      setTotalElements(jobsRes.totalElements);
      setTotalPages(jobsRes.totalPages);
      setStats(statsRes);
    } finally {
      setIsLoading(false);
    }
  }, [page, search, statusFilter, jobTypeFilter]);

  useEffect(() => {
    fetchJobs();
  }, [fetchJobs]);

  const updateStatus = async (id: number | string, status: string, reason?: string): Promise<boolean> => {
    const success = await systemAdminJobsApi.updateJobStatus(id, status, reason);
    if (success) {
      fetchJobs();
      if (selectedJob && selectedJob.id === Number(id)) {
        setSelectedJob({ ...selectedJob, status });
      }
    }
    return success;
  };

  const setPageSafe = (p: number) => {
    if (p >= 0 && p < Math.max(1, totalPages)) setPage(p);
  };

  return {
    jobs,
    stats,
    isLoading,
    totalElements,
    totalPages,
    page,
    search,
    statusFilter,
    jobTypeFilter,
    selectedJob,
    setSelectedJob,
    setPage: setPageSafe,
    setSearch,
    setStatusFilter,
    setJobTypeFilter,
    updateStatus,
    refresh: fetchJobs,
  };
};
