import { roleRouteAllowed, type RoleRoutePolicy } from './role-route-policy.ts';

export type AccessState = 'allowed' | 'unauthenticated' | 'forbidden' | 'unavailable';
export type AccessDecision = { state: AccessState; role?: string };
export type IdentityResult = { status: number; data: unknown };

export async function resolveRoleRouteAccess(
  policy: RoleRoutePolicy,
  hasToken: boolean,
  readIdentity: (path: string) => Promise<IdentityResult>,
): Promise<AccessDecision> {
  if (!hasToken) return { state: 'unauthenticated' };
  const identity = await readIdentity('/api/auth/me');
  if (identity.status === 401) return { state: 'unauthenticated' };
  if (identity.status === 403) return { state: 'forbidden' };
  if (identity.status !== 200 || !identity.data || typeof identity.data !== 'object') return { state: 'unavailable' };
  const user = identity.data as { role?: unknown; active?: boolean; deleted?: boolean };
  if (user.active !== true || user.deleted === true) return { state: 'forbidden' };
  if (policy.scope === 'global') {
    if (!roleRouteAllowed(policy, user.role)) return { state: 'forbidden' };
    return { state: 'allowed', role: String(user.role).toUpperCase() };
  }

  const context = await readIdentity('/api/company/active-context');
  if (context.status === 401) return { state: 'unauthenticated' };
  if (context.status === 403) return { state: 'forbidden' };
  if (context.status !== 200 || !context.data || typeof context.data !== 'object') return { state: 'unavailable' };
  const company = context.data as { companyId?: unknown; role?: unknown; membershipStatus?: unknown };
  if (!company.companyId || company.membershipStatus !== 'ACTIVE' || !roleRouteAllowed(policy, company.role)) return { state: 'forbidden' };
  return { state: 'allowed', role: String(company.role).toUpperCase() };
}
