import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import { ContractCatalog, ContractVocabulary } from '../types/iam-contracts.types';

const unwrap = async <T>(response: Response | null): Promise<T> => { if (!response) throw new Error('IAM contract request failed'); const body = await response.json(); if (!response.ok || body?.success === false) throw new Error(body?.message || 'IAM contract request failed'); return body.data as T; };
export const iamContractsApi = {
  catalog: async (): Promise<ContractCatalog> => unwrap(await adminFetch('/api/v1/support/iam-contracts/catalog', await ensureAdminAuthHeaders())),
  vocabulary: async (): Promise<ContractVocabulary> => unwrap(await adminFetch('/api/v1/support/iam-contracts/vocabulary', await ensureAdminAuthHeaders())),
};
