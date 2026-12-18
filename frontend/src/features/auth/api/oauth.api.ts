import { AuthApiResponse, LoginResponseData, OAuthHandoffData, SsoProviderId } from '../types/auth.types';
import { authFetch, getBrowserAccessToken, refreshBrowserSession, setBrowserAccessToken } from '../../../core/auth/session';

const JSON_HEADERS = { 'Content-Type': 'application/json', Accept: 'application/json' };

function saveOAuthSession(session: LoginResponseData): void {
  if (session.accessToken) setBrowserAccessToken(session.accessToken);
  ['hyrr_refresh_token', 'refresh_token'].forEach((key) => localStorage.removeItem(key));
  if (session.user) {
    localStorage.setItem('hyrr_user_data', JSON.stringify(session.user));
    localStorage.setItem('user', JSON.stringify(session.user));
  }
}

export const oauthApi = {
  async startOAuth(provider: SsoProviderId): Promise<{ authUrl?: string }> {
    const res = await fetch(`/api/auth/oauth/${provider}/url`, { method: 'GET', headers: JSON_HEADERS, credentials: 'same-origin' });
    const data = (await res.json().catch(() => ({}))) as { authUrl?: string; data?: { authUrl?: string } };
    return { authUrl: data.authUrl || data.data?.authUrl };
  },
  async startOAuthLink(provider: SsoProviderId): Promise<{ authUrl?: string }> {
    sessionStorage.setItem('hyrr_oauth_link_mode', 'true');
    const token = getBrowserAccessToken() || await refreshBrowserSession();
    if (!token) { sessionStorage.removeItem('hyrr_oauth_link_mode'); return {}; }
    const res = await authFetch(`/api/auth/oauth/${provider}/url?intent=LINK`, {
      method: 'GET', headers: { ...JSON_HEADERS, Authorization: `Bearer ${token}` }, credentials: 'same-origin',
    });
    const data = (await res.json().catch(() => ({}))) as { authUrl?: string; data?: { authUrl?: string } };
    return { authUrl: data.authUrl || data.data?.authUrl };
  },
  async consumeOAuthHandoff(provider: string): Promise<AuthApiResponse<OAuthHandoffData>> {
    const res = await fetch(`/api/auth/oauth/${encodeURIComponent(provider)}/handoff`, {
      method: 'POST', headers: JSON_HEADERS, credentials: 'same-origin', body: JSON.stringify({}),
    });
    const data: AuthApiResponse<OAuthHandoffData> = await res.json().catch(() => ({ success: false, message: 'OAuth handoff failed.' }));
    if (data.success && data.data?.authentication && !data.data.authentication.requiresTwoFactor) saveOAuthSession(data.data.authentication);
    return data;
  },
  async handleOAuthCallback(provider: string, code: string, state?: string | null): Promise<AuthApiResponse<LoginResponseData>> {
    const q = `?code=${encodeURIComponent(code)}${state ? `&state=${encodeURIComponent(state)}` : ''}`;
    const res = await fetch(`/api/auth/oauth/${encodeURIComponent(provider)}/callback${q}`, { method: 'POST', headers: JSON_HEADERS, credentials: 'same-origin' });
    const data: AuthApiResponse<LoginResponseData> = await res.json().catch(() => ({ success: false, message: 'OAuth failed.' }));
    if (data.success && data.data && !data.data.requiresTwoFactor) saveOAuthSession(data.data);
    return data;
  },
  async linkOAuthProvider(provider: string, code: string, state?: string | null): Promise<AuthApiResponse<void>> {
    const token = getBrowserAccessToken() || await refreshBrowserSession();
    if (!token) return { success: false, message: 'Please sign in with your existing method first to link this provider.' };
    const q = `?code=${encodeURIComponent(code)}${state ? `&state=${encodeURIComponent(state)}` : ''}`;
    const res = await authFetch(`/api/auth/oauth/${encodeURIComponent(provider)}/link${q}`, {
      method: 'POST', headers: { ...JSON_HEADERS, Authorization: `Bearer ${token}` }, credentials: 'same-origin',
    });
    return res.json().catch(() => ({ success: res.ok, message: res.ok ? 'Linked successfully.' : 'Failed to link OAuth provider.' }));
  },
};
