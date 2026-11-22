import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  ReferralOutboxEventItem,
  ReferralOutboxMetrics,
  WorkerTaskLease,
  WorkerLeaseMetrics,
  WorkerExecutionSummary,
} from '../types/system-admin-referrals.types';

export const systemAdminReferralsInfraApi = {
  async getOutboxMetrics(): Promise<ReferralOutboxMetrics> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/outbox/metrics', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // empty
    }
    return {
      totalEvents: 0,
      pendingCount: 0,
      failedCount: 0,
      deadLetterCount: 0,
      publishedCount: 0,
      avgDeliveryLatencyMs: 0,
    };
  },

  async getOutboxEvents(): Promise<ReferralOutboxEventItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/outbox/events', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data?.content || body.data || body;
        if (Array.isArray(list)) return list;
      }
    } catch {
      // empty
    }
    return [];
  },

  async replayOutboxEvent(eventId: string | number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/superadmin/referrals/outbox/events/${eventId}/replay`, headers, {
        method: 'POST',
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async getWorkerMetrics(): Promise<WorkerLeaseMetrics> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/workers/metrics', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // empty
    }
    return {
      totalActiveLeases: 0,
      staleLeaseCount: 0,
      completedTasksLastHour: 0,
      sweepRunsToday: 0,
      healthStatus: 'HEALTHY',
    };
  },

  async getWorkerLeases(): Promise<WorkerTaskLease[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/workers/leases', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data?.content || body.data || body;
        if (Array.isArray(list)) return list;
      }
    } catch {
      // empty
    }
    return [];
  },

  async recoverStaleLeases(): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/workers/recover', headers, {
        method: 'POST',
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async triggerMaturationSweep(): Promise<WorkerExecutionSummary | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/workers/sweeps/maturation', headers, {
        method: 'POST',
      });
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // empty
    }
    return null;
  },

  async triggerExpirationSweep(): Promise<WorkerExecutionSummary | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/workers/sweeps/expiration', headers, {
        method: 'POST',
      });
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // empty
    }
    return null;
  },
};
