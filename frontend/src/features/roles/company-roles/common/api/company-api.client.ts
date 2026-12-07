import {
  authFetch,
  getBrowserAccessToken,
  refreshBrowserSession,
} from '../../../../../core/auth/session';
import { CompanyApiError, CompanyContextInfo } from '../types/company-common.types';

const ACTIVE_COMPANY_KEYS = ['current_company_id', 'active_company_id', 'company_id'];

export function getStoredCompanyId(): string | null {
  try {
    for (const key of ACTIVE_COMPANY_KEYS) {
      const val = localStorage.getItem(key);
      if (val && /^\d+$/.test(val.trim())) return val.trim();
    }
  } catch {
    // ignore storage errors
  }
  return null;
}

export function setStoredCompanyId(companyId: number | string | null, companyName?: string): void {
  try {
    if (companyId === null || companyId === undefined || companyId === '') {
      ACTIVE_COMPANY_KEYS.forEach((k) => localStorage.removeItem(k));
      localStorage.removeItem('current_company_name');
      return;
    }
    const val = String(companyId);
    ACTIVE_COMPANY_KEYS.forEach((k) => localStorage.setItem(k, val));
    if (companyName) localStorage.setItem('current_company_name', companyName);
  } catch {
    // ignore storage errors
  }
}

export async function ensureCompanyToken(): Promise<string | null> {
  const existing = getBrowserAccessToken();
  if (existing) return existing;
  return refreshBrowserSession();
}

export async function resolveActiveCompany(): Promise<CompanyContextInfo | null> {
  try {
    const res = await companyRequest<
      Array<{ id?: number; companyId?: number; name?: string; companyName?: string; role?: string; status?: string }> |
      { id?: number; companyId?: number; name?: string; companyName?: string; role?: string; status?: string }
    >('/api/company/my-memberships');
    const list = Array.isArray(res) ? res : res ? [res] : [];
    const storedId = getStoredCompanyId();
    const match = (storedId && list.find((c) => String(c.companyId ?? c.id) === storedId)) || list[0];
    const id = match?.companyId ?? match?.id;
    if (id) {
      const name = match?.companyName || match?.name || `Company #${id}`;
      setStoredCompanyId(id, name);
      return { id, name, role: match?.role, status: match?.status };
    }
  } catch {
    const stored = getStoredCompanyId();
    const storedName = localStorage.getItem('current_company_name') || undefined;
    if (stored) return { id: Number(stored), name: storedName || `Company #${stored}` };
  }
  return null;
}

export async function resolveActiveCompanyId(): Promise<string | null> {
  const stored = getStoredCompanyId();
  if (stored) return stored;
  const info = await resolveActiveCompany();
  return info ? String(info.id) : null;
}

export async function companyRequest<T>(path: string, options: RequestInit = {}): Promise<T> {
  const token = await ensureCompanyToken();
  const companyId = getStoredCompanyId();
  const headers = new Headers(options.headers || {});
  if (!headers.has('Accept')) headers.set('Accept', 'application/json');
  if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (token) headers.set('Authorization', `Bearer ${token}`);
  if (companyId) headers.set('X-Company-ID', companyId);

  const response = await authFetch(path, { ...options, headers, credentials: 'include' });
  const correlationId = response.headers.get('x-correlation-id') || undefined;
  const payload = await response.json().catch(() => null);

  if (!response.ok || (payload && payload.success === false)) {
    const err: CompanyApiError = {
      status: response.status,
      message: payload?.message || `Request failed with status ${response.status}`,
      correlationId,
    };
    throw err;
  }

  if (payload && typeof payload === 'object' && 'data' in payload) {
    return payload.data as T;
  }
  return payload as T;
}
