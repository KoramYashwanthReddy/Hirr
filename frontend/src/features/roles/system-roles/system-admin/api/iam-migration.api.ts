import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import type { IamMigrationInventory } from '../types/iam-migration.types';

export async function loadIamMigrationInventory(): Promise<IamMigrationInventory> {
  const response = await adminFetch('/api/v1/iam/migration/inventory', await ensureAdminAuthHeaders());
  if (!response) throw new Error('IAM migration inventory is unreachable.');
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(body?.message || `IAM migration inventory failed (${response.status}).`);
  }
  if (!body?.data) throw new Error('IAM migration inventory response is incomplete.');
  return body.data as IamMigrationInventory;
}
