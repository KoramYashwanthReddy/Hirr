import { useState, useEffect, useCallback } from 'react';
import {
  UserDetailData,
  UserJobPostingItem,
  UserJobApplicationItem,
  UserActivityLogItem,
} from '../types/system-admin.types';
import { systemAdminUsersApi } from '../api/system-admin-users.api';

export const useUserDetail = (userId: number | string | null) => {
  const [detail, setDetail] = useState<UserDetailData | null>(null);
  const [jobs, setJobs] = useState<UserJobPostingItem[]>([]);
  const [applications, setApplications] = useState<UserJobApplicationItem[]>([]);
  const [activity, setActivity] = useState<UserActivityLogItem[]>([]);
  const [activeTab, setActiveTab] = useState<'profile' | 'jobs' | 'applications' | 'activity' | 'admin'>('profile');
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [isUpdatingStatus, setIsUpdatingStatus] = useState<boolean>(false);

  const fetchAll = useCallback(async (id: number | string) => {
    setIsLoading(true);
    try {
      const [d, j, a, act] = await Promise.all([
        systemAdminUsersApi.getUserDetail(id),
        systemAdminUsersApi.getUserJobs(id),
        systemAdminUsersApi.getUserApplications(id),
        systemAdminUsersApi.getUserActivity(id),
      ]);
      setDetail(d);
      setJobs(j);
      setApplications(a);
      setActivity(act.length > 0 ? act : (d?.recentActivity || []));
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    if (userId) {
      setActiveTab('profile');
      fetchAll(userId);
    } else {
      setDetail(null);
      setJobs([]);
      setApplications([]);
      setActivity([]);
    }
  }, [userId, fetchAll]);

  const toggleUserStatus = async () => {
    if (!detail || !userId) return;
    setIsUpdatingStatus(true);
    try {
      const newStatus = !detail.active;
      const ok = await systemAdminUsersApi.updateUserStatus(userId, newStatus);
      if (ok) {
        setDetail((prev) => prev ? { ...prev, active: newStatus } : null);
      }
    } finally {
      setIsUpdatingStatus(false);
    }
  };

  return {
    detail,
    jobs,
    applications,
    activity,
    activeTab,
    isLoading,
    isUpdatingStatus,
    setActiveTab,
    toggleUserStatus,
    refresh: () => userId && fetchAll(userId),
  };
};
