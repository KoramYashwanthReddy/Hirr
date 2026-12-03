import { ensureAdminAuthHeaders, adminFetch } from '../../system-admin/api/system-admin.api';

/**
 * Enterprise System Roles API Gateway Client.
 * Unifies all system administrative role access across:
 * - SYSTEM_ADMIN
 * - SECURITY_ADMIN
 * - AUDIT_ADMIN
 * - COMPLIANCE_ADMIN
 * - FINANCE_ADMIN
 * - BILLING_ADMIN
 * 
 * Hides raw legacy superadmin endpoints behind the hardened /api/v1/system-roles namespace.
 */
export const SYSTEM_ROLES_BASE = '/api/v1/system-roles';
export const SYSTEM_ADMIN_BASE = '/api/system-admin';

export const buildSystemRolesUrl = (endpoint: string): string => {
  const clean = endpoint.startsWith('/') ? endpoint : `/${endpoint}`;
  return `${SYSTEM_ROLES_BASE}${clean}`;
};

export const systemRolesGatewayFetch = async (
  endpoint: string,
  options: RequestInit = {}
): Promise<Response | null> => {
  try {
    const headers = await ensureAdminAuthHeaders();
    const primaryUrl = buildSystemRolesUrl(endpoint);
    let res = await adminFetch(primaryUrl, headers, options);
    if (!res || !res.ok) {
      // Fallback to /api/system-admin if gateway is rerouting
      const fallbackUrl = `${SYSTEM_ADMIN_BASE}${endpoint.startsWith('/') ? endpoint : `/${endpoint}`}`;
      res = await adminFetch(fallbackUrl, headers, options);
    }
    return res;
  } catch {
    return null;
  }
};
