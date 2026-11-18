export interface JobQueueItem {
  name: string;
  queued: number;
  inFlight: number;
  failed: number;
  status: 'ACTIVE' | 'IDLE' | 'STALLED';
}

export interface SystemClusterMetrics {
  clusterStatus: 'HEALTHY' | 'DEGRADED' | 'CRITICAL';
  uptimeFormatted: string;
  activeNodes: number;
  totalNodes: number;
  cpuUsagePct: number;
  memoryUsagePct: number;
  jvmHeapUsedMb: number;
  jvmHeapMaxMb: number;
  activeJobQueues: JobQueueItem[];
  cacheHitRatioPct: number;
  redisLatencyMs: number;
  hikariActiveConnections: number;
  hikariIdleConnections: number;
}

export interface RunbookAction {
  id: string;
  name: string;
  category: 'CACHE' | 'MEMORY' | 'WORKER' | 'DATABASE' | 'MAINTENANCE';
  description: string;
  riskLevel: 'LOW' | 'MEDIUM' | 'HIGH';
  isSafeDuringPeak: boolean;
}

export interface RunbookExecutionResult {
  runbookId: string;
  success: boolean;
  message: string;
  executedAt: string;
  correlationId: string;
}
