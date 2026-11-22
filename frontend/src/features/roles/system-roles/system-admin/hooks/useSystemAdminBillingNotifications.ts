import { useState, useEffect } from 'react';
import { systemAdminBillingNotificationsApi } from '../api/system-admin-billing-notifications.api';
import { BillingNotificationItem } from '../types/system-admin-billing.types';

export const useSystemAdminBillingNotifications = () => {
  const [stats, setStats] = useState({ totalSent: 0, delivered: 0, failed: 0 });
  const [notifications, setNotifications] = useState<BillingNotificationItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [retrying, setRetrying] = useState<number | null>(null);

  const loadData = async () => {
    setLoading(true);
    setError(null);
    try {
      const [s, list] = await Promise.all([
        systemAdminBillingNotificationsApi.getNotificationStats(),
        systemAdminBillingNotificationsApi.getNotifications(0, 50, statusFilter, undefined, search),
      ]);
      setStats(s);
      setNotifications(list);
    } catch {
      setError('Failed to load billing notifications audit log.');
    } finally {
      setLoading(false);
    }
  };

  const handleRetry = async (id: number) => {
    setRetrying(id);
    try {
      await systemAdminBillingNotificationsApi.retryNotification(id);
      await loadData();
    } finally {
      setRetrying(null);
    }
  };

  useEffect(() => {
    loadData();
  }, [statusFilter]);

  return {
    stats,
    notifications,
    loading,
    error,
    statusFilter,
    setStatusFilter,
    search,
    setSearch,
    retrying,
    handleRetry,
    reload: loadData,
  };
};
