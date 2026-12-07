import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import type { AuthorizationPerformanceSnapshot } from '../types/authorization-performance.types';

export async function getAuthorizationPerformance(): Promise<AuthorizationPerformanceSnapshot> {
  const headers = await ensureAdminAuthHeaders();
  const response = await adminFetch('/api/v1/iam/performance/summary', {
    ...headers,
    'X-Correlation-ID': globalThis.crypto?.randomUUID?.() ?? `iam-${Date.now()}`,
  });
  if (!response) throw new Error('Authorization telemetry is unreachable.');
  const body = await response.json().catch(() => null);
  if (!response.ok) throw new Error(body?.message || `Authorization telemetry failed (${response.status}).`);
  if (!body?.data) throw new Error('Authorization telemetry response is incomplete.');
  return body.data as AuthorizationPerformanceSnapshot;
}
