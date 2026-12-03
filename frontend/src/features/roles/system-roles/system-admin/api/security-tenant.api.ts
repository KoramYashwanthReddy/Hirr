import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  TenantSecuritySummary,
  TenantSecurityPolicy,
  TenantCrossCompanyAuth,
} from '../types/system-admin-security.types';

export const securityTenantApi = {
  getSummary: async (): Promise<TenantSecuritySummary> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/tenant-security/summary', headers);
    if (!res || !res.ok) throw new Error('Failed to load tenant summary');
    const json = await res.json();
    return json?.data || json;
  },

  getPolicies: async (): Promise<TenantSecurityPolicy[]> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/tenant-security/policies', headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  validateAccess: async (resourceType: string, resourceId: string, companyId: number) => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/tenant-security/validate', headers, {
      method: 'POST',
      body: JSON.stringify({ resourceType, resourceId, companyId }),
    });
    if (!res || !res.ok) throw new Error('Validation failed');
    const json = await res.json();
    return json?.data || json;
  },

  listActiveGrants: async (): Promise<TenantCrossCompanyAuth[]> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/tenant-security/cross-company-grants/active', headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  grantCrossCompanyAccess: async (payload: {
    sourceCompanyId: number;
    targetCompanyId: number;
    purpose: string;
    expiresInHours?: number;
  }): Promise<TenantCrossCompanyAuth> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/tenant-security/cross-company-grants', headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (!res || !res.ok) throw new Error('Failed to grant access');
    const json = await res.json();
    return json?.data || json;
  },

  revokeCrossCompanyAccess: async (authId: string): Promise<TenantCrossCompanyAuth> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/support/tenant-security/cross-company-grants/${encodeURIComponent(authId)}`, headers, {
      method: 'DELETE',
    });
    if (!res || !res.ok) throw new Error('Failed to revoke access');
    const json = await res.json();
    return json?.data || json;
  },
};
