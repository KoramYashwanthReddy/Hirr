import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';

export async function featureRequest<T>(path: string, init?: RequestInit): Promise<T> {
  const headers = await ensureAdminAuthHeaders();
  const response = await adminFetch(`/api/v1/system-roles/${path}`, {
    ...headers,
    'X-Correlation-ID': globalThis.crypto?.randomUUID?.() ?? `feature-${Date.now()}`,
  }, init);
  if (!response) throw new Error('Feature management service is unreachable.');
  const body = await response.json().catch(() => null);
  if (!response.ok) throw new Error(body?.message || `Feature request failed (${response.status}).`);
  if (body?.data === undefined) throw new Error('Feature response is incomplete.');
  return body.data as T;
}
