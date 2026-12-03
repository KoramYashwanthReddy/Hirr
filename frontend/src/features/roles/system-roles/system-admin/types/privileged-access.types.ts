export type PamScopeType = 'PLATFORM' | 'COMPANY' | 'RESOURCE';
export type PamTargetType = 'ROLE' | 'PERMISSION';
export type AllowedMode = 'JIT_ELEVATION' | 'BREAK_GLASS' | 'BOTH';
export type EligibilityStatus = 'ACTIVE' | 'SUSPENDED' | 'REVOKED' | 'EXPIRED';
export type AccessMode = 'JIT_ELEVATION' | 'BREAK_GLASS';
export type PamSessionStatus =
  | 'PENDING_APPROVAL'
  | 'APPROVED_AWAITING_STEP_UP'
  | 'ACTIVATION_BLOCKED'
  | 'ACTIVE'
  | 'EXPIRED'
  | 'REVOKED'
  | 'REJECTED'
  | 'CANCELLED';
export type ReviewStatus =
  | 'NOT_REQUIRED'
  | 'PENDING_REVIEW'
  | 'UNDER_INVESTIGATION'
  | 'REVIEWED_APPROVED'
  | 'REVIEWED_FLAGGED';

export interface PamEligibility {
  id: number;
  principalId: number;
  tenantId: number | null;
  scopeType: PamScopeType;
  resourceType: string | null;
  resourceId: string | null;
  targetType: PamTargetType;
  canonicalIdentifier: string;
  allowedMode: AllowedMode;
  maxDurationMinutes: number;
  requiresStepUp: boolean;
  requiredApprovers: number;
  requiresSecurityGovernance: boolean;
  status: EligibilityStatus;
  validFrom: string;
  validUntil: string | null;
  grantedBy: number;
  approvalReference: string;
  justification: string;
  version: number;
  createdAt: string;
}

export interface PamApproval {
  id: number;
  sessionId: number;
  approverId: number;
  approverRole: string;
  securityGovernance: boolean;
  decision: 'APPROVE' | 'REJECT';
  justification: string;
  decidedAt: string;
}

export interface PamSession {
  id: number;
  eligibilityId: number;
  principalId: number;
  requesterId: number;
  issuerId: number | null;
  tenantId: number | null;
  scopeType: PamScopeType;
  resourceType: string | null;
  resourceId: string | null;
  targetType: PamTargetType;
  canonicalIdentifier: string;
  accessMode: AccessMode;
  status: PamSessionStatus;
  requestedDurationMinutes: number;
  effectiveFrom: string | null;
  expiresAt: string | null;
  remainingSeconds: number;
  justification: string;
  incidentReference: string | null;
  intentDigest: string;
  requiredApprovals: number;
  receivedApprovals: number;
  securityGovernanceApproved: boolean;
  stepUpVerifiedAt: string | null;
  activatedAt: string | null;
  revokedAt: string | null;
  revokedBy: number | null;
  revocationReason: string | null;
  expiredAt: string | null;
  reviewStatus: ReviewStatus;
  reviewedBy: number | null;
  reviewedAt: string | null;
  reviewFindings: string | null;
  securityRevision: number;
  version: number;
  createdAt: string;
  approvals: PamApproval[];
}

export interface PamHistoryEntry {
  id: number;
  sessionId: number | null;
  eligibilityId: number | null;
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

export interface PamDecision {
  sessionId: number;
  allowed: boolean;
  reasonCode: string;
  detail: string;
  evaluatedAtUtc: string;
  effectiveFromUtc: string | null;
  expiresAtUtc: string | null;
  securityRevision: number;
  blockers: string[];
}

export interface PamDashboard {
  activeEligibilitiesCount: number;
  pendingApprovalCount: number;
  awaitingStepUpCount: number;
  activeSessionsCount: number;
  activationBlockedCount: number;
  breakGlassActiveCount: number;
  pendingEmergencyReviewsCount: number;
  revokedCount: number;
  expiredCount: number;
  delegationEnabled: boolean;
  delegationBlockers: string[];
}

export interface PamPage<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CreateEligibilityPayload {
  principalId: number;
  scopeType: PamScopeType;
  tenantId?: number;
  resourceType?: string;
  resourceId?: string;
  targetType: PamTargetType;
  canonicalIdentifier: string;
  allowedMode: AllowedMode;
  maxDurationMinutes: number;
  requiresStepUp: boolean;
  requiredApprovers: number;
  requiresSecurityGovernance: boolean;
  validFrom: string;
  validUntil?: string;
  approvalReference: string;
  justification: string;
}

export interface CreatePamSessionPayload {
  eligibilityId: number;
  accessMode: AccessMode;
  requestedDurationMinutes: number;
  justification: string;
  incidentReference?: string;
}
