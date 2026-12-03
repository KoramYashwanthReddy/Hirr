import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import { VerificationRun, VerificationSummary } from '../types/verification-foundation.types';

const unwrap = async <T>(response: Response | null): Promise<T> => { if (!response) throw new Error('Verification foundation request failed'); const body = await response.json(); if (!response.ok || body?.success === false) throw new Error(body?.message || 'Verification foundation request failed'); return body.data as T; };
export const verificationFoundationApi = {
  summary: async (): Promise<VerificationSummary> => unwrap(await adminFetch('/api/v1/support/verification-foundation/summary', await ensureAdminAuthHeaders())),
  history: async (): Promise<VerificationRun[]> => unwrap(await adminFetch('/api/v1/support/verification-foundation/history', await ensureAdminAuthHeaders())),
  assess: async (): Promise<VerificationRun> => unwrap(await adminFetch('/api/v1/support/verification-foundation/assess', await ensureAdminAuthHeaders(), { method: 'POST', body: JSON.stringify({ requestedReason: 'administrative verification foundation assessment' }) })),
};
