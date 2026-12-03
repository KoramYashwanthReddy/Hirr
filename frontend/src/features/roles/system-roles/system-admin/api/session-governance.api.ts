import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import { SessionImplementation, SessionPolicy, SessionReadiness } from '../types/session-governance.types';
const unwrap = async <T>(response: Response | null): Promise<T> => { if (!response) throw new Error('Session governance request failed'); const body = await response.json(); if (!response.ok || body?.success === false) throw new Error(body?.message || 'Session governance request failed'); return body.data as T; };
export const sessionGovernanceApi = {
  policy: async (): Promise<SessionPolicy> => unwrap(await adminFetch('/api/v1/support/session-governance/policy', await ensureAdminAuthHeaders())),
  implementations: async (): Promise<SessionImplementation[]> => unwrap(await adminFetch('/api/v1/support/session-governance/implementations', await ensureAdminAuthHeaders())),
  readiness: async (): Promise<SessionReadiness> => unwrap(await adminFetch('/api/v1/support/session-governance/readiness', await ensureAdminAuthHeaders())),
};
