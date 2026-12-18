import { passwordProof } from '../../../../auth/api/passkeys';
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
    targetUserId: number;
    targetUserEmail: string;
    requestedRole: string;
    purpose: string;
    durationHours?: number;
  }): Promise<PrivilegedAccessRequest> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/iam-security/privileged-access/request', headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (!res || !res.ok) throw new Error('Failed to request a role change');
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

  assignApprovedRole: async (payload: {
    approvedRequestId: string;
    targetUserId: number;
    targetUserEmail: string;
    newRole: string;
    credential: string;
    reason: string;
  }): Promise<void> => {
    const headers = await ensureAdminAuthHeaders();
    const operationScope = payload.newRole === 'USER' ? 'OP_DEMOTE_ADMIN_ROLE' : 'OP_ASSIGN_ADMIN_ROLE';
    const verification = await adminFetch('/api/v1/support/iam-security/step-up/verify', headers, {
      method: 'POST', body: JSON.stringify({ operationScope, credential: payload.credential, proof: await passwordProof('iam:' + operationScope) }),
    });
    if (!verification?.ok) throw new Error('Step-up verification failed');
    const verified = await verification.json();
    const stepUpAuthToken = verified?.data?.authToken;
    if (typeof stepUpAuthToken !== 'string') throw new Error('Step-up token was not returned');
    const assignment = await adminFetch('/api/v1/support/iam-security/roles/assign-privileged', headers, {
      method: 'POST', body: JSON.stringify({
        approvedRequestId: payload.approvedRequestId,
        targetUserId: payload.targetUserId,
        targetUserEmail: payload.targetUserEmail,
        newRole: payload.newRole,
        stepUpAuthToken,
        reason: payload.reason,
      }),
    });
    if (!assignment?.ok) throw new Error('Approved role change was rejected');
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
