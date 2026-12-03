import { useState, useEffect, useCallback } from 'react';
import {
  SystemAdminJobItem,
  JobApplicationItem,
  JobActivityLogItem,
  SystemAdminJobDetailData,
} from '../types/system-admin.types';
import { systemAdminJobsApi } from '../api/system-admin-jobs.api';

export type JobDetailTab = 'overview' | 'applications' | 'activity' | 'governance';

export const useJobDetail = (jobId: string | number | null | undefined) => {
  const [job, setJob] = useState<SystemAdminJobItem | null>(null);
  const [company, setCompany] = useState<SystemAdminJobDetailData['company'] | undefined>(undefined);
  const [applications, setApplications] = useState<JobApplicationItem[]>([]);
  const [activityLogs, setActivityLogs] = useState<JobActivityLogItem[]>([]);
  const [activeTab, setActiveTab] = useState<JobDetailTab>('overview');
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isUpdating, setIsUpdating] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const fetchJob = useCallback(async (id: string | number) => {
    setIsLoading(true);
    setError(null);
    try {
      const detail = await systemAdminJobsApi.getJobDetail(id);
      if (detail?.job) {
        setJob(detail.job);
        setCompany(detail.company);
        const apps = detail.applications && detail.applications.length > 0
          ? detail.applications
          : await systemAdminJobsApi.getJobApplications(id);
        const logs = detail.activityLogs && detail.activityLogs.length > 0
          ? detail.activityLogs
          : await systemAdminJobsApi.getJobActivity(id);
        setApplications(apps);
        setActivityLogs(logs);
      } else {
        const [jobData, appData, actData] = await Promise.all([
          systemAdminJobsApi.getJobById(id),
          systemAdminJobsApi.getJobApplications(id),
          systemAdminJobsApi.getJobActivity(id),
        ]);
        setJob(jobData);
        setApplications(appData);
        setActivityLogs(actData);
      }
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
      setCompany(undefined);
      setApplications([]);
      setActivityLogs([]);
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
    company,
    applications,
    activityLogs,
    activeTab,
    isLoading,
    isUpdating,
    error,
    setActiveTab,
    updateStatus,
    refresh: () => (jobId ? fetchJob(jobId) : null),
  };
};
