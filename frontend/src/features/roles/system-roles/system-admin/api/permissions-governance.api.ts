import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import type {
  BundleOrTemplate,
  PermissionCompatibilityEntry,
  PermissionCompatibilityReadiness,
  PermissionConstraintInventory,
  PermissionConstraintReadiness,
  PermissionDefinition,
  PermissionLifecycleEntry,
  PermissionLifecycleReadiness,
  PermissionRegistryPolicy,
  PermissionRegistryReadiness,
  RoleConfiguration,
  RolePermissionOverview,
} from '../types/permissions-governance.types';

export class IamGovernanceApiError extends Error {
  constructor(message: string, public readonly status: number, public readonly code?: string) {
    super(message);
    this.name = 'IamGovernanceApiError';
  }
}

async function unwrap<T>(response: Response | null): Promise<T> {
  if (!response) {
    throw new IamGovernanceApiError('Network error communicating with IAM governance API', 0, 'NETWORK_ERROR');
  }
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new IamGovernanceApiError(
      body?.message || `IAM governance request failed (${response.status})`,
      response.status,
      body?.code,
    );
  }
  return (body?.data ?? body) as T;
}

export async function fetchIamJson<T>(
  url: string,
  init: RequestInit = {},
  tenantId?: string | number | null,
): Promise<T> {
  const baseHeaders = await ensureAdminAuthHeaders();
  const correlationId = globalThis.crypto?.randomUUID?.() ?? `corr-${Date.now()}`;
  const headers: Record<string, string> = {
    ...baseHeaders,
    'Content-Type': 'application/json',
    'X-Correlation-ID': correlationId,
    ...(tenantId !== undefined && tenantId !== null && String(tenantId).trim() !== ''
      ? { 'X-Company-ID': String(tenantId).trim() }
      : {}),
  };
  const response = await adminFetch(url, headers, init);
  return unwrap<T>(response);
}

export const permissionsGovernanceApi = {
  registryPolicy: (signal?: AbortSignal) =>
    fetchIamJson<PermissionRegistryPolicy>('/api/v1/support/permission-registry/policy', { signal }),
  registryDefinitions: (q?: string, signal?: AbortSignal) => {
    const query = q?.trim() ? `?q=${encodeURIComponent(q.trim())}` : '';
    return fetchIamJson<PermissionDefinition[]>(`/api/v1/support/permission-registry/definitions${query}`, { signal });
  },
  registryReadiness: (signal?: AbortSignal) =>
    fetchIamJson<PermissionRegistryReadiness>('/api/v1/support/permission-registry/readiness', { signal }),

  lifecycleInventory: (signal?: AbortSignal) =>
    fetchIamJson<PermissionLifecycleEntry[]>('/api/v1/support/permission-lifecycle/inventory', { signal }),
  lifecycleReadiness: (signal?: AbortSignal) =>
    fetchIamJson<PermissionLifecycleReadiness>('/api/v1/support/permission-lifecycle/readiness', { signal }),

  constraintInventory: (signal?: AbortSignal) =>
    fetchIamJson<PermissionConstraintInventory>('/api/v1/support/permission-constraints/inventory', { signal }),
  constraintReadiness: (signal?: AbortSignal) =>
    fetchIamJson<PermissionConstraintReadiness>('/api/v1/support/permission-constraints/readiness', { signal }),

  compatibilityCatalogs: (q?: string, signal?: AbortSignal) => {
    const query = q?.trim() ? `?q=${encodeURIComponent(q.trim())}` : '';
    return fetchIamJson<PermissionCompatibilityEntry[]>(`/api/v1/support/permission-compatibility/catalogs${query}`, { signal });
  },
  compatibilityReadiness: (signal?: AbortSignal) =>
    fetchIamJson<PermissionCompatibilityReadiness>('/api/v1/support/permission-compatibility/readiness', { signal }),

  rolePermissionOverview: (signal?: AbortSignal) =>
    fetchIamJson<RolePermissionOverview>('/api/v1/support/role-permission-governance/overview', { signal }),
  roleConfigurations: (signal?: AbortSignal) =>
    fetchIamJson<RoleConfiguration[]>('/api/v1/support/role-permission-governance/roles', { signal }),
  permissionBundles: (signal?: AbortSignal) =>
    fetchIamJson<BundleOrTemplate[]>('/api/v1/support/role-permission-governance/bundles', { signal }),
  permissionTemplates: (signal?: AbortSignal) =>
    fetchIamJson<BundleOrTemplate[]>('/api/v1/support/role-permission-governance/templates', { signal }),
};
