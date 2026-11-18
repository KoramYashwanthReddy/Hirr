export type StageStatus = 'CLEARED' | 'PENDING_APPROVAL' | 'MODIFICATIONS_REQUESTED' | 'UNDER_AUDIT' | 'PENDING_PRIOR';

export interface StatutoryStageItem {
  stageNumber: number;
  id: string;
  name: string;
  description: string;
  reviewer: string;
  lastReviewDate: string;
  status: StageStatus;
  statusLabel: string;
  actionRequired: boolean;
  notes: string;
}

export interface RegulatoryFrameworkItem {
  name: string;
  standard: string;
  compliancePct: number;
  lastAuditDate: string;
  status: 'COMPLIANT' | 'NEEDS_REVIEW' | 'AUDITING';
}

export interface ComplianceOverviewData {
  companyName: string;
  caseId: string;
  overallProgressPct: number;
  slaTurnaroundTarget: string;
  soc2ReadinessPct: number;
  wcagAccessibilityScore: number;
  completedStagesCount: number;
  pendingReviewCount: number;
  actionsRequiredCount: number;
  stages: StatutoryStageItem[];
  frameworks: RegulatoryFrameworkItem[];
}

export interface StageAdjudicationResult {
  stageId: string;
  decision: 'APPROVED' | 'REQUEST_MODIFICATION' | 'ESCALATE';
  success: boolean;
  message: string;
  timestamp: string;
}
