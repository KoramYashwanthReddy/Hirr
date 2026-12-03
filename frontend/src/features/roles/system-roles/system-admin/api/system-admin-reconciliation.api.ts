import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { ReconciliationItem, WebhookEventItem } from '../types/system-admin-billing.types';

export const systemAdminReconciliationApi = {
  async getReconciliationLogs(): Promise<ReconciliationItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/operations/reconciliation', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data?.content || body.data || body;
        if (Array.isArray(list)) {
          return list.map((r: any) => ({
            id: r.id,
            transactionReference: r.transactionReference || r.reference || `TXN-${r.id}`,
            orderId: r.orderId,
            invoiceNumber: r.invoiceNumber,
            gatewayAmount: Number(r.gatewayAmount || 0),
            ledgerAmount: Number(r.ledgerAmount || 0),
            difference: Number(r.difference || 0),
            provider: r.provider || 'RAZORPAY',
            status: r.status || 'MATCHED',
            reason: r.reason,
            reconciledAt: r.reconciledAt || r.createdAt || new Date().toISOString(),
          }));
        }
      }
    } catch {
      // Return empty list
    }
    return [];
  },

  async getWebhookLogs(): Promise<WebhookEventItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/operations/webhooks', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data?.content || body.data || body;
        if (Array.isArray(list)) {
          return list.map((w: any) => ({
            id: w.id,
            provider: w.provider || 'RAZORPAY',
            eventType: w.eventType || 'payment.captured',
            eventId: w.eventId || `evt_${w.id}`,
            status: w.status || 'PROCESSED',
            attempts: Number(w.attempts || 1),
            payloadJson: w.payloadJson,
            receivedAt: w.receivedAt || w.createdAt || new Date().toISOString(),
          }));
        }
      }
    } catch {
      // Return empty list
    }
    return [];
  },
};
