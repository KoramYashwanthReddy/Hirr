import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { MessagingDlqItem } from '../types/system-admin-billing.types';

export const systemAdminMessagingApi = {
  async getDlqMessages(): Promise<MessagingDlqItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/admin/messaging/dlq', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        if (Array.isArray(list)) return list;
      }
    } catch {
      // empty
    }
    return [];
  },

  async retryDlqMessage(id: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/admin/messaging/dlq/${encodeURIComponent(id)}/retry`, headers, {
        method: 'POST',
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },
};
