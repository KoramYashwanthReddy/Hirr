import { RoleActivationSession, RoleActivationPayload, CompanyVerificationStatus } from '../types/onboarding.types';

const JSON_HEADERS = {
  'Content-Type': 'application/json',
  Accept: 'application/json',
};

const getAuthHeaders = (): Record<string, string> => {
  const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('token');
  return token ? { Authorization: `Bearer ${token}` } : {};
};

export const onboardingApi = {
  async initRoleActivation(token: string): Promise<{ success: boolean; data?: RoleActivationSession; message?: string }> {
    const res = await fetch('/api/role-activation', {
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
    const res = await fetch(`/api/role-activation/${activationId}`, {
      method: 'PATCH',
      headers: { ...JSON_HEADERS, ...getAuthHeaders() },
      body: JSON.stringify(payload),
    });
    return res.json().catch(() => ({ success: false, message: 'Failed to update activation details.' }));
  },

  async confirmRoleActivation(activationId: string): Promise<{ success: boolean; message?: string; targetUrl?: string }> {
    const res = await fetch(`/api/role-activation/${activationId}/confirm`, {
      method: 'POST',
      headers: { ...JSON_HEADERS, ...getAuthHeaders() },
    });
    return res.json().catch(() => ({ success: false, message: 'Failed to confirm role activation.' }));
  },

  async getCompanyVerificationStatus(): Promise<{ success: boolean; data?: CompanyVerificationStatus; message?: string }> {
    const res = await fetch('/api/company-verification/status', {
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

    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('token');
    const headers: Record<string, string> = token ? { Authorization: `Bearer ${token}` } : {};

    const res = await fetch('/api/company-verification/documents', {
      method: 'POST',
      headers,
      body: formData,
    });
    return res.json().catch(() => ({ success: false, message: 'Failed to upload verification document.' }));
  },
};
