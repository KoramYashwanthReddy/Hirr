import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { PaymentProviderConfig, PaymentModesConfig, WebhookStats } from '../types/system-admin-billing.types';
import { DEFAULT_PAYMENT_MODES, EMPTY_WEBHOOK_STATS } from '../data/system-admin-billing.data';

export const systemAdminGatewaysApi = {
  async getPaymentProviders(): Promise<PaymentProviderConfig[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/payment-providers', headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (data.providers && Array.isArray(data.providers)) {
          return data.providers;
        }
      }
    } catch {
      // empty list
    }
    return [];
  },

  async setDefaultProvider(provider: string): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/billing/payment-providers', headers, {
      method: 'PUT',
      body: JSON.stringify({ defaultProvider: provider }),
    });
    return res?.json();
  },

  async testPaymentConnection(provider: string, keyId?: string, keySecret?: string): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/billing/payment-providers/razorpay/test', headers, {
      method: 'POST',
      body: JSON.stringify({ keyId, keySecret }),
    });
    return res?.json();
  },

  async getPaymentModes(): Promise<PaymentModesConfig> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/payment-modes', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // default
    }
    return DEFAULT_PAYMENT_MODES;
  },

  async updatePaymentModes(modes: PaymentModesConfig): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/billing/payment-modes', headers, {
      method: 'PUT',
      body: JSON.stringify(modes),
    });
    return res?.json();
  },

  async getWebhookStats(): Promise<WebhookStats> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/monitoring/metrics', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        return {
          totalReceived: Number(d.webhookCount || 0),
          processedSuccessfully: Number(d.webhookSuccessCount || 0),
          failedRetries: Number(d.webhookFailedCount || 0),
          pendingRetries: 0,
          lastReceivedAt: d.lastWebhookAt || undefined,
        };
      }
    } catch {
      // empty stats
    }
    return EMPTY_WEBHOOK_STATS;
  },
};
