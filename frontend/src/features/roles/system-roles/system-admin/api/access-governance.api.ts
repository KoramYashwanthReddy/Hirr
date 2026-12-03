import { fetchIamJson } from './permissions-governance.api';
import type {
  AssignmentSource,
  EffectiveDecision,
  EffectiveResolution,
  EvaluationMode,
  GrantEffect,
  PermissionGrant,
  PrincipalAccessResponse,
  RelationshipType,
  RoleAssignment,
  RoleHierarchyDefinition,
  RoleHierarchyResolution,
  ScopeType,
} from '../types/access-governance.types';

export interface CreateHierarchyPayload { tenantId: number; name: string }
export interface AddHierarchyEdgePayload {
  inheritingRole: string;
  inheritedRole: string;
  relationshipType: RelationshipType;
  scope?: string;
}
export interface CreateRoleAssignmentPayload {
  principalId: number;
  canonicalRole: string;
  scopeType: ScopeType;
  tenantId?: number;
  source: AssignmentSource;
  justification: string;
  effectiveFrom?: string;
  expiresAt?: string;
}
export interface CreatePermissionGrantPayload {
  principalId: number;
  canonicalPermission: string;
  scopeType: ScopeType;
  tenantId?: number;
  source: AssignmentSource;
  effect: GrantEffect;
  justification: string;
  effectiveFrom?: string;
  expiresAt?: string;
}
export interface EffectiveEvalPayload {
  requestId: string;
  principalId: number;
  tenantId?: number;
  permission: string;
  scopeType: ScopeType;
  mode: EvaluationMode;
  contractVersion: string;
}

export const accessGovernanceApi = {
  createHierarchy: (payload: CreateHierarchyPayload) =>
    fetchIamJson<RoleHierarchyDefinition>('/api/v1/role-hierarchies', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
  addHierarchyEdge: (definitionId: number, payload: AddHierarchyEdgePayload, tenantId?: number) =>
    fetchIamJson<RoleHierarchyDefinition>(`/api/v1/role-hierarchies/${definitionId}/relationships`, { method: 'POST', body: JSON.stringify(payload) }, tenantId),
  validateHierarchy: (definitionId: number, tenantId?: number) =>
    fetchIamJson<{ valid: boolean; errors: string[] }>(`/api/v1/role-hierarchies/${definitionId}/validate`, { method: 'POST' }, tenantId),
  publishHierarchy: (definitionId: number, tenantId?: number) =>
    fetchIamJson<RoleHierarchyDefinition>(`/api/v1/role-hierarchies/${definitionId}/publish`, { method: 'POST' }, tenantId),
  resolveHierarchy: (tenantId: number, role: string, signal?: AbortSignal) =>
    fetchIamJson<RoleHierarchyResolution>(`/api/v1/role-hierarchies/resolution?tenantId=${tenantId}&role=${encodeURIComponent(role)}`, { signal }, tenantId),

  inspectPrincipal: (principalId: number, tenantId?: number | null, signal?: AbortSignal) =>
    fetchIamJson<PrincipalAccessResponse>(`/api/v1/access-assignments/principals/${principalId}${tenantId ? `?tenantId=${tenantId}` : ''}`, { signal }, tenantId),
  createRoleAssignment: (payload: CreateRoleAssignmentPayload) =>
    fetchIamJson<RoleAssignment>('/api/v1/access-assignments/roles', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
  createPermissionGrant: (payload: CreatePermissionGrantPayload) =>
    fetchIamJson<PermissionGrant>('/api/v1/access-assignments/permissions', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
  suspendRole: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<RoleAssignment>(`/api/v1/access-assignments/roles/${id}/suspend`, { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) }, tenantId),
  revokeRole: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<RoleAssignment>(`/api/v1/access-assignments/roles/${id}/revoke`, { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) }, tenantId),
  suspendPermission: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<PermissionGrant>(`/api/v1/access-assignments/permissions/${id}/suspend`, { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) }, tenantId),
  revokePermission: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<PermissionGrant>(`/api/v1/access-assignments/permissions/${id}/revoke`, { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) }, tenantId),

  resolveEffective: (payload: EffectiveEvalPayload) =>
    fetchIamJson<EffectiveResolution>('/api/v1/effective-permissions/resolve', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
  evaluateEffective: (payload: EffectiveEvalPayload) =>
    fetchIamJson<EffectiveDecision>('/api/v1/effective-permissions/evaluate', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
  shadowEvaluateEffective: (payload: EffectiveEvalPayload) =>
    fetchIamJson<EffectiveDecision>('/api/v1/effective-permissions/shadow-evaluate', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
};
