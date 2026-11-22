export interface RoleActivationSession {
  activationId: string;
  targetRole: string; targetRoleDisplayName?: string;
  companyName?: string; status?: string;
  currentStep?: number; verified?: boolean;
  roleData?: Record<string, unknown>;
}

export interface RoleActivationPayload {
  step: number;
  firstName: string; lastName: string;
  phone?: string; jobTitle?: string; department?: string;
  yearsOfExperience?: string; linkedinUrl?: string;
  roleSpecificData?: Record<string, unknown>; isDraft?: boolean;
}

export interface VerificationDocument {
  id: string | number;
  documentType: string; fileName: string;
  status: string; uploadedAt: string;
}

export interface CompanyVerificationStatus {
  caseId: string; caseNumber?: string;
  companyName: string;
  status: 'UNDER_VERIFICATION' | 'ACTION_REQUIRED' | 'VERIFIED' | 'APPROVED' | 'REJECTED' | string;
  alertTitle?: string; alertMessage?: string;
  documents?: VerificationDocument[];
}

export type VerificationTabKey =
  | 'overview' | 'stages' | 'timeline' | 'stage1' | 'stage2' | 'stage3' | 'stage4' | 'stage5' | 'stage6'
  | 'company-info' | 'documents' | 'corrections' | 'communication' | 'analytics' | 'guide';

export interface CompanyMembership {
  companyId: string | number;
  companyName: string; role: string; status: string;
}

export interface VerificationStage {
  stageKey: string; name: string; description: string;
  status: 'COMPLETED' | 'IN_PROGRESS' | 'PENDING' | 'REJECTED' | 'NOT_STARTED' | string;
  position?: number; isApplicable?: boolean;
  requiredDocuments?: string[]; prerequisites?: string[];
}

export interface VerificationWorkflow {
  caseId?: string; workflowId?: string; workflowName?: string;
  currentStageKey?: string; nextActionableStageKey?: string;
  stages?: VerificationStage[];
}

export interface VerificationCaseOverview {
  caseNumber?: string; caseId?: string; companyId?: string | number; companyName?: string;
  status?: string; currentStage?: string; currentStageKey?: string; currentStageName?: string;
  submittedAt?: string; lastSavedAt?: string; completionPercentage?: number;
  progressPercentage?: number; completedStagesCount?: number; totalStagesCount?: number;
  nextStepSummary?: string; recruitmentAccessGranted?: boolean;
  priority?: string; notes?: string; stages?: any[];
}

export interface VerificationCompanyProfile {
  legalName?: string; displayName?: string;
  businessRegistrationNumber?: string; taxId?: string;
  companyType?: string; industry?: string; companySize?: string;
  foundedYear?: number | string; websiteUrl?: string;
  contactEmail?: string; contactPhone?: string;
  country?: string; stateOrRegion?: string; city?: string;
  businessAddress?: string; description?: string;
}

export interface VerificationCorrectionItem {
  id: string | number; stageKey?: string;
  title: string; description?: string;
  status: 'PENDING' | 'RESOLVED' | 'UNDER_REVIEW' | string;
  reviewerNotes?: string; companyResponse?: string; requestedAt?: string;
}

export interface VerificationConversation {
  id: string | number; topic: string;
  status: 'ACTIVE' | 'RESOLVED' | string;
  stageType?: string; unreadCount?: number;
  lastMessageAt?: string; lastMessageSnippet?: string; createdAt?: string;
}

export interface VerificationMessage {
  id: string | number; conversationId: string | number;
  senderRole: string; senderName: string; content: string;
  messageType: 'MESSAGE' | 'COMPANY_RESPONSE' | 'CLARIFICATION_REQUEST' | string;
  attachmentName?: string; createdAt: string;
}

export interface VerificationAnalyticsData {
  totalApplications: number; approvalRate: number; rejectionRate: number;
  averageTurnaroundHours: number; medianTurnaroundHours: number;
  slaComplianceRate: number; documentCompletenessRate: number;
  verifiedDocumentsCount: number; activeBacklogCount: number;
  statusDistribution?: Record<string, number>;
  slaHealth?: { onTrack: number; approachingDeadline: number; overdue: number; completedWithinSla: number };
}
