import { useCallback, useState } from 'react';
import { accessGovernanceApi, type AddHierarchyEdgePayload, type CreateHierarchyPayload } from '../api/access-governance.api';
import type { RoleHierarchyDefinition, RoleHierarchyResolution } from '../types/access-governance.types';

type ActionRunner = <T>(label: string, fn: () => Promise<T>) => Promise<T | null>;

export function useRoleHierarchyActions(runAction: ActionRunner) {
  const [hierarchyDef, setHierarchyDef] = useState<RoleHierarchyDefinition | null>(null);
  const [hierarchyValidation, setHierarchyValidation] = useState<{ valid: boolean; errors: string[] } | null>(null);
  const [hierarchyResolution, setHierarchyResolution] = useState<RoleHierarchyResolution | null>(null);

  const resolveHierarchy = useCallback(async (tenantId: number, role: string) => {
    const res = await runAction(`Resolved hierarchy for ${role}`, () =>
      accessGovernanceApi.resolveHierarchy(tenantId, role));
    if (res) setHierarchyResolution(res);
  }, [runAction]);

  const createHierarchy = useCallback(async (payload: CreateHierarchyPayload) => {
    const res = await runAction('Created role hierarchy draft', () => accessGovernanceApi.createHierarchy(payload));
    if (res) setHierarchyDef(res);
  }, [runAction]);

  const addHierarchyEdge = useCallback(async (defId: number, payload: AddHierarchyEdgePayload, tenantId?: number) => {
    const res = await runAction('Added hierarchy relationship', () => accessGovernanceApi.addHierarchyEdge(defId, payload, tenantId));
    if (res) setHierarchyDef(res);
  }, [runAction]);

  const validateHierarchy = useCallback(async (defId: number, tenantId?: number) => {
    const res = await runAction('Validated role hierarchy graph', () => accessGovernanceApi.validateHierarchy(defId, tenantId));
    if (res) setHierarchyValidation(res);
  }, [runAction]);

  const publishHierarchy = useCallback(async (defId: number, tenantId?: number) => {
    const res = await runAction('Published role hierarchy', () => accessGovernanceApi.publishHierarchy(defId, tenantId));
    if (res) setHierarchyDef(res);
  }, [runAction]);

  return {
    hierarchyDef, hierarchyValidation, hierarchyResolution,
    resolveHierarchy, createHierarchy, addHierarchyEdge, validateHierarchy, publishHierarchy,
  };
}
