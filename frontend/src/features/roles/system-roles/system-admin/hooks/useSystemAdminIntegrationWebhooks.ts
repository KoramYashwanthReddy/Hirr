import { useState, useEffect, useCallback } from 'react';
import {
  InboundWebhookEvent,
  InboundWebhookStats,
  WebhookConfigData,
} from '../types/system-admin-integrations.types';
import { systemAdminIntegrationsWebhooksApi } from '../api/system-admin-integrations-webhooks.api';

export function useSystemAdminIntegrationWebhooks() {
  const [stats, setStats] = useState<InboundWebhookStats | null>(null);
  const [events, setEvents] = useState<InboundWebhookEvent[]>([]);
  const [outboundWebhooks, setOutboundWebhooks] = useState<WebhookConfigData[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [replayingId, setReplayingId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [st, ev, out] = await Promise.all([
        systemAdminIntegrationsWebhooksApi.getInboundStats(),
        systemAdminIntegrationsWebhooksApi.getInboundEvents(),
        systemAdminIntegrationsWebhooksApi.getOutboundWebhooks(),
      ]);
      setStats(st);
      setEvents(ev);
      setOutboundWebhooks(out);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load webhooks');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const replayEvent = async (id: number) => {
    setReplayingId(id);
    try {
      const ok = await systemAdminIntegrationsWebhooksApi.replayInboundEvent(id);
      if (ok) await loadData();
      return ok;
    } finally {
      setReplayingId(null);
    }
  };

  const createWebhook = async (payload: { name: string; url: string; events: string; secretToken?: string }) => {
    const item = await systemAdminIntegrationsWebhooksApi.createOutboundWebhook(payload);
    await loadData();
    return item;
  };

  const deleteWebhook = async (id: number) => {
    const ok = await systemAdminIntegrationsWebhooksApi.deleteOutboundWebhook(id);
    if (ok) await loadData();
    return ok;
  };

  return {
    stats,
    events,
    outboundWebhooks,
    loading,
    replayingId,
    error,
    refresh: loadData,
    replayEvent,
    createWebhook,
    deleteWebhook,
  };
}
