import { useState, useEffect, useCallback } from 'react';
import {
  CompanyDetailData,
  CompanyTeamMemberItem,
  CompanyJobItem,
  CompanyApplicationItem,
  CompanyActivityItem,
} from '../types/system-admin.types';
import { systemAdminCompaniesApi } from '../api/system-admin-companies.api';

export type CompanyModalTab = 'overview' | 'team' | 'jobs' | 'applications' | 'activity' | 'governance';

export const useCompanyDetail = (companyId: number | string | null) => {
  const [company, setCompany] = useState<CompanyDetailData | null>(null);
  const [team, setTeam] = useState<CompanyTeamMemberItem[]>([]);
  const [jobs, setJobs] = useState<CompanyJobItem[]>([]);
  const [applications, setApplications] = useState<CompanyApplicationItem[]>([]);
  const [activity, setActivity] = useState<CompanyActivityItem[]>([]);
  const [activeTab, setActiveTab] = useState<CompanyModalTab>('overview');
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [isUpdating, setIsUpdating] = useState<boolean>(false);

  const fetchAll = useCallback(async (id: number | string) => {
    setIsLoading(true);
    try {
      const [c, t, j, a, act] = await Promise.all([
        systemAdminCompaniesApi.getCompanyDetail(id),
        systemAdminCompaniesApi.getCompanyTeam(id),
        systemAdminCompaniesApi.getCompanyJobs(id),
        systemAdminCompaniesApi.getCompanyApplications(id),
        systemAdminCompaniesApi.getCompanyActivity(id),
      ]);
      setCompany(c);
      setTeam(t);
      setJobs(j);
      setApplications(a);
      setActivity(act);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    if (companyId) {
      setActiveTab('overview');
      fetchAll(companyId);
    } else {
      setCompany(null);
      setTeam([]);
      setJobs([]);
      setApplications([]);
      setActivity([]);
    }
  }, [companyId, fetchAll]);

  const updateStatus = async (status: string) => {
    if (!companyId) return;
    setIsUpdating(true);
    try {
      const ok = await systemAdminCompaniesApi.updateCompanyStatus(companyId, status);
      if (ok) {
        setCompany((prev) => prev ? { ...prev, status } : null);
      }
    } finally {
      setIsUpdating(false);
    }
  };

  const toggleVerification = async () => {
    if (!companyId) return;
    setIsUpdating(true);
    try {
      const ok = await systemAdminCompaniesApi.toggleCompanyVerification(companyId);
      if (ok) {
        setCompany((prev) => {
          if (!prev) return null;
          const next = prev.verification === 'VERIFIED' ? 'UNVERIFIED' : 'VERIFIED';
          return { ...prev, verification: next };
        });
      }
    } finally {
      setIsUpdating(false);
    }
  };

  return {
    company,
    team,
    jobs,
    applications,
    activity,
    activeTab,
    isLoading,
    isUpdating,
    setActiveTab,
    updateStatus,
    toggleVerification,
    refresh: () => companyId && fetchAll(companyId),
  };
};
