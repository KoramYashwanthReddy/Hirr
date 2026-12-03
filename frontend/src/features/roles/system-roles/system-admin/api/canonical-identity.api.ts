import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import { CanonicalPrincipal, IdentityAuthorityStatus } from '../types/canonical-identity.types';

const unwrap = async <T>(response: Response | null): Promise<T> => { if (!response) throw new Error('Canonical identity request failed'); const body = await response.json(); if (!response.ok || body?.success === false) throw new Error(body?.message || 'Canonical identity request failed'); return body.data as T; };
export const canonicalIdentityApi = { me: async (): Promise<CanonicalPrincipal> => unwrap(await adminFetch('/api/v1/identity/canonical/me', await ensureAdminAuthHeaders())), authorityStatus: async (): Promise<IdentityAuthorityStatus> => unwrap(await adminFetch('/api/v1/identity/canonical/authority-status', await ensureAdminAuthHeaders())) };
