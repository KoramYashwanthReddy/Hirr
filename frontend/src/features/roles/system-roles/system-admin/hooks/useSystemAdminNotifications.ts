import { useState, useEffect, useCallback } from 'react';
import {
  SystemNotificationItem, NotificationDeliveryItem, NotificationTemplateItem,
  NotificationAnalyticsMetrics, NotificationBroadcastPayload, NotificationTabId,
  NotificationSeverity, UpdateTemplatePayload, CreateTemplatePayload,
} from '../types/system-admin-notifications.types';
import { systemAdminNotificationsApi } from '../api/system-admin-notifications.api';

export function useSystemAdminNotifications(initialTab: NotificationTabId = 'feed') {
  const [activeTab, setActiveTab] = useState<NotificationTabId>(initialTab);
  const [notifications, setNotifications] = useState<SystemNotificationItem[]>([]);
  const [deliveries, setDeliveries] = useState<NotificationDeliveryItem[]>([]);
  const [templates, setTemplates] = useState<NotificationTemplateItem[]>([]);
  const [metrics, setMetrics] = useState<NotificationAnalyticsMetrics | null>(null);
  const [unreadCount, setUnreadCount] = useState<number>(0);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isDispatching, setIsDispatching] = useState<boolean>(false);
  const [filterSeverity, setFilterSeverity] = useState<NotificationSeverity | 'ALL'>('ALL');
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(null);

  useEffect(() => {
    setActiveTab(initialTab);
  }, [initialTab]);

  const loadData = useCallback(async () => {
    setIsLoading(true);
    try {
      const [notifs, count, dels, tpls, mets] = await Promise.all([
        systemAdminNotificationsApi.getNotifications(),
        systemAdminNotificationsApi.getUnreadCount(),
        systemAdminNotificationsApi.getDeliveries(),
        systemAdminNotificationsApi.getTemplates(),
        systemAdminNotificationsApi.getAnalyticsMetrics(),
      ]);
      setNotifications(notifs);
      setUnreadCount(count);
      setDeliveries(dels);
      setTemplates(tpls);
      setMetrics(mets);
    } catch {
      setFeedback({ type: 'error', message: 'Failed to synchronize notifications data.' });
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleMarkRead = async (id: string) => {
    setNotifications((prev) => prev.map((n) => (n.id === id ? { ...n, read: true } : n)));
    setUnreadCount((prev) => Math.max(0, prev - 1));
    await systemAdminNotificationsApi.markAsRead(id);
  };

  const handleMarkAllRead = async () => {
    setNotifications((prev) => prev.map((n) => ({ ...n, read: true })));
    setUnreadCount(0);
    setFeedback({ type: 'success', message: 'All notifications marked as read.' });
    await systemAdminNotificationsApi.markAllAsRead();
  };

  const handleDismiss = async (id: string) => {
    setNotifications((prev) => prev.filter((n) => n.id !== id));
    await systemAdminNotificationsApi.dismissNotification(id);
    setFeedback({ type: 'success', message: 'Notification dismissed from feed.' });
  };

  const handleBroadcast = async (payload: NotificationBroadcastPayload) => {
    setIsDispatching(true);
    setFeedback(null);
    try {
      const res = await systemAdminNotificationsApi.dispatchBroadcast(payload);
      if (res.success) {
        setFeedback({ type: 'success', message: res.message });
        const newNotif: SystemNotificationItem = {
          id: `broadcast-${Date.now()}`, title: payload.title, message: payload.message,
          severity: payload.severity, channel: payload.channels[0] || 'IN_APP',
          category: 'BROADCAST', timestamp: 'Just now', read: false,
        };
        setNotifications((prev) => [newNotif, ...prev]);
        setUnreadCount((c) => c + 1);
        return true;
      }
    } catch {
      setFeedback({ type: 'error', message: 'Failed to dispatch platform broadcast.' });
    } finally {
      setIsDispatching(false);
    }
    return false;
  };

  const handleCreateTemplate = async (payload: CreateTemplatePayload): Promise<boolean> => {
    setFeedback(null);
    try {
      const res = await systemAdminNotificationsApi.createTemplate(payload);
      if (res.success) {
        const item: NotificationTemplateItem = res.data || {
          id: `tpl-${Date.now()}`, name: payload.name, channel: payload.channel,
          subject: payload.subject, body: payload.body, category: payload.category,
          active: true, updatedAt: new Date().toISOString().slice(0, 10), variables: payload.variables,
        };
        setTemplates((prev) => [item, ...prev]);
        setFeedback({ type: 'success', message: `Template "${payload.name}" created successfully.` });
        return true;
      }
    } catch {
      setFeedback({ type: 'error', message: 'Failed to create template.' });
    }
    return false;
  };

  const handleUpdateTemplate = async (id: string, payload: UpdateTemplatePayload): Promise<boolean> => {
    setFeedback(null);
    try {
      const res = await systemAdminNotificationsApi.updateTemplate(id, payload);
      setTemplates((prev) => prev.map((t) => t.id === id ? {
        ...t, ...payload, updatedAt: new Date().toISOString().slice(0, 10),
      } : t));
      setFeedback({ type: 'success', message: `Template "${payload.name}" updated successfully.` });
      return res.success;
    } catch {
      setFeedback({ type: 'error', message: 'Failed to update notification template.' });
      return false;
    }
  };

  const filteredNotifications = notifications.filter((n) => {
    const matchesSeverity = filterSeverity === 'ALL' || n.severity === filterSeverity;
    const matchesQuery = !searchQuery.trim() ||
      n.title.toLowerCase().includes(searchQuery.toLowerCase()) ||
      n.message.toLowerCase().includes(searchQuery.toLowerCase()) ||
      n.category.toLowerCase().includes(searchQuery.toLowerCase());
    return matchesSeverity && matchesQuery;
  });

  return {
    activeTab, setActiveTab, notifications: filteredNotifications,
    rawNotificationsCount: notifications.length, deliveries, templates, metrics,
    unreadCount, isLoading, isDispatching, filterSeverity, setFilterSeverity,
    searchQuery, setSearchQuery, feedback, setFeedback, handleMarkRead,
    handleMarkAllRead, handleDismiss, handleBroadcast, handleCreateTemplate,
    handleUpdateTemplate, refreshData: loadData,
  };
}
