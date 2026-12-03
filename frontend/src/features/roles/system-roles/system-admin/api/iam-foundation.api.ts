import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { IamFoundationSummary } from '../types/iam-foundation.types';

const unwrap = async <T>(response: Response | null): Promise<T> => { if (!response?.ok) throw new Error('IAM foundation request failed'); const body = await response.json(); return (body?.data ?? body) as T; };

export const iamFoundationApi = {
  getSummary: async (): Promise<IamFoundationSummary> => unwrap(await adminFetch('/api/v1/support/iam-foundation/summary', await ensureAdminAuthHeaders())),
  verify: async (): Promise<IamFoundationSummary> => unwrap(await adminFetch('/api/v1/support/iam-foundation/verify', await ensureAdminAuthHeaders(), { method: 'POST', body: JSON.stringify({}) })),
};
