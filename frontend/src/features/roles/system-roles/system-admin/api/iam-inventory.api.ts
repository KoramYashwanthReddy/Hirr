import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import { IamInventoryDetails, IamInventorySnapshotSummary } from '../types/iam-inventory.types';

const unwrap = async <T>(response: Response | null): Promise<T> => { if (!response) throw new Error('IAM inventory request failed'); const body = await response.json(); if (!response.ok || body?.success === false) throw new Error(body?.message || 'IAM inventory request failed'); return body.data as T; };
export const iamInventoryApi = {
  current: async (): Promise<IamInventoryDetails> => unwrap(await adminFetch('/api/v1/support/iam-inventory/current', await ensureAdminAuthHeaders())),
  snapshots: async (): Promise<IamInventorySnapshotSummary[]> => unwrap(await adminFetch('/api/v1/support/iam-inventory/snapshots', await ensureAdminAuthHeaders())),
};
