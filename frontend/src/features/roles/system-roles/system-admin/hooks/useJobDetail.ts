import { useState, useEffect, useCallback } from 'react';
import { SystemAdminJobItem, JobApplicationItem } from '../types/system-admin.types';
import { systemAdminJobsApi } from '../api/system-admin-jobs.api';

export type JobDetailTab = 'overview' | 'applications' | 'team' | 'audit' | 'governance';

export const useJobDetail = (jobId: string | number | null | undefined) => {
  const [job, setJob] = useState<SystemAdminJobItem | null>(null);
  const [applications, setApplications] = useState<JobApplicationItem[]>([]);
  const [activeTab, setActiveTab] = useState<JobDetailTab>('overview');
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isUpdating, setIsUpdating] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const fetchJob = useCallback(async (id: string | number) => {
    setIsLoading(true);
    setError(null);
    try {
      const [jobData, appData] = await Promise.all([
        systemAdminJobsApi.getJobById(id),
        systemAdminJobsApi.getJobApplications(id),
      ]);
      setJob(jobData);
      setApplications(appData);
    } catch {
      setError('Failed to load requisition specifications.');
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    if (jobId) {
      fetchJob(jobId);
    } else {
      setJob(null);
      setApplications([]);
      setIsLoading(false);
    }
  }, [jobId, fetchJob]);

  const updateStatus = async (status: string, reason?: string): Promise<boolean> => {
    if (!jobId) return false;
    setIsUpdating(true);
    try {
      const success = await systemAdminJobsApi.updateJobStatus(jobId, status, reason);
      if (success) {
        setJob((prev) => (prev ? { ...prev, status } : null));
      }
      return success;
    } finally {
      setIsUpdating(false);
    }
  };

  return {
    job,
    applications,
    activeTab,
    isLoading,
    isUpdating,
    error,
    setActiveTab,
    updateStatus,
    refresh: () => (jobId ? fetchJob(jobId) : null),
  };
};
