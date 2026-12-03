import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { BillingNotificationItem } from '../types/system-admin-billing.types';

export const systemAdminBillingNotificationsApi = {
  async getNotificationStats(): Promise<{ totalSent: number; delivered: number; failed: number }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/notifications/stats', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        return {
          totalSent: Number(d.totalSent || 0),
          delivered: Number(d.delivered || 0),
          failed: Number(d.failed || 0),
        };
      }
    } catch {
      // Return zeroes
    }
    return { totalSent: 0, delivered: 0, failed: 0 };
  },

  async getNotifications(page = 0, size = 20, status?: string, type?: string, search?: string): Promise<BillingNotificationItem[]> {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    if (status && status !== 'ALL') params.append('status', status);
    if (type && type !== 'ALL') params.append('type', type);
    if (search?.trim()) params.append('search', search.trim());

    try {
      const res = await adminFetch(`/api/v1/system-roles/billing/notifications?${params.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data?.content || body.data || body;
        if (Array.isArray(list)) {
          return list.map((item: any) => ({
            id: item.id,
            recipientEmail: item.recipientEmail || item.to || '',
            subject: item.subject || 'Automated Billing Alert',
            templateType: item.templateType || item.type || 'INVOICE_GENERATED',
            status: item.status || 'DELIVERED',
            sentAt: item.sentAt || item.createdAt,
            retryCount: Number(item.retryCount || 0),
            errorMessage: item.errorMessage,
            bodyPreview: item.bodyPreview || item.contentSnippet,
          }));
        }
      }
    } catch {
      // Return empty list
    }
    return [];
  },

  async retryNotification(id: number): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/notifications/${id}/retry`, headers, {
      method: 'POST',
    });
    return res?.json();
  },

  async processAllRetries(): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/billing/notifications/process-retries', headers, {
      method: 'POST',
    });
    return res?.json();
  },
};
