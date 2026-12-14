import { getCsrfHeaders } from './csrf';

const ACCESS_TOKEN_KEYS = ['hyrr_access_token', 'token', 'auth_token', 'hyrr_auth_token', 'hyrr_token', 'careertrack_token', 'jwt'];
const REFRESH_TOKEN_KEYS = ['hyrr_refresh_token', 'refresh_token'];
const REFRESH_LOCK_NAME = 'hyrr-refresh-token-rotation';
const REFRESH_CHANNEL_NAME = 'hyrr-auth-refresh-v1';
const REFRESH_COORDINATION_SETTLE_MS = 40;
let refreshInFlight: Promise<string | null> | null = null;
let accessToken: string | null = null;
let verifiedBrowserRole: string | null = null;
const refreshSourceId = globalThis.crypto?.randomUUID?.() || `${Date.now()}-${Math.random()}`;
const refreshChannel = typeof BroadcastChannel === 'function' ? new BroadcastChannel(REFRESH_CHANNEL_NAME) : null;
const peerRefreshes = new Set<string>();
const peerRefreshWaiters = new Set<() => void>();
const REFRESH_FALLBACK_TIMEOUT_MS = 5000;
const ACTIVE_COMPANY_KEYS = ['current_company_id', 'active_company_id', 'company_id'];

function purgeLegacyRefreshTokens(): void {
  try {
    REFRESH_TOKEN_KEYS.forEach((key) => localStorage.removeItem(key));
  } catch {}
}

function purgePersistedAccessTokens(): void {
  try { ACCESS_TOKEN_KEYS.forEach((key) => localStorage.removeItem(key)); } catch {}
}

if (typeof window !== 'undefined') {
  purgeLegacyRefreshTokens();
  purgePersistedAccessTokens();
}

export function hasRememberedBrowserSession(): boolean {
  try {
    return Boolean(localStorage.getItem('hyrr_user_data') || localStorage.getItem('user'));
  } catch {
    return false;
  }
}

export function getCurrentUserData(): { id?: string | number; email?: string; role?: string; name?: string } | null {
  try {
    const raw = localStorage.getItem('hyrr_user_data') || localStorage.getItem('user');
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function getCurrentUserRole(): string | null {
  if (verifiedBrowserRole) return verifiedBrowserRole;
  try {
    const user = getCurrentUserData();
    if (user?.role) return String(user.role).toUpperCase();
    const role = localStorage.getItem('current_company_role') || localStorage.getItem('role');
    return role ? role.toUpperCase() : null;
  } catch {
    return null;
  }
}

/** A server-confirmed role for workspace presentation; never used as API authority. */
export function setVerifiedBrowserRole(role: string | null): void {
  verifiedBrowserRole = role;
}

export function isPlatformAdminRole(role?: string | null): boolean {
  const r = (role || getCurrentUserRole() || '').toUpperCase();
  return [
    'SUPER_ADMIN', 'ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN',
    'COMPLIANCE_ADMIN', 'AUDIT_ADMIN', 'SUPPORT_ADMIN',
    'FINANCE_ADMIN', 'BILLING_ADMIN', 'OPERATIONS_ADMIN',
  ].includes(r);
}

refreshChannel?.addEventListener('message', ({ data }) => {
  if (!data || data.sourceId === refreshSourceId) return;
  if (data.type === 'refresh-start' && typeof data.sourceId === 'string') peerRefreshes.add(data.sourceId);
  if (data.type === 'refresh-complete' && typeof data.sourceId === 'string') {
    peerRefreshes.delete(data.sourceId);
    if (peerRefreshes.size === 0) peerRefreshWaiters.forEach(resolve => resolve());
  }
});

async function waitForPeerRefresh(): Promise<void> {
  if (peerRefreshes.size === 0) return;
  await Promise.race([
    new Promise<void>(resolve => peerRefreshWaiters.add(resolve)),
    new Promise<void>(resolve => window.setTimeout(resolve, REFRESH_FALLBACK_TIMEOUT_MS)),
  ]);
  peerRefreshWaiters.clear();
}

export function getBrowserAccessToken(): string | null {
  return accessToken;
}

export function setBrowserAccessToken(token: string | null): void {
  if (accessToken !== token) verifiedBrowserRole = null;
  accessToken = token;
  purgePersistedAccessTokens();
}

function clearBrowserSession(): void {
  setBrowserAccessToken(null);
  try { [...REFRESH_TOKEN_KEYS, 'hyrr_user_data', 'user'].forEach((key) => localStorage.removeItem(key)); } catch {}
  try { ACTIVE_COMPANY_KEYS.forEach((key) => localStorage.removeItem(key)); } catch {}
  try { ['current_company_name', 'company_name', 'current_company_role'].forEach((key) => localStorage.removeItem(key)); } catch {}
  try { sessionStorage.clear(); } catch {}
}

function getActiveCompanyId(): string | null {
  try {
    for (const key of ACTIVE_COMPANY_KEYS) {
      const value = localStorage.getItem(key)?.trim();
      if (value && /^[1-9]\d*$/.test(value)) return value;
    }
  } catch {}
  return null;
}

async function requestAccessToken(failedToken: string): Promise<string | null> {
  const currentToken = getBrowserAccessToken();
  if (currentToken && currentToken !== failedToken) return currentToken;
  const controller = new AbortController();
  const timeout = window.setTimeout(() => controller.abort(), 5000);
  let response: Response;
  try {
    const csrfHeaders = await getCsrfHeaders(controller.signal);
    response = await fetch('/api/auth/refresh', {
      method: 'POST',
      headers: { Accept: 'application/json', 'Content-Type': 'application/json', ...csrfHeaders },
      body: '{}',
      credentials: 'same-origin',
      signal: controller.signal,
    });
  } finally {
    window.clearTimeout(timeout);
  }
  if (!response.ok) {
    if (response.status === 401) clearBrowserSession();
    return null;
  }

  const body = await response.json().catch(() => null);
  const data = body?.data || body;
  if (!data?.accessToken || typeof data.accessToken !== 'string') return null;
  setBrowserAccessToken(data.accessToken);
  purgeLegacyRefreshTokens();
  if (data.user) {
    try { localStorage.setItem('hyrr_user_data', JSON.stringify(data.user)); } catch {}
  }
  return data.accessToken;
}

async function rotateAccessToken(failedToken: string): Promise<string | null> {
  if (refreshInFlight) return refreshInFlight;

  const run = async () => {
    const locks = typeof navigator !== 'undefined' ? navigator.locks : undefined;
    if (!locks && refreshChannel) {
      // Without Web Locks, jitter election and wait for an in-progress tab instead of
      // broadcasting its bearer token or racing the rotating HttpOnly cookie.
      await new Promise(resolve => window.setTimeout(resolve, 25 + Math.floor(Math.random() * 75)));
      await waitForPeerRefresh();
    }
    if (locks) {
      return locks.request(REFRESH_LOCK_NAME, async () => {
        if (refreshChannel) await new Promise(resolve => window.setTimeout(resolve, REFRESH_COORDINATION_SETTLE_MS));
        const latestToken = getBrowserAccessToken();
        if (latestToken && latestToken !== failedToken) return latestToken;
        if (peerRefreshes.size > 0) await waitForPeerRefresh();
        refreshChannel?.postMessage({ type: 'refresh-start', sourceId: refreshSourceId });
        try {
          return await requestAccessToken(failedToken);
        } finally {
          refreshChannel?.postMessage({ type: 'refresh-complete', sourceId: refreshSourceId });
        }
      });
    }
    refreshChannel?.postMessage({ type: 'refresh-start', sourceId: refreshSourceId });
    try {
      return await requestAccessToken(failedToken);
    } finally {
      refreshChannel?.postMessage({ type: 'refresh-complete', sourceId: refreshSourceId });
    }
  };

  refreshInFlight = run().catch(() => null).finally(() => { refreshInFlight = null; });
  return refreshInFlight;
}

export async function refreshBrowserSession(): Promise<string | null> {
  const failedToken = getBrowserAccessToken() || '';
  return rotateAccessToken(failedToken);
}

function isRefreshEligible(url: URL, method: string, hadAccessToken: boolean): boolean {
  return hadAccessToken
    && url.origin === window.location.origin
    && url.pathname.startsWith('/api/')
    && url.pathname !== '/api/auth/refresh'
    && url.pathname !== '/api/auth/logout'
    && method !== 'OPTIONS';
}

/** Adds the access token and retries one 401 after a single-flight cookie rotation. */
export async function authFetch(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
  const original = new Request(input instanceof URL ? input.toString() : input, init);
  const url = new URL(original.url, window.location.href);
  const sameOriginApi = url.origin === window.location.origin && url.pathname.startsWith('/api/');
  const tokenBeforeRequest = getBrowserAccessToken();
  const execute = (token: string | null) => {
    const request = original.clone();
    const headers = new Headers(request.headers);
    if (sameOriginApi) {
      if (token) headers.set('Authorization', `Bearer ${token}`);
      const companyId = getActiveCompanyId();
      if (companyId && !headers.has('X-Company-ID')) headers.set('X-Company-ID', companyId);
    }
    purgeLegacyRefreshTokens();
    return fetch(new Request(request, { headers, credentials: request.credentials || 'same-origin' }));
  };

  const response = await execute(tokenBeforeRequest);
  if (response.status !== 401 || !isRefreshEligible(url, original.method, Boolean(tokenBeforeRequest))) return response;

  const refreshedToken = await rotateAccessToken(tokenBeforeRequest!);
  if (!refreshedToken) {
    clearBrowserSession();
    window.dispatchEvent(new CustomEvent('hirr:auth:session-expired', { detail: { reason: 'Refresh credential expired or revoked' } }));
    return response;
  }
  return execute(refreshedToken);
}

/** Revokes the server session cookie and then removes local session state. */
export async function logoutBrowserSession(): Promise<void> {
  const token = getBrowserAccessToken();
  const controller = new AbortController();
  const timeout = window.setTimeout(() => controller.abort(), 5000);
  try {
    const csrfHeaders = await getCsrfHeaders(controller.signal);
    await fetch('/api/auth/logout', {
      method: 'POST',
      headers: { ...csrfHeaders, ...(token ? { Authorization: `Bearer ${token}` } : {}) },
      credentials: 'same-origin',
      signal: controller.signal,
    }).catch(() => undefined);
  } finally {
    window.clearTimeout(timeout);
    clearBrowserSession();
  }
}

