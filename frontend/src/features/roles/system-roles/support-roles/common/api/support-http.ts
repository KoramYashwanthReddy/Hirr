import { authFetch, getBrowserAccessToken, logoutBrowserSession } from '../../../../../../core/auth/session';
import { SupportApiResult } from '../types/support-common.types';

function createCorrelationId(): string {
  if (typeof globalThis.crypto?.randomUUID === 'function') {
    return globalThis.crypto.randomUUID();
  }
  return `sup-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

function getActiveCompanyHeader(): Record<string, string> {
  try {
    const cid =
      localStorage.getItem('current_company_id') ||
      localStorage.getItem('active_company_id') ||
      localStorage.getItem('company_id');
    return cid ? { 'X-Company-ID': cid } : {};
  } catch {
    return {};
  }
}

function normalizeErrorMessage(status: number, body: Record<string, unknown> | null): string {
  if (status === 401) return 'Session expired. Please sign in again.';
  if (status === 403) return 'Access denied for your current support role.';
  if (status === 429) return 'Rate limit exceeded. Please wait and retry.';
  const rawMsg = body && typeof body.message === 'string' ? body.message : null;
  if (rawMsg && !/exception|sql|hibernate|stack/i.test(rawMsg)) {
    return rawMsg;
  }
  return `Request failed (HTTP ${status || 500}).`;
}

export async function supportRequest<T>(
  url: string,
  options: RequestInit = {},
): Promise<SupportApiResult<T>> {
  const correlationId = createCorrelationId();
  const token = getBrowserAccessToken();
  const headers: Record<string, string> = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    'X-Correlation-ID': correlationId,
    ...getActiveCompanyHeader(),
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(options.headers as Record<string, string> | undefined),
  };

  try {
    const res = await authFetch(url, { ...options, headers });
    const respCorrelation = res.headers.get('x-correlation-id') || correlationId;
    let parsed: Record<string, unknown> | null = null;
    try {
      const text = await res.text();
      parsed = text ? (JSON.parse(text) as Record<string, unknown>) : null;
    } catch {
      parsed = null;
    }

    if (!res.ok) {
      return {
        ok: false,
        status: res.status,
        data: null,
        error: normalizeErrorMessage(res.status, parsed),
        correlationId: respCorrelation,
      };
    }

    const payload = parsed && 'data' in parsed ? (parsed.data as T) : (parsed as unknown as T);
    return {
      ok: true,
      status: res.status,
      data: payload,
      error: null,
      correlationId: respCorrelation,
    };
  } catch {
    return {
      ok: false,
      status: 0,
      data: null,
      error: 'Network error: unable to reach support service.',
      correlationId,
    };
  }
}

export async function performSupportLogout(): Promise<void> {
  await logoutBrowserSession();
  window.location.replace('/login');
}
