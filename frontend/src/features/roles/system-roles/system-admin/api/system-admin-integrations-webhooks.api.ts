import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  InboundWebhookEvent,
  InboundWebhookStats,
  WebhookConfigData,
} from '../types/system-admin-integrations.types';

export const systemAdminIntegrationsWebhooksApi = {
  async getInboundStats(): Promise<InboundWebhookStats> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/webhooks/inbound/stats', headers);
      if (res?.ok) {
        const json = await res.json();
        const d = json.data || {};
        return {
          totalReceived: Number(d.totalReceived ?? 0),
          processedSuccessfully: Number(d.processedSuccessfully ?? 0),
          failedEvents: Number(d.failedEvents ?? 0),
          signatureFailures: Number(d.signatureFailures ?? 0),
          avgLatencyMs: Number(d.avgLatencyMs ?? 0),
        };
      }
    } catch {
      // return default
    }
    return { totalReceived: 0, processedSuccessfully: 0, failedEvents: 0, signatureFailures: 0, avgLatencyMs: 0 };
  },

  async getInboundEvents(provider?: string, status?: string, page: number = 0, size: number = 20): Promise<InboundWebhookEvent[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const params = new URLSearchParams({ page: String(page), size: String(size) });
      if (provider) params.set('provider', provider);
      if (status) params.set('status', status);
      const res = await adminFetch(`/api/v1/integrations/webhooks/inbound/events?${params.toString()}`, headers);
      if (res?.ok) {
        const json = await res.json();
        const content = json.data?.content || json.data || [];
        return Array.isArray(content) ? content : [];
      }
    } catch {
      // return empty
    }
    return [];
  },

  async replayInboundEvent(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/webhooks/inbound/events/${id}/replay`, {
      ...headers,
      method: 'POST',
    });
    return Boolean(res?.ok);
  },

  async getOutboundWebhooks(): Promise<WebhookConfigData[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/integrations/webhooks', headers);
      if (res?.ok) {
        const json = await res.json();
        return Array.isArray(json.data) ? json.data : [];
      }
    } catch {
      // return empty
    }
    return [];
  },

  async createOutboundWebhook(payload: { name: string; url: string; events: string; secretToken?: string }): Promise<WebhookConfigData> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/integrations/webhooks', {
      ...headers,
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (res?.ok) {
      const json = await res.json();
      return json.data;
    }
    throw new Error('Failed to create outbound webhook');
  },

  async deleteOutboundWebhook(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/integrations/webhooks/${id}`, {
      ...headers,
      method: 'DELETE',
    });
    return Boolean(res?.ok);
  },
};
