export type FrameworkCode = 'ISO_27001' | 'SOC_2' | 'GDPR' | 'DPDP_ACT' | 'CUSTOM';
export type ComplianceScopeType = 'PLATFORM' | 'COMPANY';
export type PolicyStatus = 'DRAFT' | 'ACTIVE' | 'SUPERSEDED' | 'RETIRED';
export type ImplementationState = 'CONFIGURED' | 'IMPLEMENTED' | 'VERIFIED' | 'UNVERIFIED';
export type EffectivenessStatus = 'NOT_ASSESSED' | 'EFFECTIVE' | 'PARTIALLY_EFFECTIVE' | 'INEFFECTIVE' | 'GAP_IDENTIFIED';
export type SourceModule =
  | 'IAM_REGISTRY'
  | 'GRANT_BOUNDARY'
  | 'TEMPORAL_M43'
  | 'PAM_M44'
  | 'SOD_M45'
  | 'JML_M46'
  | 'CERTIFICATION_M47'
  | 'ACCESS_RISK_M48'
  | 'MANUAL';
export type EvidenceStatus = 'COLLECTED' | 'MISSING' | 'OUTDATED' | 'INCOMPLETE' | 'FAILED' | 'VALIDATED' | 'REJECTED';

export interface CompliancePolicyItem {
  id: number;
  policyCode: string;
  title: string;
  policyVersion: string;
  scopeType: ComplianceScopeType;
  tenantId: number | null;
  status: PolicyStatus;
  retentionDays: number | null;
  reviewFrequencyDays: number | null;
  ownerId: number;
  approvedBy: number | null;
  approvedAt: string | null;
  version: number;
  createdAt: string;
}

export interface CreateCompliancePolicyPayload {
  policyCode: string;
  title: string;
  policyVersion: string;
  scopeType: ComplianceScopeType;
  tenantId?: number;
  retentionDays?: number;
  reviewFrequencyDays?: number;
}

export interface ComplianceControlItem {
  id: number;
  controlCode: string;
  frameworkCode: FrameworkCode;
  frameworkVersion: string;
  requirementRef: string;
  title: string;
  description: string;
  controlDomain: string;
  scopeType: ComplianceScopeType;
  tenantId: number | null;
  policyId: number | null;
  ownerId: number;
  implementationState: ImplementationState;
  effectivenessStatus: EffectivenessStatus;
  reviewDueAt: string | null;
  lastAssessedAt: string | null;
  version: number;
  createdAt: string;
}

export interface CreateComplianceControlPayload {
  controlCode: string;
  frameworkCode: FrameworkCode;
  frameworkVersion: string;
  requirementRef: string;
  title: string;
  description: string;
  controlDomain: string;
  scopeType: ComplianceScopeType;
  tenantId?: number;
  policyId?: number;
  ownerId: number;
}

export interface ComplianceEvidenceItem {
  id: number;
  evidenceCode: string;
  controlId: number;
  tenantId: number | null;
  collectionMode: string;
  sourceModule: SourceModule;
  provenanceRef: string;
  payloadJson: string;
  sha256Digest: string;
  evidenceStatus: EvidenceStatus;
  submittedBy: number | null;
  validatedBy: number | null;
  validatedAt: string | null;
  collectedAt: string;
  expiresAt: string | null;
  legalHold: boolean;
  legalHoldReason: string | null;
  retentionUntil: string | null;
  maskedFieldsNote: string | null;
  version: number;
}

export interface ComplianceHistoryItem {
  id: number;
  eventType: string;
  previousStatus: string | null;
  newStatus: string;
  actorUsername: string;
  details: string;
  createdAt: string;
}

export interface ComplianceDashboardData {
  configuredControlsCount: number;
  implementedControlsCount: number;
  verifiedControlsCount: number;
  unverifiedControlsCount: number;
  effectiveControlsCount: number;
  gapControlsCount: number;
  missingOrOutdatedEvidenceCount: number;
  validatedEvidenceCount: number;
  legalHoldEvidenceCount: number;
  delegationEnabled: boolean;
  redisEnabled: boolean;
  unresolvedRecoveryBlockers: string[];
}

export interface PagedComplianceResult<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
