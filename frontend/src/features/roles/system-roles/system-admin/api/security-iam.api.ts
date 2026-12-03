import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  IamSecuritySummary,
  PrivilegedPolicy,
  PrivilegedAccessRequest,
} from '../types/system-admin-security.types';

export const securityIamApi = {
  getSummary: async (): Promise<IamSecuritySummary> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/iam-security/summary', headers);
    if (!res || !res.ok) throw new Error('Failed to load IAM summary');
    const json = await res.json();
    return json?.data || json;
  },

  getPolicies: async (): Promise<PrivilegedPolicy[]> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/iam-security/policies', headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  requestPrivilegedAccess: async (payload: {
    targetUserEmail: string;
    requestedRole: string;
    justification: string;
    durationHours?: number;
  }): Promise<PrivilegedAccessRequest> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/iam-security/privileged-access/request', headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (!res || !res.ok) throw new Error('Failed to request elevation');
    const json = await res.json();
    return json?.data || json;
  },

  approvePrivilegedAccess: async (requestId: string): Promise<PrivilegedAccessRequest> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/support/iam-security/privileged-access/approve/${encodeURIComponent(requestId)}`, headers, {
      method: 'POST',
    });
    if (!res || !res.ok) throw new Error('Failed to approve elevation');
    const json = await res.json();
    return json?.data || json;
  },

  initiateStepUp: async (operationScope: string) => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/iam-security/step-up/initiate', headers, {
      method: 'POST',
      body: JSON.stringify({ operationScope }),
    });
    if (!res || !res.ok) throw new Error('Step-up challenge failed');
    const json = await res.json();
    return json?.data || json;
  },
};
