import {
  LoginCredentials,
  LoginResponseData,
  AuthApiResponse,
  TwoFactorVerifyPayload,
  SsoProviderId,
  UserSession,
  InvitationValidationData,
} from '../types/auth.types';

const JSON_HEADERS = {
  'Content-Type': 'application/json',
  Accept: 'application/json',
};

export const authApi = {
  async login(credentials: LoginCredentials): Promise<AuthApiResponse<LoginResponseData>> {
    const res = await fetch('/api/auth/login', { method: 'POST', headers: JSON_HEADERS, body: JSON.stringify(credentials) });
    const data: AuthApiResponse<LoginResponseData> = await res.json().catch(() => ({ success: false, message: 'Failed to parse response.' }));
    if (!res.ok && !data.message) data.message = `HTTP ${res.status}: Login failed.`;
    if (data.success && data.data && !data.data.requiresTwoFactor) authApi.saveSession(data.data);
    return data;
  },

  async verifyTwoFactor(payload: TwoFactorVerifyPayload): Promise<AuthApiResponse<LoginResponseData>> {
    const res = await fetch('/api/auth/2fa/verify', { method: 'POST', headers: JSON_HEADERS, body: JSON.stringify(payload) });
    const data: AuthApiResponse<LoginResponseData> = await res.json().catch(() => ({ success: false, message: 'Verification failed.' }));
    if (data.success && data.data) authApi.saveSession(data.data);
    return data;
  },

  async resendTwoFactor(tempToken: string): Promise<AuthApiResponse<void>> {
    const res = await fetch('/api/auth/2fa/resend', { method: 'POST', headers: JSON_HEADERS, body: JSON.stringify({ tempToken }) });
    return res.json().catch(() => ({ success: false, message: 'Failed to resend code.' }));
  },

  async startOAuth(provider: SsoProviderId): Promise<{ authUrl?: string }> {
    const res = await fetch(`/api/auth/oauth/${provider}/url`, { method: 'GET', headers: JSON_HEADERS });
    const data = (await res.json().catch(() => ({}))) as { authUrl?: string; data?: { authUrl?: string } };
    return { authUrl: data.authUrl || data.data?.authUrl };
  },

  async handleOAuthCallback(provider: string, code: string, state?: string | null): Promise<AuthApiResponse<LoginResponseData>> {
    const q = `?code=${encodeURIComponent(code)}${state ? `&state=${encodeURIComponent(state)}` : ''}`;
    const res = await fetch(`/api/auth/oauth/${encodeURIComponent(provider)}/callback${q}`, { method: 'POST', headers: JSON_HEADERS });
    const data: AuthApiResponse<LoginResponseData> = await res.json().catch(() => ({ success: false, message: 'OAuth failed.' }));
    if (data.success && data.data && !data.data.requiresTwoFactor) authApi.saveSession(data.data);
    return data;
  },

  async getDeviceInfo(): Promise<AuthApiResponse<{ deviceId?: string; userAgent?: string; ipAddress?: string; location?: string; isCurrentlyTrusted?: boolean }>> {
    const token = authApi.getStoredToken();
    const res = await fetch('/api/auth/device-info', { method: 'GET', headers: { ...JSON_HEADERS, ...(token ? { Authorization: `Bearer ${token}` } : {}) } });
    return res.json().catch(() => ({ success: false }));
  },

  async updateDeviceTrust(rememberDevice: boolean): Promise<AuthApiResponse<void>> {
    const token = authApi.getStoredToken();
    const res = await fetch('/api/auth/device-trust', { method: 'POST', headers: { ...JSON_HEADERS, ...(token ? { Authorization: `Bearer ${token}` } : {}) }, body: JSON.stringify({ rememberDevice }) });
    return res.json().catch(() => ({ success: false }));
  },

  async validateInvitation(token: string): Promise<AuthApiResponse<InvitationValidationData>> {
    const res = await fetch(`/api/invitations/${encodeURIComponent(token)}/validate`, { method: 'GET', headers: JSON_HEADERS });
    return res.json().catch(() => ({ success: false, message: 'Invalid invitation token.' }));
  },

  async checkCompanyOwnerApproval(): Promise<boolean> {
    const token = authApi.getStoredToken();
    if (!token) return false;
    try {
      const res = await fetch('/api/company-verification/status', {
        headers: { ...JSON_HEADERS, Authorization: `Bearer ${token}` },
      });
      if (res.ok) {
        const body = await res.json();
        const d = body.data || body;
        const status = (d.status || d.verificationStatus || '').toUpperCase();
        if (status) localStorage.setItem('hyrr_company_status', status);
        if (d.companyName) localStorage.setItem('hyrr_company_name', d.companyName);
        if (d.caseNumber || d.caseId) localStorage.setItem('hyrr_case_id', d.caseNumber || d.caseId);
        return status === 'APPROVED' || status === 'VERIFIED';
      }
    } catch {
      // Non-blocking fallback
    }
    return false;
  },

  async getCurrentUser(): Promise<AuthApiResponse<UserSession>> {
    const token = authApi.getStoredToken();
    const res = await fetch('/api/auth/me', { method: 'GET', headers: { ...JSON_HEADERS, ...(token ? { Authorization: `Bearer ${token}` } : {}) } });
    return res.json().catch(() => ({ success: false }));
  },

  saveSession(sessionData: LoginResponseData): void {
    const { accessToken, refreshToken, user } = sessionData;
    if (accessToken) { localStorage.setItem('hyrr_access_token', accessToken); localStorage.setItem('token', accessToken); }
    if (refreshToken) localStorage.setItem('hyrr_refresh_token', refreshToken);
    if (user) { localStorage.setItem('hyrr_user_data', JSON.stringify(user)); localStorage.setItem('user', JSON.stringify(user)); }
  },

  clearSession(): void {
    ['hyrr_access_token', 'token', 'hyrr_refresh_token', 'hyrr_user_data', 'user'].forEach((k) => localStorage.removeItem(k));
    sessionStorage.removeItem('hyrr_2fa_temp_token');
    sessionStorage.removeItem('hyrr_2fa_email');
  },

  getStoredToken(): string | null {
    return localStorage.getItem('hyrr_access_token') || localStorage.getItem('token');
  },

  getStoredUser(): UserSession | null {
    try {
      const data = localStorage.getItem('hyrr_user_data') || localStorage.getItem('user');
      return data ? (JSON.parse(data) as UserSession) : null;
    } catch {
      return null;
    }
  },
};
