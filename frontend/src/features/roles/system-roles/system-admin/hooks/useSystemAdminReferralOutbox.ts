import { useState, useEffect, useCallback } from 'react';
import { ReferralOutboxEventItem, ReferralOutboxMetrics } from '../types/system-admin-referrals.types';
import { systemAdminReferralsInfraApi } from '../api/system-admin-referrals-infra.api';

export const useSystemAdminReferralOutbox = () => {
  const [metrics, setMetrics] = useState<ReferralOutboxMetrics | null>(null);
  const [events, setEvents] = useState<ReferralOutboxEventItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [met, evs] = await Promise.all([
        systemAdminReferralsInfraApi.getOutboxMetrics(),
        systemAdminReferralsInfraApi.getOutboxEvents(),
      ]);
      setMetrics(met);
      setEvents(evs);
    } catch (err: any) {
      setError(err.message || 'Failed to load referral outbox events');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const replayEvent = async (eventId: string | number) => {
    const ok = await systemAdminReferralsInfraApi.replayOutboxEvent(eventId);
    if (ok) {
      setActionSuccess(`Outbox event ${eventId} successfully queued for replay.`);
      await loadData();
    } else {
      setError(`Failed to replay outbox event ${eventId}.`);
    }
  };

  return {
    metrics,
    events,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    replayEvent,
    refresh: loadData,
  };
};
