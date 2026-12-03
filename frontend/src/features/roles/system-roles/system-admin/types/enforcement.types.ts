export type ReadinessDecision = 'GO' | 'CONDITIONAL_GO' | 'NO_GO';

export type EnforcementMode =
  | 'LEGACY_ONLY'
  | 'LEGACY_WITH_SHADOW'
  | 'DUAL_RESTRICTIVE'
  | 'CANONICAL_PILOT'
  | 'CANONICAL_ENFORCED'
  | 'RESTRICTED'
  | 'DISABLED';

export type DiscrepancyLifecycleState =
  | 'DETECTED'
  | 'TRIAGED'
  | 'UNDER_INVESTIGATION'
  | 'REMEDIATION_REQUIRED'
  | 'REMEDIATED'
  | 'VERIFICATION_PENDING'
  | 'VERIFIED'
  | 'APPROVED_INTENTIONAL_DIFFERENCE'
  | 'REOPENED';

export interface EnforcementOverview {
  registeredAdapters: number;
  compatibleAdapters: number;
  incompatibleAdapters: number;
  discoveredEnforcementPoints: number;
  verifiedEnforcementPoints: number;
  missingEnforcementPoints: number;
  totalConsumers: number;
  acknowledgedConsumers: number;
  staleConsumers: number;
  shadowEvaluations: number;
  decisionComparisons: number;
  comparabilityPct: number;
  unresolvedSecurityDiscrepancies: number;
  module40Readiness: ReadinessDecision;
  phase08Readiness: ReadinessDecision;
  supportedObligations: string[];
  generatedAt: string;
}

export interface DomainAdapter {
  id: string;
  domainId: string;
  owningModule: string;
  owningService: string;
  adapterVersion: string;
  supportedResources: string[];
  supportedActions: string[];
  supportedPermissions: string[];
  requiredContext: string[];
  supportedObligations: string[];
  supportedModes: string[];
  compatibilityStatus: string;
  compatibilityFindings: string[];
  lifecycleState: string;
  verificationStatus: string;
  securityRevision: number;
  registeredBy: string;
  updatedAt: string;
}

export interface EnforcementPoint {
  id: string;
  domainId: string;
  adapterId: string | null;
  layer: string;
  location: string;
  resourceType: string;
  actionName: string;
  canonicalPermission: string;
  requiredObligations: string[];
  obligationCompatible: boolean;
  enforcedVerified: boolean;
  missingEnforcement: boolean;
  verificationEvidence: string | null;
}

export interface PolicyConsumer {
  id: string;
  serviceName: string;
  domainId: string;
  evaluatorVersion: string;
  adapterId: string | null;
  adapterVersion: string;
  expectedReleaseId: string | null;
  acknowledgedReleaseId: string | null;
  acknowledgedSequence: number;
  acknowledgedDigest: string | null;
  policyRevision: number;
  securityRevision: number;
  status: string;
  lastAcknowledgedAt: string | null;
  lastReconciledAt: string | null;
}

export interface EnforcementModeConfig {
  id: string;
  scopeKey: string;
  domainId: string;
  serviceName: string;
  operationName: string;
  resourceType: string;
  companyId: number | null;
  currentMode: EnforcementMode;
  adapterId: string;
  adapterVersion: string;
  releaseId: string | null;
  pilotEligible: boolean;
  pilotCohort: string | null;
  emergencyRestricted: boolean;
  securityRevision: number;
  updatedBy: string;
  updatedAt: string;
  version: number;
}

export interface ModeTransitionPreview {
  scopeKey: string;
  currentMode: EnforcementMode;
  proposedMode: EnforcementMode;
  permitted: boolean;
  blockers: string[];
  unresolvedSecurityBlockers: number;
  activeReleaseId: string | null;
}

export interface ParityCoverageReport {
  domainId: string;
  totalShadowEvaluations: number;
  totalComparisons: number;
  exactMatches: number;
  outcomeMatchesWithRestrictionDiff: number;
  accessExpansions: number;
  accessReductions: number;
  incompleteComparisons: number;
  unsupportedComparisons: number;
  comparabilityPct: number;
  exactParityPct: number;
  unresolvedSecurityBlockers: number;
  parityEvidenceFresh: boolean;
  coverageLimitations: string[];
}

export interface DecisionComparison {
  id: string;
  shadowEvaluationId: string | null;
  companyId: number | null;
  domainId: string;
  adapterId: string;
  enforcementPointId: string;
  legacyOutcome: string;
  canonicalOutcome: string;
  classification: string;
  comparabilityStatus: string;
  obligationDiscrepancy: boolean;
  fieldDiscrepancy: boolean;
  tenantDiscrepancy: boolean;
  resourceDiscrepancy: boolean;
  authDiscrepancy: boolean;
  explicitDenyDiscrepancy: boolean;
  grantBoundaryDiscrepancy: boolean;
  policyReleaseId: string | null;
  securityRevision: number;
  evidenceDigest: string;
  reproducedSimulationId: string | null;
  comparedAt: string;
}

export interface EnforcementDiscrepancy {
  id: string;
  dedupKey: string;
  companyId: number | null;
  domainId: string;
  adapterId: string;
  enforcementPointId: string;
  classification: string;
  severity: string;
  lifecycleState: DiscrepancyLifecycleState;
  baselineOutcome: string;
  canonicalOutcome: string;
  changedRestrictionsJson: string;
  policyReleaseId: string | null;
  securityRevision: number;
  ownerId: string | null;
  remediationEvidence: string | null;
  intentionalApprovalActor: string | null;
  intentionalJustification: string | null;
  occurrenceCount: number;
  detectedAt: string;
  updatedAt: string;
}

export interface Phase08ReadinessReport {
  module40ImplementationReadiness: ReadinessDecision;
  module40ProductionActivationReadiness: ReadinessDecision;
  phase08ImplementationReadiness: ReadinessDecision;
  phase08SecurityReadiness: ReadinessDecision;
  module41DependencyReadiness: ReadinessDecision;
  applicationWideMigrationReadiness: ReadinessDecision;
  postgresConnected: boolean;
  redisConnected: boolean;
  canonicalRoleAuthorityReady: boolean;
  canonicalPermissionAuthorityReady: boolean;
  overallParity: ParityCoverageReport;
  module36To40Status: Record<string, string>;
  remainingBlockers: string[];
  evaluatedAt: string;
}

export type EnforcementSectionTab =
  | 'overview'
  | 'adapters'
  | 'points'
  | 'distribution'
  | 'modes'
  | 'parity'
  | 'discrepancies'
  | 'readiness';
