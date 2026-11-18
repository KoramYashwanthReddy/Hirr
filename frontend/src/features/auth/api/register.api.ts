import {
  RegisterPayload,
  InitialProfilePayload,
  AuthApiResponse,
  UserSession,
} from '../types/auth.types';

const JSON_HEADERS = {
  'Content-Type': 'application/json',
  Accept: 'application/json',
};

export const registerApi = {
  async register(payload: RegisterPayload): Promise<AuthApiResponse<UserSession>> {
    const userData: RegisterPayload = { ...payload };

    // Module 16: Preserve referral context during registration handoff
    if (!userData.referralToken && typeof window !== 'undefined') {
      try {
        const refFromUrl = new URLSearchParams(window.location.search).get('ref');
        const refFromSession = window.sessionStorage
          ? window.sessionStorage.getItem('hyrr_ref_token')
          : null;
        if (refFromUrl || refFromSession) {
          userData.referralToken = refFromUrl || refFromSession || undefined;
        }
      } catch {
        // Ignore session storage errors
      }
    }

    const res = await fetch('/api/auth/register', {
      method: 'POST',
      headers: JSON_HEADERS,
      body: JSON.stringify(userData),
    });

    const data: AuthApiResponse<UserSession> = await res.json().catch(() => ({
      success: false,
      message: 'Failed to process registration.',
    }));

    if (!res.ok && !data.message) {
      data.message = `HTTP ${res.status}: Registration request failed.`;
    }

    return data;
  },

  async sendOtp(email: string): Promise<AuthApiResponse<{ generatedCode?: string }>> {
    const res = await fetch('/api/auth/send-otp', {
      method: 'POST',
      headers: JSON_HEADERS,
      body: JSON.stringify({ email }),
    });

    return res.json().catch(() => ({
      success: false,
      message: 'Failed to dispatch verification code.',
    }));
  },

  async verifyOtp(email: string, otpCode: string): Promise<AuthApiResponse<{ verified?: boolean }>> {
    const res = await fetch('/api/auth/verify-otp', {
      method: 'POST',
      headers: JSON_HEADERS,
      body: JSON.stringify({ email, otpCode, otp: otpCode }),
    });

    const data: AuthApiResponse<{ verified?: boolean }> = await res.json().catch(() => ({
      success: false,
      message: 'Failed to verify OTP code.',
    }));

    if (!res.ok) {
      data.success = false;
      if (!data.message) {
        data.message = `HTTP ${res.status}: OTP verification failed.`;
      }
    }

    if (data.data && typeof (data.data as Record<string, unknown>).verified === 'boolean') {
      const isVerified = Boolean((data.data as Record<string, unknown>).verified);
      if (!isVerified) {
        data.success = false;
      }
    }

    return data;
  },

  async saveInitialProfile(payload: InitialProfilePayload): Promise<AuthApiResponse<UserSession>> {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('token');
    const headers: Record<string, string> = { ...JSON_HEADERS };
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }

    const res = await fetch('/api/profile/initial-setup', {
      method: 'PUT',
      headers,
      body: JSON.stringify(payload),
    });

    const data: AuthApiResponse<UserSession> = await res.json().catch(() => ({
      success: false,
      message: 'Failed to save profile setup.',
    }));

    if (!res.ok && !data.message) {
      data.message = `HTTP ${res.status}: Profile setup request failed.`;
    }

    return data;
  },
};
