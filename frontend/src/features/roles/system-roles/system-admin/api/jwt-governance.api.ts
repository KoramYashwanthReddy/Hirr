import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import { JwtImplementation, JwtPolicy } from '../types/jwt-governance.types';

const unwrap = async <T>(response: Response | null): Promise<T> => { if (!response) throw new Error('JWT governance request failed'); const body = await response.json(); if (!response.ok || body?.success === false) throw new Error(body?.message || 'JWT governance request failed'); return body.data as T; };
export const jwtGovernanceApi = { policy: async (): Promise<JwtPolicy> => unwrap(await adminFetch('/api/v1/support/jwt-governance/policy', await ensureAdminAuthHeaders())), implementations: async (): Promise<JwtImplementation[]> => unwrap(await adminFetch('/api/v1/support/jwt-governance/implementations', await ensureAdminAuthHeaders())) };
