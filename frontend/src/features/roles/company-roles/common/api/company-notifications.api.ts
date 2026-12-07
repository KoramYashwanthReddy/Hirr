import { companyRequest } from './company-api.client';

export interface NotificationItem {
  id: number;
  type?: string;
  title?: string;
  message?: string;
  status: 'UNREAD' | 'READ' | string;
  relatedResourceType?: string;
  relatedResourceId?: number;
  createdAt?: string;
  readAt?: string;
}

export interface NotificationPage {
  content: NotificationItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CalendarReminderItem {
  id: number;
  eventId?: number;
  eventTitle?: string;
  remindAt?: string;
  channel?: string;
  status?: string;
}

export interface NotificationPreferences {
  enabled: boolean;
  applicationNotificationsEnabled: boolean;
  applicationStatusNotificationsEnabled: boolean;
  interviewNotificationsEnabled: boolean;
  interviewReminderNotificationsEnabled: boolean;
  generalNotificationsEnabled: boolean;
  emailNotificationsEnabled: boolean;
  inAppNotificationsEnabled: boolean;
  verificationNotificationsEnabled: boolean;
  deadlineReminderNotificationsEnabled: boolean;
  calendarEventNotificationsEnabled: boolean;
  calendarReminderNotificationsEnabled: boolean;
  calendarReminderLeadTimeMinutes: number;
  referralNotificationsEnabled: boolean;
  creditRewardNotificationsEnabled: boolean;
}

export const companyNotificationsApi = {
  list(page = 0, size = 15, unreadOnly = false, sortDirection: 'desc' | 'asc' = 'desc'): Promise<NotificationPage> {
    const endpoint = unreadOnly ? '/api/v1/notifications/unread' : '/api/v1/notifications';
    const q = new URLSearchParams({ page: String(page), size: String(size), sortDirection });
    return companyRequest<NotificationPage>(`${endpoint}?${q.toString()}`);
  },

  async getUnreadCount(): Promise<number> {
    const res = await companyRequest<{ unreadCount?: number; count?: number }>('/api/v1/notifications/unread-count');
    return Number(res?.unreadCount ?? res?.count ?? 0);
  },

  markAsRead(id: number): Promise<NotificationItem> {
    return companyRequest<NotificationItem>(`/api/v1/notifications/${id}/read`, { method: 'PATCH' });
  },

  markAsUnread(id: number): Promise<NotificationItem> {
    return companyRequest<NotificationItem>(`/api/v1/notifications/${id}/unread`, { method: 'PATCH' });
  },

  markAllAsRead(): Promise<{ markedCount?: number }> {
    return companyRequest<{ markedCount?: number }>('/api/v1/notifications/read-all', { method: 'POST' });
  },

  dismiss(id: number): Promise<void> {
    return companyRequest<void>(`/api/v1/notifications/${id}/dismiss`, { method: 'POST' });
  },

  createStreamTicket(): Promise<{ ticket: string; expiresInSeconds: number }> {
    return companyRequest<{ ticket: string; expiresInSeconds: number }>('/api/v1/notifications/stream-ticket', {
      method: 'POST',
    });
  },

  getPreferences(): Promise<NotificationPreferences> {
    return companyRequest<NotificationPreferences>('/api/v1/notifications/preferences');
  },

  updatePreferences(payload: NotificationPreferences): Promise<NotificationPreferences> {
    return companyRequest<NotificationPreferences>('/api/v1/notifications/preferences', {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  getCalendarReminders(page = 0, size = 20): Promise<{ content: CalendarReminderItem[] }> {
    return companyRequest<{ content: CalendarReminderItem[] }>(`/api/v1/calendar/reminders?page=${page}&size=${size}`);
  },

  cancelCalendarReminder(id: number): Promise<void> {
    return companyRequest<void>(`/api/v1/calendar/reminders/${id}`, { method: 'DELETE' });
  },
};
