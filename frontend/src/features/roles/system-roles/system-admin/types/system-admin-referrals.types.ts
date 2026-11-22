export interface ReferralCommandCenterOverview {
  totalReferrals: number;
  periodReferrals: number;
  inFlightReferrals: number;
  successfulHires: number;
  conversionRate: number;
  totalPaidOut: number;
  pendingPayoutLiability: number;
  activeDisputes: number;
  activeFraudAlerts: number;
  platformHealth: 'HEALTHY' | 'DEGRADED' | 'EMERGENCY_HALT';
  killSwitchActive: boolean;
}

export interface ReferralFunnelStage {
  stage: string;
  count: number;
  conversionPct: number;
}

export interface ReferralCampaignSummary {
  id: number;
  name: string;
  companyName?: string;
  totalBounty: number;
  currency: string;
  activeReferrals: number;
  hires: number;
  status: 'ACTIVE' | 'PAUSED' | 'COMPLETED' | 'SUSPENDED';
}

export interface ReferralPolicyItem {
  id: number;
  title: string;
  code: string;
  bountyAmount: number;
  currency: string;
  qualificationDays: number;
  maxReferralsPerUser: number;
  isSelfReferralBlocked: boolean;
  isActive: boolean;
  createdAt: string;
}

export interface ReferralInvestigationItem {
  caseId: string;
  referralId: number;
  referrerName: string;
  referrerEmail: string;
  candidateName: string;
  riskScore: number;
  riskSeverity: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  anomalyReason: string;
  deviceFingerprintHash?: string;
  ipVelocityCount?: number;
  status: 'PENDING_REVIEW' | 'FROZEN' | 'DISMISSED' | 'REVOKED';
  detectedAt: string;
}

export interface ReferralKillSwitchState {
  globalKillSwitchActive: boolean;
  payoutFreezeActive: boolean;
  campaignCreationBlocked: boolean;
  lastToggledAt?: string;
  lastToggledBy?: string;
  emergencyReason?: string;
}

export interface ReferralFinancialLedgerSummary {
  escrowBalance: number;
  totalAccruedLiability: number;
  disbursedThisMonth: number;
  pendingDisbursements: number;
  disputedHoldAmount: number;
  currency: string;
  recentDisbursements: Array<{
    id: string;
    recipient: string;
    amount: number;
    campaign: string;
    settledAt: string;
    status: 'SETTLED' | 'PENDING' | 'HELD';
  }>;
}

export interface ReferralDisputeItem {
  disputeId: string;
  referralId: number;
  claimantName: string;
  claimantEmail: string;
  reason: string;
  disputedAmount: number;
  currency: string;
  status: 'OPEN' | 'UNDER_REVIEW' | 'RESOLVED_GRANTED' | 'RESOLVED_REJECTED';
  openedAt: string;
  resolutionNotes?: string;
}

export interface ReferralAuditEventItem {
  eventUuid: string;
  action: string;
  actor: string;
  targetType: string;
  targetReference: string;
  timestamp: string;
  sha256Hash: string;
  status: 'VERIFIED' | 'TAMPERED';
}

export interface DualControlApprovalItem {
  requestId: string;
  actionType: string;
  resourceType: string;
  resourceId: string;
  proposer: string;
  proposedChanges: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
  submittedAt: string;
  reviewerNotes?: string;
}

export interface ReferralOutboxEventItem {
  id: string | number;
  aggregateType: string;
  aggregateId: string;
  eventType: string;
  payload: string;
  status: 'PENDING' | 'PUBLISHED' | 'FAILED' | 'DEAD_LETTER';
  retryCount: number;
  lastError?: string;
  createdAt: string;
  publishedAt?: string;
}

export interface ReferralOutboxMetrics {
  totalEvents: number;
  pendingCount: number;
  failedCount: number;
  deadLetterCount: number;
  publishedCount: number;
  avgDeliveryLatencyMs: number;
}

export interface WorkerTaskLease {
  id: string | number;
  workerType: string;
  leaseToken: string;
  holderInstanceId: string;
  acquiredAt: string;
  expiresAt: string;
  lastHeartbeatAt: string;
  status: 'ACTIVE' | 'EXPIRED' | 'RECOVERED';
}

export interface WorkerLeaseMetrics {
  totalActiveLeases: number;
  staleLeaseCount: number;
  completedTasksLastHour: number;
  sweepRunsToday: number;
  healthStatus: 'HEALTHY' | 'STALLED' | 'DEGRADED';
}

export interface WorkerExecutionSummary {
  sweepType: string;
  processedRecords: number;
  maturedCredits: number;
  expiredCredits: number;
  durationMs: number;
  executionStatus: 'SUCCESS' | 'PARTIAL' | 'FAILED';
}

export interface FinancialReconciliationSummary {
  reconciliationId: string;
  status: 'BALANCED' | 'DISCREPANCY_DETECTED' | 'IN_PROGRESS';
  totalCheckedRecords: number;
  matchedAmount: number;
  varianceAmount: number;
  executedAt: string;
  operatorNotes?: string;
}

export interface FinancialReconciliationRun {
  runId: string;
  scope: string;
  triggeredBy: string;
  status: 'COMPLETED' | 'FAILED' | 'RUNNING';
  discrepancyCount: number;
  executedAt: string;
}

export interface FinancialReconciliationFinding {
  findingId: string;
  category: string;
  severity: 'INFO' | 'WARNING' | 'CRITICAL';
  description: string;
  companyId?: string;
  accountReference?: string;
  status: 'OPEN' | 'INVESTIGATING' | 'RESOLVED';
}
