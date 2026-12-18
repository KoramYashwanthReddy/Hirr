import {
  LoginCredentials,
  LoginResponseData,
  AuthApiResponse,
  TwoFactorVerifyPayload,
  UserSession,
  InvitationValidationData,
} from '../types/auth.types';
import { authFetch, getBrowserAccessToken, logoutBrowserSession, refreshBrowserSession, setBrowserAccessToken } from '../../../core/auth/session';
import { oauthApi } from './oauth.api';
import { authenticatorApi } from './authenticator.api';

const JSON_HEADERS = {
  'Content-Type': 'application/json',
  Accept: 'application/json',
};

export const authApi = {
  ...oauthApi,
  ...authenticatorApi,
  async login(credentials: LoginCredentials): Promise<AuthApiResponse<LoginResponseData>> {
    const res = await fetch('/api/auth/login', { method: 'POST', headers: JSON_HEADERS, body: JSON.stringify(credentials), credentials: 'same-origin' });
    const data: AuthApiResponse<LoginResponseData> = await res.json().catch(() => ({ success: false, message: 'Failed to parse response.' }));
    if (!res.ok && !data.message) data.message = `HTTP ${res.status}: Login failed.`;
    if (data.success && data.data && !data.data.requiresTwoFactor) authApi.saveSession(data.data);
    return data;
  },

  async verifyTwoFactor(payload: TwoFactorVerifyPayload): Promise<AuthApiResponse<LoginResponseData>> {
    const res = await fetch('/api/auth/2fa/verify', { method: 'POST', headers: JSON_HEADERS, body: JSON.stringify(payload), credentials: 'same-origin' });
    const data: AuthApiResponse<LoginResponseData> = await res.json().catch(() => ({ success: false, message: 'Verification failed.' }));
    if (data.success && data.data) authApi.saveSession(data.data);
    return data;
  },

  async resendTwoFactor(tempToken: string): Promise<AuthApiResponse<void>> {
    const res = await fetch('/api/auth/2fa/resend', { method: 'POST', headers: JSON_HEADERS, body: JSON.stringify({ tempToken }), credentials: 'same-origin' });
    return res.json().catch(() => ({ success: false, message: 'Failed to resend code.' }));
  },

  async verifyRecoveryCode(tempToken: string, recoveryCode: string): Promise<AuthApiResponse<LoginResponseData>> {
    const res = await fetch('/api/auth/2fa/recovery/verify', { method: 'POST', headers: JSON_HEADERS,
      body: JSON.stringify({ tempToken, recoveryCode }), credentials: 'same-origin' });
    const data: AuthApiResponse<LoginResponseData> = await res.json().catch(() => ({ success: false, message: 'Recovery failed.' }));
    if (data.success && data.data) authApi.saveSession(data.data);
    return data;
  },

  async getDeviceInfo(): Promise<AuthApiResponse<{ deviceId?: string; userAgent?: string; ipAddress?: string; location?: string; isCurrentlyTrusted?: boolean }>> {
    const token = authApi.getStoredToken();
    const res = await authFetch('/api/auth/device-info', { method: 'GET', headers: { ...JSON_HEADERS, ...(token ? { Authorization: `Bearer ${token}` } : {}) } });
    return res.json().catch(() => ({ success: false }));
  },
  async updateDeviceTrust(rememberDevice: boolean): Promise<AuthApiResponse<void>> {
    const token = authApi.getStoredToken();
    const res = await authFetch('/api/auth/device-trust/trust', { method: 'POST', headers: { ...JSON_HEADERS, ...(token ? { Authorization: `Bearer ${token}` } : {}) }, body: JSON.stringify({ trustChoice: rememberDevice ? 'TRUST' : 'DONT_TRUST', rememberDays: 30 }) });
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
      const res = await authFetch('/api/company-verification/status', {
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
    const res = await authFetch('/api/auth/me', { method: 'GET', headers: { ...JSON_HEADERS, ...(token ? { Authorization: `Bearer ${token}` } : {}) } });
    return res.json().catch(() => ({ success: false }));
  },

  async refreshSession(): Promise<string | null> {
    return refreshBrowserSession();
  },

  async logout(): Promise<void> {
    return logoutBrowserSession();
  },

  saveSession(sessionData: LoginResponseData): void {
    const { accessToken, user } = sessionData;
    if (accessToken) setBrowserAccessToken(accessToken);
    ['hyrr_refresh_token', 'refresh_token'].forEach((key) => localStorage.removeItem(key));
    if (user) { localStorage.setItem('hyrr_user_data', JSON.stringify(user)); localStorage.setItem('user', JSON.stringify(user)); }
  },

  clearSession(): void {
    setBrowserAccessToken(null);
    ['hyrr_refresh_token', 'refresh_token', 'hyrr_user_data', 'user'].forEach((k) => localStorage.removeItem(k));
    sessionStorage.removeItem('hyrr_2fa_temp_token');
    sessionStorage.removeItem('hyrr_2fa_email');
    sessionStorage.removeItem('hyrr_2fa_method');
  },

  getStoredToken(): string | null {
    return getBrowserAccessToken();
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
