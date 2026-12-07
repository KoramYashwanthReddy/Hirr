import {
  AcceptInvitationPayload,
  AcceptInvitationResponse,
  AuthApiResponse,
  InvitationValidationData,
} from '../types/auth.types';
import { getBrowserAccessToken, setBrowserAccessToken } from '../../../core/auth/session';

const JSON_HEADERS: Record<string, string> = {
  'Content-Type': 'application/json',
  Accept: 'application/json',
};

function createCorrelationId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `inv-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

async function parseJsonSafe<T>(res: Response, fallbackMessage: string): Promise<AuthApiResponse<T>> {
  const body = (await res.json().catch(() => null)) as AuthApiResponse<T> | null;
  if (body && typeof body === 'object') {
    if (!res.ok && body.success !== false) {
      return { ...body, success: false, message: body.message || fallbackMessage };
    }
    return body;
  }
  return {
    success: res.ok,
    message: res.ok ? 'Request completed.' : fallbackMessage,
  };
}

export const invitationApi = {
  async validateInvitation(token: string): Promise<AuthApiResponse<InvitationValidationData>> {
    const res = await fetch(`/api/invitations/${encodeURIComponent(token)}/validate`, {
      method: 'GET',
      headers: {
        ...JSON_HEADERS,
        'X-Correlation-ID': createCorrelationId(),
      },
      credentials: 'same-origin',
    });
    return parseJsonSafe<InvitationValidationData>(res, 'Unable to validate invitation token.');
  },

  async acceptInvitation(
    token: string,
    payload?: AcceptInvitationPayload,
  ): Promise<AuthApiResponse<AcceptInvitationResponse>> {
    const accessToken = getBrowserAccessToken();
    const headers: Record<string, string> = {
      ...JSON_HEADERS,
      'X-Correlation-ID': createCorrelationId(),
      ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
    };

    const res = await fetch(`/api/company/invitations/accept?token=${encodeURIComponent(token)}`, {
      method: 'POST',
      headers,
      credentials: 'same-origin',
      body: JSON.stringify(payload || {}),
    });

    return parseJsonSafe<AcceptInvitationResponse>(res, 'Unable to accept invitation.');
  },

  saveAcceptedSession(data: AcceptInvitationResponse): void {
    if (data.token) {
      setBrowserAccessToken(data.token);
    }
    if (data.companyId !== undefined && data.companyId !== null) {
      localStorage.setItem('hyrr_active_company_id', String(data.companyId));
    }
    if (data.companyName) {
      localStorage.setItem('hyrr_company_name', data.companyName);
    }
    if (data.user && data.role) {
      localStorage.setItem(
        'hyrr_user_data',
        JSON.stringify({
          email: data.user,
          role: data.role,
          companyId: data.companyId,
        }),
      );
    }
  },
};
