import { UserOnboardingStatus } from '../types/welcome.types';
import { UserSession, AuthApiResponse } from '../../auth/types/auth.types';
import { authFetch, getBrowserAccessToken } from '../../../core/auth/session';

const JSON_HEADERS = {
  'Content-Type': 'application/json',
  Accept: 'application/json',
};

const getAuthHeaders = (): Record<string, string> => {
  const token = getBrowserAccessToken();
  return token ? { Authorization: `Bearer ${token}` } : {};
};

export const welcomeApi = {
  async getStatus(): Promise<AuthApiResponse<UserOnboardingStatus>> {
    const res = await authFetch('/api/users/me/onboarding', {
      method: 'GET',
      headers: { ...JSON_HEADERS, ...getAuthHeaders() },
    });
    return res.json().catch(() => ({ success: false, message: 'Failed to retrieve onboarding status.' }));
  },

  async completeOnboarding(): Promise<AuthApiResponse<UserOnboardingStatus>> {
    const res = await authFetch('/api/users/me/onboarding/complete', {
      method: 'POST',
      headers: { ...JSON_HEADERS, ...getAuthHeaders() },
    });
    return res.json().catch(() => ({ success: false, message: 'Failed to complete onboarding.' }));
  },

  async getCurrentUser(): Promise<AuthApiResponse<UserSession>> {
    const res = await authFetch('/api/auth/me', {
      method: 'GET',
      headers: { ...JSON_HEADERS, ...getAuthHeaders() },
    });
    return res.json().catch(() => ({ success: false }));
  },
};
