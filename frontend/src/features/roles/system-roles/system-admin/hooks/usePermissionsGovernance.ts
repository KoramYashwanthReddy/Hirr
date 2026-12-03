import { useCallback, useEffect, useRef, useState } from 'react';
import { IamGovernanceApiError, permissionsGovernanceApi } from '../api/permissions-governance.api';
import type {
  BundleOrTemplate, PermissionCompatibilityEntry, PermissionCompatibilityReadiness,
  PermissionConstraintInventory, PermissionConstraintReadiness, PermissionDefinition,
  PermissionLifecycleEntry, PermissionLifecycleReadiness, PermissionRegistryPolicy,
  PermissionRegistryReadiness, RoleConfiguration, RolePermissionOverview,
} from '../types/permissions-governance.types';

interface GovernanceSnapshot {
  policy: PermissionRegistryPolicy;
  definitions: PermissionDefinition[];
  registryReadiness: PermissionRegistryReadiness;
  lifecycle: PermissionLifecycleEntry[];
  lifecycleReadiness: PermissionLifecycleReadiness;
  constraints: PermissionConstraintInventory;
  constraintReadiness: PermissionConstraintReadiness;
  compatibility: PermissionCompatibilityEntry[];
  compatibilityReadiness: PermissionCompatibilityReadiness;
  rpOverview: RolePermissionOverview;
  roleConfigs: RoleConfiguration[];
  bundles: BundleOrTemplate[];
  templates: BundleOrTemplate[];
}

async function fetchSnapshot(search: string, signal: AbortSignal): Promise<GovernanceSnapshot> {
  const [
    policy, definitions, registryReadiness, lifecycle, lifecycleReadiness,
    constraints, constraintReadiness, compatibility, compatibilityReadiness,
    rpOverview, roleConfigs, bundles, templates,
  ] = await Promise.all([
    permissionsGovernanceApi.registryPolicy(signal),
    permissionsGovernanceApi.registryDefinitions(search, signal),
    permissionsGovernanceApi.registryReadiness(signal),
    permissionsGovernanceApi.lifecycleInventory(signal),
    permissionsGovernanceApi.lifecycleReadiness(signal),
    permissionsGovernanceApi.constraintInventory(signal),
    permissionsGovernanceApi.constraintReadiness(signal),
    permissionsGovernanceApi.compatibilityCatalogs(search, signal),
    permissionsGovernanceApi.compatibilityReadiness(signal),
    permissionsGovernanceApi.rolePermissionOverview(signal),
    permissionsGovernanceApi.roleConfigurations(signal),
    permissionsGovernanceApi.permissionBundles(signal),
    permissionsGovernanceApi.permissionTemplates(signal),
  ]);
  return {
    policy, definitions, registryReadiness, lifecycle, lifecycleReadiness,
    constraints, constraintReadiness, compatibility, compatibilityReadiness,
    rpOverview, roleConfigs, bundles, templates,
  };
}

export function usePermissionsGovernance(initialQuery = '') {
  const [query, setQuery] = useState(initialQuery);
  const [data, setData] = useState<GovernanceSnapshot | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [permissionDenied, setPermissionDenied] = useState(false);
  const abortRef = useRef<AbortController | null>(null);

  const load = useCallback(async (search = query) => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    setLoading(true);
    setError(null);
    setPermissionDenied(false);
    try {
      const next = await fetchSnapshot(search, controller.signal);
      if (!controller.signal.aborted) setData(next);
    } catch (err) {
      if ((err as Error)?.name === 'AbortError') return;
      if (err instanceof IamGovernanceApiError && err.status === 403) setPermissionDenied(true);
      setError(err instanceof Error ? err.message : 'Unable to load permissions governance data');
    } finally {
      if (!controller.signal.aborted) setLoading(false);
    }
  }, [query]);

  useEffect(() => {
    void load(query);
    return () => abortRef.current?.abort();
  }, [load, query]);

  return { query, setQuery, data, loading, error, permissionDenied, refresh: () => load(query) };
}
