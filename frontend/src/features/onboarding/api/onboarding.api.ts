import { RoleActivationSession, RoleActivationPayload, CompanyVerificationStatus } from '../types/onboarding.types';
import { authFetch, getBrowserAccessToken, setBrowserAccessToken } from '../../../core/auth/session';

const JSON_HEADERS = {
  'Content-Type': 'application/json',
  Accept: 'application/json',
};

type ActivationConfirmationResponse = {
  success?: boolean;
  message?: string;
  data?: { token?: unknown; companyId?: unknown; companyName?: unknown; role?: unknown; redirectUrl?: unknown };
};

const getAuthHeaders = (): Record<string, string> => {
  const token = getBrowserAccessToken();
  return token ? { Authorization: `Bearer ${token}` } : {};
};

export const onboardingApi = {
  async initRoleActivation(token: string): Promise<{ success: boolean; data?: RoleActivationSession; message?: string }> {
    const res = await authFetch('/api/role-activation', {
      method: 'POST',
      headers: { ...JSON_HEADERS, ...getAuthHeaders() },
      body: JSON.stringify({ token }),
    });
    return res.json().catch(() => ({ success: false, message: 'Failed to initialize role activation.' }));
  },

  async updateRoleActivationStep(
    activationId: string,
    payload: RoleActivationPayload
  ): Promise<{ success: boolean; data?: RoleActivationSession; message?: string }> {
    const res = await authFetch(`/api/role-activation/${activationId}`, {
      method: 'PATCH',
      headers: { ...JSON_HEADERS, ...getAuthHeaders() },
      body: JSON.stringify(payload),
    });
    return res.json().catch(() => ({ success: false, message: 'Failed to update activation details.' }));
  },

  async confirmRoleActivation(activationId: string): Promise<{ success: boolean; message?: string; targetUrl?: string }> {
    const res = await authFetch(`/api/role-activation/${activationId}/confirm`, {
      method: 'POST',
      headers: { ...JSON_HEADERS, ...getAuthHeaders() },
      body: JSON.stringify({ confirmationAccepted: true }),
    });
    const body = await res.json().catch(() => null) as ActivationConfirmationResponse | null;
    if (!res.ok || !body?.success || !body?.data) {
      return { success: false, message: body?.message || 'Failed to confirm role activation.' };
    }
    const { token, companyId, companyName, role, redirectUrl } = body.data;
    if (typeof token !== 'string' || !token || (typeof companyId !== 'number' && typeof companyId !== 'string')
        || typeof role !== 'string' || typeof redirectUrl !== 'string' || !redirectUrl.startsWith('/')) {
      return { success: false, message: 'Activation response is incomplete. Please retry.' };
    }
    setBrowserAccessToken(token);
    localStorage.setItem('current_company_id', String(companyId));
    if (typeof companyName === 'string') localStorage.setItem('current_company_name', companyName);
    if (typeof role === 'string') localStorage.setItem('current_company_role', role);
    return { success: true, message: body.message, targetUrl: redirectUrl };
  },

  async getCompanyVerificationStatus(): Promise<{ success: boolean; data?: CompanyVerificationStatus; message?: string }> {
    const res = await authFetch('/api/company-verification/status', {
      method: 'GET',
      headers: { ...JSON_HEADERS, ...getAuthHeaders() },
    });
    return res.json().catch(() => ({ success: false, message: 'Failed to fetch verification status.' }));
  },

  async uploadVerificationDocument(caseId: string, documentType: string, file: File): Promise<{ success: boolean; message?: string }> {
    const formData = new FormData();
    formData.append('caseId', caseId);
    formData.append('documentType', documentType);
    formData.append('file', file);

    const token = getBrowserAccessToken();
    const headers: Record<string, string> = token ? { Authorization: `Bearer ${token}` } : {};

    const res = await authFetch('/api/company-verification/documents', {
      method: 'POST',
      headers,
      body: formData,
    });
    return res.json().catch(() => ({ success: false, message: 'Failed to upload verification document.' }));
  },
};
