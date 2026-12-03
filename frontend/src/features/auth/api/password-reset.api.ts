import {
  AuthApiResponse,
  ForgotPasswordResponseData,
  ResetPasswordPayload,
} from '../types/auth.types';
import { authFetch } from '../../../core/auth/session';

const JSON_HEADERS = {
  'Content-Type': 'application/json',
  Accept: 'application/json',
};

export const passwordResetApi = {
  async forgotPassword(email: string): Promise<AuthApiResponse<ForgotPasswordResponseData>> {
    const res = await authFetch('/api/auth/forgot-password', {
      method: 'POST',
      headers: JSON_HEADERS,
      body: JSON.stringify({ email }),
    });

    const data: AuthApiResponse<ForgotPasswordResponseData> = await res.json().catch(() => ({
      success: false,
      message: 'Failed to parse response from server.',
    }));

    if (!res.ok && !data.message) {
      data.message = `HTTP ${res.status}: Failed to send password reset link.`;
    }

    return data;
  },

  async resetPassword(payload: ResetPasswordPayload): Promise<AuthApiResponse<void>> {
    const res = await authFetch('/api/auth/reset-password', {
      method: 'POST',
      headers: JSON_HEADERS,
      body: JSON.stringify(payload),
    });

    const data: AuthApiResponse<void> = await res.json().catch(() => ({
      success: false,
      message: 'Failed to parse response from server.',
    }));

    if (!res.ok && !data.message) {
      data.message = `HTTP ${res.status}: Password reset failed.`;
    }

    return data;
  },
};
