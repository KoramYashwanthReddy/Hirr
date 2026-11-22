import {
  RunbookAction,
  SystemClusterMetrics,
  SystemAdminDashboardMetrics,
} from '../types/system-admin.types';

export const DEFAULT_SYSTEM_ADMIN_DASHBOARD_METRICS: SystemAdminDashboardMetrics = {
  totalUsersCount: 0,
  activeUsersCount: 0,
  newUsersThisMonth: 0,
  totalCompaniesCount: 0,
  verifiedCompaniesCount: 0,
  pendingVerificationsCount: 0,
  enterpriseSubscriptionsCount: 0,
  recentCompanies: [],
  recentUsers: [],
};

export const SYSTEM_RUNBOOKS: RunbookAction[] = [
  { id: 'FLUSH_REDIS_CACHE', name: 'Purge Auxiliary Redis Caches', category: 'CACHE', description: 'Evicts all tenant query caches and recommendation keys with zero DB data loss.', riskLevel: 'LOW', isSafeDuringPeak: true },
  { id: 'TRIGGER_HEAP_DUMP', name: 'Run JVM Heap Diagnostic & GC Sweep', category: 'MEMORY', description: 'Triggers a concurrent mark sweep and records memory telemetry for leak prevention.', riskLevel: 'LOW', isSafeDuringPeak: true },
  { id: 'DRAIN_WORKER_POOL', name: 'Graceful Asynchronous Worker Drain', category: 'WORKER', description: 'Instructs background job workers to complete current tasks before restarting.', riskLevel: 'MEDIUM', isSafeDuringPeak: false },
  { id: 'REPLAY_DLQ_MESSAGES', name: 'Replay Dead Letter Queue (DLQ)', category: 'WORKER', description: 'Re-dispatches stalled outbox events back into their active processing streams.', riskLevel: 'MEDIUM', isSafeDuringPeak: true },
  { id: 'TOGGLE_MAINTENANCE_MODE', name: 'Toggle Operational Maintenance Window', category: 'MAINTENANCE', description: 'Enables graceful 503 read-only mode for non-admin tenant traffic.', riskLevel: 'HIGH', isSafeDuringPeak: false },
];

export const DEFAULT_CLUSTER_METRICS: SystemClusterMetrics = {
  clusterStatus: 'HEALTHY',
  uptimeFormatted: '14d 08h 42m',
  activeNodes: 4,
  totalNodes: 4,
  cpuUsagePct: 18.4,
  memoryUsagePct: 42.1,
  jvmHeapUsedMb: 612,
  jvmHeapMaxMb: 2048,
  activeJobQueues: [
    { name: 'email-dispatch-queue', queued: 12, inFlight: 2, failed: 0, status: 'ACTIVE' },
    { name: 'audit-hash-worker', queued: 4, inFlight: 1, failed: 0, status: 'ACTIVE' },
    { name: 'statutory-verify-sync', queued: 0, inFlight: 0, failed: 0, status: 'IDLE' },
    { name: 'dlq-unrouted-events', queued: 0, inFlight: 0, failed: 0, status: 'IDLE' },
  ],
  cacheHitRatioPct: 98.7,
  redisLatencyMs: 0.85,
  hikariActiveConnections: 8,
  hikariIdleConnections: 24,
};
