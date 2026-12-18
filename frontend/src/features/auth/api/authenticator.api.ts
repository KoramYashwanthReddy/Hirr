import { AuthApiResponse } from '../types/auth.types';
import { authFetch, getBrowserAccessToken } from '../../../core/auth/session';

const headers = { 'Content-Type': 'application/json', Accept: 'application/json' };
const authorization = (): Record<string, string> => {
  const token = getBrowserAccessToken();
  return token ? { Authorization: `Bearer ${token}` } : {};
};

export const authenticatorApi = {
  async beginTotpEnrollment(password: string, displayName = 'Authenticator app'): Promise<AuthApiResponse<{ credentialRef: string; secret: string; provisioningUri: string }>> {
    const res = await authFetch('/api/auth/2fa/authenticators/totp/enroll', { method: 'POST',
      headers: { ...headers, ...authorization() }, body: JSON.stringify({ password, displayName }) });
    return res.json();
  },
  async confirmTotpEnrollment(code: string): Promise<AuthApiResponse<void>> {
    const res = await authFetch('/api/auth/2fa/authenticators/totp/verify', { method: 'POST',
      headers: { ...headers, ...authorization() }, body: JSON.stringify({ code }) });
    return res.json();
  },
  async getAuthenticators(): Promise<AuthApiResponse<Array<{ credentialRef: string; factorType: string; displayName: string; status: string }>>> {
    const res = await authFetch('/api/auth/2fa/authenticators', { headers: { ...headers, ...authorization() } });
    return res.json();
  },
  async regenerateRecoveryCodes(password: string): Promise<AuthApiResponse<string[]>> {
    const res = await authFetch('/api/auth/2fa/recovery-codes', { method: 'POST',
      headers: { ...headers, ...authorization() }, body: JSON.stringify({ password }) });
    return res.json();
  },
};
