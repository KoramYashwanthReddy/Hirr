export type AccessTier = 'STANDARD' | 'SENSITIVE' | 'JIT_PROTECTED' | 'BREAK_GLASS';
export type TemporalScopeType = 'PLATFORM' | 'COMPANY' | 'RESOURCE' | 'ORGANIZATION';
export type TemporalTargetType = 'ROLE' | 'PERMISSION';
export type TemporalGrantEffect = 'ALLOW' | 'DENY';
export type TemporalRequestKind = 'NEW' | 'RENEWAL' | 'EXTENSION';
export type TemporalStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'ACTIVATION_BLOCKED'
  | 'SCHEDULED'
  | 'ACTIVE'
  | 'EXPIRING_SOON'
  | 'EXPIRED'
  | 'REVOKED'
  | 'CANCELLED'
  | 'REJECTED';

export interface TemporalAccessItem {
  id: number;
  principalId: number;
  requesterId: number;
  tenantId: number | null;
  scopeType: TemporalScopeType;
  resourceType: string | null;
  resourceId: string | null;
  organizationUnit: string | null;
  targetType: TemporalTargetType;
  canonicalIdentifier: string;
  grantEffect: TemporalGrantEffect;
  accessTier: AccessTier;
  requestKind: TemporalRequestKind;
  parentTemporalId: number | null;
  linkedAccessRequestId: number | null;
  linkedRoleAssignmentId: number | null;
  linkedPermissionGrantId: number | null;
  status: TemporalStatus;
  effectiveFrom: string;
  expiresAt: string;
  justification: string;
  approvalReference: string | null;
  approverId: number | null;
  approvedAt: string | null;
  activatedAt: string | null;
  revokedAt: string | null;
  revokedBy: number | null;
  revocationReason: string | null;
  expiredAt: string | null;
  cancelledAt: string | null;
  reminderSentAt: string | null;
  securityRevision: number;
  version: number;
  createdAt: string;
  updatedAt: string;
  currentlyEffective: boolean;
}

export interface TemporalAccessHistoryEntry {
  id: number;
  temporalAccessId: number;
  principalId: number;
  tenantId: number | null;
  eventType: string;
  previousStatus: string | null;
  newStatus: string;
  actorId: number | null;
  actorUsername: string;
  details: string;
  securityRevision: number;
  correlationId: string | null;
  createdAt: string;
}

export interface TemporalDecisionResult {
  temporalAccessId: number;
  allowed: boolean;
  reasonCode: string;
  detail: string;
  evaluatedAtUtc: string;
  effectiveFromUtc: string;
  expiresAtUtc: string;
  securityRevision: number;
  blockers: string[];
}

export interface TemporalAccessDashboard {
  scheduledCount: number;
  activeCount: number;
  expiringSoonCount: number;
  pendingApprovalCount: number;
  expiredCount: number;
  revokedCount: number;
  activationBlockedCount: number;
  delegationEnabled: boolean;
  delegationBlockers: string[];
  expiringSoonItems: TemporalAccessItem[];
}

export interface TemporalPageResponse {
  content: TemporalAccessItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CreateTemporalAccessPayload {
  principalId: number;
  scopeType: TemporalScopeType;
  tenantId?: number;
  resourceType?: string;
  resourceId?: string;
  organizationUnit?: string;
  targetType: TemporalTargetType;
  canonicalIdentifier: string;
  grantEffect: TemporalGrantEffect;
  accessTier: AccessTier;
  effectiveFrom: string;
  expiresAt: string;
  justification: string;
  linkedAccessRequestId?: number;
  idempotencyKey?: string;
  submitImmediately: boolean;
}
