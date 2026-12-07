export interface DistributedCacheMetrics {
  redisAvailable: boolean;
  connectionStatus: string;
  hitRatio: number;
  totalRequests: number;
  cacheHits: number;
  cacheMisses: number;
  cacheFallbacks: number;
  staleWritesSuppressed: number;
  invalidationCount: number;
  pendingInvalidations: number;
  failedInvalidations: number;
  registeredNamespacesCount: number;
}

export interface DistributedCachePolicy {
  namespace: string;
  serviceName: string;
  domain: string;
  defaultTtlSeconds: number;
  maxTtlSeconds: number;
  tenantIsolated: boolean;
  evictionEligible: boolean;
  status: string;
}

export interface CacheInvalidationEvent {
  id: number;
  invalidationId: string;
  namespace: string;
  tenantId: string | null;
  reason: string;
  status: string;
  createdAt: string;
  completedAt: string | null;
  errorMessage: string | null;
}
