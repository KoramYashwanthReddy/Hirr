export type CampaignType = 'PERIODIC' | 'IDENTITY' | 'ROLE' | 'PERMISSION' | 'PRIVILEGED_ACCESS' | 'ORGANIZATIONAL';
export type CertScopeType = 'PLATFORM' | 'COMPANY' | 'DEPARTMENT' | 'WORKSPACE';
export type CampaignStatus =
  | 'DRAFT'
  | 'SCHEDULED'
  | 'ACTIVE'
  | 'OVERDUE'
  | 'COMPLETED_PENDING_REMEDIATION'
  | 'COMPLETED'
  | 'CANCELLED';
export type OverduePolicy = 'ESCALATE' | 'REVOKE_FAIL_CLOSED' | 'BLOCK_RETENTION';
export type CertItemType = 'ROLE_ASSIGNMENT' | 'DIRECT_PERMISSION' | 'INHERITED_PERMISSION' | 'TEMPORAL_ACCESS' | 'PRIVILEGED_ACCESS';
export type ReviewDecision = 'UNREVIEWED' | 'RETAIN' | 'REVOKE' | 'ESCALATE';
export type RemediationStatus = 'NONE' | 'PENDING' | 'REMEDIATED' | 'REMEDIATION_BLOCKED' | 'DRIFT_DETECTED';

export interface CertCampaign {
  id: number;
  campaignCode: string;
  title: string;
  campaignType: CampaignType;
  scopeType: CertScopeType;
  tenantId: number | null;
  department: string | null;
  workspace: string | null;
  status: CampaignStatus;
  scheduledStartAt: string;
  dueAt: string;
  completedAt: string | null;
  overduePolicy: OverduePolicy;
  createdBy: number;
  totalItems: number;
  unreviewedItems: number;
  pendingRemediationItems: number;
  securityRevision: number;
  version: number;
  createdAt: string;
}

export interface CertItem {
  id: number;
  campaignId: number;
  principalId: number;
  reviewerId: number;
  escalatedToId: number | null;
  tenantId: number | null;
  itemType: CertItemType;
  sourceRecordId: number | null;
  canonicalIdentifier: string;
  inherited: boolean;
  inheritedFromRole: string | null;
  protectedPermission: boolean;
  privileged: boolean;
  snapshotDigest: string;
  snapshotCapturedAt: string;
  decision: ReviewDecision;
  decisionJustification: string | null;
  decidedBy: number | null;
  decidedAt: string | null;
  remediationStatus: RemediationStatus;
  remediationNotes: string | null;
  remediatedAt: string | null;
  overdueProcessedAt: string | null;
  version: number;
}

export interface CertHistoryEntry {
  id: number;
  campaignId: number;
  itemId: number | null;
  principalId: number | null;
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

export interface CertDashboard {
  activeCampaignsCount: number;
  scheduledCampaignsCount: number;
  overdueCampaignsCount: number;
  completedPendingRemediationCount: number;
  completedCampaignsCount: number;
  unreviewedItemsCount: number;
  pendingRemediationCount: number;
  driftDetectedCount: number;
  delegationEnabled: boolean;
  delegationBlockers: string[];
}

export interface CertPage<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
