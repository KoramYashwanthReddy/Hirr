export interface SecurityPostureSummary {
  securityScore: number;
  postureStatus: 'HARDENED' | 'ACCEPTABLE' | 'DEGRADED';
  totalFindingsCount: number;
  remediatedFindingsCount: number;
  verifiedFindingsCount: number;
  criticalAlertsCount: number;
  highAlertsCount: number;
  mediumAlertsCount: number;
  totalAuditViolationsBlocked: number;
  activeTenancyEnforcement: boolean;
  antiIdorProtection: boolean;
  formulaInjectionNeutralization: boolean;
  auditorZeroMutationGuard: boolean;
  eventsByType?: Record<string, number>;
  evaluatedAt: string;
}

export interface SecurityFinding {
  findingId: string;
  title: string;
  cweCode: string;
  severity: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW' | 'INFO';
  status: 'CONFIRMED' | 'REMEDIATED' | 'VERIFIED' | 'FALSE_POSITIVE';
  affectedComponent: string;
  remediationDetails: string;
  testReference: string;
  detectedAt: string;
  verifiedAt?: string;
  verifiedBy?: string;
}

export interface SecurityAuditEvent {
  eventId: string;
  eventType: string;
  severity: string;
  companyScope: string;
  actorEmail: string;
  targetResource: string;
  actionTaken: string;
  occurredAt: string;
}

export interface IamSecuritySummary {
  status: string;
  totalPolicies: number;
  pendingPrivilegedRequests: number;
  activeStepUpAuthorizations: number;
  blockedEscalationAttempts: number;
  policies?: PrivilegedPolicy[];
  pendingRequests?: PrivilegedAccessRequest[];
}

export interface PrivilegedPolicy {
  policyId: string;
  roleName: string;
  maxSessionHours: number;
  mfaRequired: boolean;
  dualControlRequired: boolean;
  status: string;
}

export interface PrivilegedAccessRequest {
  requestId: string;
  targetUserId: number;
  targetUserEmail: string;
  requestedRole: string;
  purpose: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'EXPIRED' | 'CONSUMED';
  createdAt: string;
  expiresAt: string;
  approverEmail?: string;
}

export interface IncidentSummary {
  totalIncidents: number;
  activeIncidents: number;
  sev1Incidents: number;
  sev2Incidents: number;
  sev3Incidents: number;
  sev4Incidents: number;
  suspectedBreaches: number;
  pendingContainmentActions: number;
  meanTimeToTriageMinutes: number;
  meanTimeToContainMinutes: number;
}

export interface SecurityIncident {
  reference: string;
  title: string;
  severity: 'SEV1' | 'SEV2' | 'SEV3' | 'SEV4';
  status: 'DETECTED' | 'TRIAGED' | 'CONTAINED' | 'REMEDIATED' | 'RESOLVED' | 'CLOSED';
  category: string;
  companyId?: number;
  detectedAt: string;
  summary: string;
  assignedResponder?: string;
}

export interface SecretHealthStatus {
  databaseConfigured: boolean;
  jwtConfigured: boolean;
  mailConfigured: boolean;
  redisConfigured: boolean;
  oauthConfigured: boolean;
  encryptionActive: boolean;
  mandatoryProductionCheckPassed: boolean;
  activeJwtKid?: string;
  activeEncryptionKid?: string;
  activeEnvironment: string;
  warnings?: string[];
}

export interface EncryptionKeyMetadata {
  keyId: string;
  algorithm: string;
  keyStatus: 'ACTIVE' | 'ROTATING' | 'RETIRED' | 'REVOKED';
  purpose: string;
  createdAt: string;
  expiresAt?: string;
  rotationIntervalDays: number;
}

export interface ServiceIdentity {
  serviceCode: string;
  displayName: string;
  companyId?: number;
  status: 'ACTIVE' | 'SUSPENDED' | 'REVOKED';
  keyFingerprint: string;
  lastRotatedAt: string;
}

export interface TenantSecuritySummary {
  status: string;
  enforcementMode: string;
  totalSecurityPolicies: number;
  activeCrossCompanyGrants: number;
  totalSecurityAuditEvents: number;
  blockedViolationAttempts: number;
}

export interface TenantSecurityPolicy {
  policyId: string;
  policyName: string;
  isolationLevel: 'ROW_LEVEL' | 'SCHEMA' | 'DATABASE';
  strictCrossTenantBlocking: boolean;
  status: string;
}

export interface TenantCrossCompanyAuth {
  authId: string;
  sourceCompanyId: number;
  targetCompanyId: number;
  purpose: string;
  status: 'ACTIVE' | 'EXPIRED' | 'REVOKED';
  grantedBy: string;
  expiresAt: string;
}

export interface SupplyChainSummary {
  healthScore: number;
  totalDependencies: number;
  mavenDependencies: number;
  npmDependencies: number;
  totalVulnerabilities: number;
  criticalCount: number;
  highCount: number;
  mediumCount: number;
  lowCount: number;
  pendingTriageCount: number;
  activeExceptionsCount: number;
  sbomComponentsCount: number;
}

export interface VulnerabilityFinding {
  cveId: string;
  componentName: string;
  currentVersion: string;
  fixedVersion?: string;
  severity: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';
  cvssScore: number;
  status: 'OPEN' | 'TRIAGED' | 'EXCEPTION_APPROVED' | 'FIXED';
  discoveredAt: string;
}

export interface AuditSummary {
  totalEvents: number;
  eventsLast24h: number;
  totalEvidenceItems: number;
  activeLegalHolds: number;
  globalLatestHash: string;
  globalCurrentSequence: number;
  globalChainStatus: 'VERIFIED' | 'TAMPER_DETECTED' | 'UNVERIFIED';
}

export interface AuditEventItem {
  eventId: string;
  sequenceNumber: number;
  eventType: string;
  actorEmail: string;
  entityType: string;
  entityId: string;
  currentHash: string;
  previousHash: string;
  recordedAt: string;
}

export interface AuditIntegrityResult {
  status: 'VERIFIED' | 'TAMPER_DETECTED' | 'INCOMPLETE';
  recordsChecked: number;
  mismatchDetails?: string;
  verifiedAt: string;
}

export interface PrivacySummary {
  totalCategories: number;
  totalRetentionPolicies: number;
  activeRetentionPolicies: number;
  totalPrivacyRequests: number;
  pendingPrivacyRequests: number;
  completedPrivacyRequests: number;
  totalDeletionPlans: number;
  privacyHealthScore: number;
}

export interface PrivacyRequest {
  requestId: string;
  subjectIdentifier: string;
  requestType: 'ACCESS' | 'RECTIFICATION' | 'ERASURE' | 'EXPORT';
  status: 'PENDING' | 'IN_PROGRESS' | 'COMPLETED' | 'REJECTED';
  submittedAt: string;
  completedAt?: string;
}
