import { authFetch } from '../../../core/auth/session';
import { ROLE_REDIRECT_MAP } from '../data/auth.data';
import type { UserSession } from '../types/auth.types';

interface MembershipRecord {
  id?: number;
  companyId?: number;
  role?: string;
  status?: string;
  companyName?: string;
}

const COMPANY_ID_KEYS = ['current_company_id', 'active_company_id', 'company_id'];

function readStoredCompanyId(): string | null {
  try {
    for (const k of COMPANY_ID_KEYS) {
      const val = localStorage.getItem(k);
      if (val && /^\d+$/.test(val.trim())) return val.trim();
    }
  } catch {
    // ignore storage errors
  }
  return null;
}

function storeActiveCompanyId(companyId?: number | string): void {
  if (!companyId) return;
  try {
    const val = String(companyId);
    COMPANY_ID_KEYS.forEach((k) => localStorage.setItem(k, val));
  } catch {
    // ignore storage errors
  }
}

export async function resolveEffectiveWorkspaceRole(user?: UserSession | null): Promise<string> {
  const baseRole = (user?.role || 'USER').toUpperCase();
  if (baseRole !== 'USER' && baseRole !== 'CANDIDATE') return baseRole;

  try {
    const res = await authFetch('/api/company/my-memberships');
    if (!res.ok) return baseRole;
    const body = await res.json().catch(() => null);
    const raw = body?.data ?? body;
    const list: MembershipRecord[] = Array.isArray(raw) ? raw : raw ? [raw] : [];
    const active = list.filter((m) => !m.status || m.status.toUpperCase() === 'ACTIVE');
    const pool = active.length > 0 ? active : list;
    const storedId = readStoredCompanyId();
    const chosen = (storedId && pool.find((m) => String(m.companyId ?? m.id) === storedId)) || pool[0];
    if (chosen?.role) {
      storeActiveCompanyId(chosen.companyId ?? chosen.id);
      return chosen.role.toUpperCase();
    }
  } catch {
    // fallback to base role
  }
  return baseRole;
}

export async function resolvePostLoginRedirectUrl(user?: UserSession | null): Promise<string> {
  const params = new URLSearchParams(window.location.search);
  const token = params.get('inviteToken') || params.get('token');
  if (token) return `/onboarding/role-activation?token=${encodeURIComponent(token)}`;
  const redirect = params.get('redirect');
  if (redirect && redirect.startsWith('/')) return redirect;

  const userIdKey = user?.id ? `hyrr_welcome_completed_${user.id}` : null;
  const emailKey = user?.email ? `hyrr_welcome_completed_email_${user.email}` : null;
  const welcomeDone = (userIdKey && localStorage.getItem(userIdKey) === 'true') ||
    (emailKey && localStorage.getItem(emailKey) === 'true');
  if (!welcomeDone) return '/welcome';

  const effectiveRole = await resolveEffectiveWorkspaceRole(user);
  if (effectiveRole === 'COMPANY_OWNER') {
    const coStatus = (localStorage.getItem('hyrr_company_status') || '').toUpperCase();
    if (!coStatus || (coStatus !== 'APPROVED' && coStatus !== 'VERIFIED')) {
      return '/onboarding/verification';
    }
  }
  return ROLE_REDIRECT_MAP[effectiveRole] || '/app/user/';
}
