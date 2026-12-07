import { useCallback, useEffect, useState } from 'react';
import {
  CalendarReminderItem,
  companyNotificationsApi,
  NotificationItem,
  NotificationPage,
  NotificationPreferences,
} from '../api/company-notifications.api';
import { CompanyApiError } from '../types/company-common.types';

export function useCompanyNotifications() {
  const [pageData, setPageData] = useState<NotificationPage | null>(null);
  const [unreadCount, setUnreadCount] = useState(0);
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [sortDirection, setSortDirection] = useState<'desc' | 'asc'>('desc');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);

  const [preferences, setPreferences] = useState<NotificationPreferences | null>(null);
  const [prefsLoading, setPrefsLoading] = useState(true);
  const [savingPrefs, setSavingPrefs] = useState(false);
  const [reminders, setReminders] = useState<CalendarReminderItem[]>([]);
  const [remindersLoading, setRemindersLoading] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const loadFeed = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, count] = await Promise.all([
        companyNotificationsApi.list(page, 15, unreadOnly, sortDirection),
        companyNotificationsApi.getUnreadCount().catch(() => 0),
      ]);
      setPageData(res);
      setUnreadCount(count);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  }, [page, unreadOnly, sortDirection]);

  const loadPreferences = useCallback(async () => {
    setPrefsLoading(true);
    try { setPreferences(await companyNotificationsApi.getPreferences()); }
    catch { /* non-blocking */ }
    finally { setPrefsLoading(false); }
  }, []);

  const loadReminders = useCallback(async () => {
    setRemindersLoading(true);
    try {
      const res = await companyNotificationsApi.getCalendarReminders();
      setReminders(res?.content || []);
    } catch { setReminders([]); }
    finally { setRemindersLoading(false); }
  }, []);

  useEffect(() => {
    void loadFeed();
  }, [loadFeed]);

  useEffect(() => {
    void loadPreferences();
    void loadReminders();
  }, [loadPreferences, loadReminders]);

  useEffect(() => {
    let es: EventSource | null = null;
    let active = true;
    companyNotificationsApi
      .createStreamTicket()
      .then(({ ticket }) => {
        if (!active || !ticket) return;
        es = new EventSource(`/api/v1/notifications/stream?ticket=${encodeURIComponent(ticket)}`);
        es.addEventListener('notification', () => void loadFeed());
        es.onerror = () => es?.close();
      })
      .catch(() => {
        // Fallback to manual refresh when SSE is unavailable
      });
    return () => {
      active = false;
      es?.close();
    };
  }, [loadFeed]);

  const toggleRead = async (item: NotificationItem) => {
    if (item.status === 'UNREAD') await companyNotificationsApi.markAsRead(item.id);
    else await companyNotificationsApi.markAsUnread(item.id);
    await loadFeed();
  };

  const markAllRead = async () => {
    const res = await companyNotificationsApi.markAllAsRead();
    setNotice(`Marked ${res?.markedCount ?? 0} notifications as read.`);
    await loadFeed();
  };

  const dismiss = async (id: number) => {
    await companyNotificationsApi.dismiss(id);
    await loadFeed();
  };

  const savePreferences = async (next: NotificationPreferences) => {
    setSavingPrefs(true);
    setNotice(null);
    setError(null);
    try {
      const saved = await companyNotificationsApi.updatePreferences(next);
      setPreferences(saved);
      setNotice('Notification preferences saved.');
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setSavingPrefs(false);
    }
  };

  const cancelReminder = async (id: number) => {
    await companyNotificationsApi.cancelCalendarReminder(id);
    setNotice('Calendar reminder cancelled.');
    await loadReminders();
  };

  return {
    items: pageData?.content || [], pageData, unreadCount, unreadOnly,
    setUnreadOnly: (v: boolean) => { setPage(0); setUnreadOnly(v); },
    sortDirection, setSortDirection: (d: 'desc' | 'asc') => { setPage(0); setSortDirection(d); },
    page, setPage, loading, error, preferences, prefsLoading, savingPrefs, reminders, remindersLoading, notice,
    reload: loadFeed, toggleRead, markAllRead, dismiss, savePreferences, cancelReminder,
  };
}
