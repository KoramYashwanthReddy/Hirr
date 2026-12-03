export type JmlCaseType = 'JOINER' | 'MOVER' | 'LEAVER' | 'REHIRE';
export type JmlScopeType = 'PLATFORM' | 'COMPANY';
export type IdentityCategory = 'EMPLOYEE' | 'COMPANY_MEMBER' | 'RECRUITER' | 'SUPPORT_PERSONNEL' | 'ADMINISTRATOR';
export type JmlCaseStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'SCHEDULED'
  | 'PROVISIONING_BLOCKED'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'PARTIAL_FAILURE'
  | 'FAILED'
  | 'VERIFIED'
  | 'REJECTED'
  | 'CANCELLED';

export interface JmlTask {
  id: number;
  taskOrder: number;
  taskType: string;
  targetIdentifier: string;
  status: 'PENDING' | 'BLOCKED' | 'COMPLETED' | 'FAILED' | 'SKIPPED';
  attemptCount: number;
  maxAttempts: number;
  lastError: string | null;
  executedAt: string | null;
}

export interface JmlCase {
  id: number;
  caseType: JmlCaseType;
  principalId: number;
  requesterId: number;
  tenantId: number | null;
  scopeType: JmlScopeType;
  identityCategory: IdentityCategory;
  department: string | null;
  team: string | null;
  workspace: string | null;
  currentRoles: string[];
  proposedRoles: string[];
  currentPermissions: string[];
  proposedPermissions: string[];
  removedRoles: string[];
  removedPermissions: string[];
  status: JmlCaseStatus;
  effectiveAt: string;
  approvedBy: number | null;
  approvedAt: string | null;
  approvalReference: string | null;
  executedAt: string | null;
  verifiedBy: number | null;
  verifiedAt: string | null;
  reassignmentTargetId: number | null;
  justification: string;
  eventSequence: number;
  securityRevision: number;
  version: number;
  createdAt: string;
  tasks: JmlTask[];
}

export interface JmlHistoryEntry {
  id: number;
  caseId: number;
  principalId: number;
  tenantId: number | null;
  eventType: string;
  previousStatus: string | null;
  newStatus: string;
  actorId: number | null;
  actorUsername: string;
  details: string;
  securityRevision: number;
  createdAt: string;
}

export interface JmlDashboard {
  pendingApprovalCount: number;
  scheduledCount: number;
  provisioningBlockedCount: number;
  partialOrFailedCount: number;
  completedCount: number;
  verifiedCount: number;
  joinerCount: number;
  moverCount: number;
  leaverCount: number;
  delegationEnabled: boolean;
  delegationBlockers: string[];
}

export interface JmlPage<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
