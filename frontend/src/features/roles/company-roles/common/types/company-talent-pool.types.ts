export type TalentPoolTab = 'pools' | 'rediscovery' | 'cohorts' | 'ai-pools';

export interface TalentPool {
  id: number;
  companyId: number;
  name: string;
  description?: string;
  category?: string;
  sharingScope: 'PRIVATE' | 'TEAM' | 'COMPANY_WIDE' | string;
  status: 'ACTIVE' | 'ARCHIVED' | string;
  memberCount: number;
  createdByName?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface TalentPoolMember {
  id: number;
  poolId: number;
  candidateUserId: number;
  candidateName: string;
  candidateHeadline?: string;
  candidateLocation?: string;
  email?: string;
  phone?: string;
  contactMasked?: boolean;
  hasResume?: boolean;
  resumeUrl?: string;
  status?: string;
  inclusionReason?: string;
  source?: string;
  tags?: string[];
  notesCount: number;
  addedByName?: string;
  addedAt?: string;
}

export interface TalentPoolActivityLog {
  id: number;
  poolId: number;
  actorName?: string;
  activityType: string;
  details?: string;
  createdAt?: string;
}

export interface TalentPoolDetail {
  pool: TalentPool;
  members: TalentPoolMember[];
  recentActivity: TalentPoolActivityLog[];
}

export interface RecruiterCandidateNote {
  id: number;
  candidateUserId: number;
  poolId?: number;
  authorName?: string;
  noteContent: string;
  visibility: 'PRIVATE' | 'TEAM' | string;
  createdAt?: string;
  canEdit: boolean;
}

export interface CohortSearchCriteria {
  keywords?: string;
  skills?: string[];
  location?: string;
  workMode?: string;
  minYearsExperience?: number;
  maxYearsExperience?: number;
  tag?: string;
}

export interface SavedCohort {
  id: number;
  cohortName: string;
  description?: string;
  cohortType: 'DYNAMIC' | 'STATIC' | string;
  criteria?: CohortSearchCriteria;
  poolId?: number;
  poolName?: string;
  sharingScope: string;
  status: string;
  createdByName?: string;
  createdAt?: string;
}

export interface CandidateRediscoveryResult {
  candidateUserId: number;
  fullName: string;
  headline?: string;
  location?: string;
  skills?: string[];
  yearsOfExperience?: number;
  currentCompany?: string;
  pastApplicationsCount: number;
  lastAppliedJobTitle?: string;
  lastApplicationStatus?: string;
  isEligibleForRediscovery?: boolean;
  email?: string;
  existingPoolNames?: string[];
}

export interface CohortExecutionResult {
  cohortId: number;
  cohortName: string;
  cohortType: string;
  matchedCount: number;
  candidates: CandidateRediscoveryResult[];
  executedAt?: string;
}

export interface AiTalentPoolSummary {
  poolId: string;
  poolName: string;
  category?: string;
  description?: string;
  primarySkills?: string[];
  candidateCount: number;
  avgExperienceYears?: number;
  activeApplicantsCount?: number;
}

export interface AiTalentPoolCandidate {
  candidateId: number;
  fullName: string;
  headline?: string;
  location?: string;
  yearsOfExperience?: number;
  relevanceScore?: number;
  relevanceLevel?: string;
  poolId?: string;
  poolName?: string;
  matchedSkills?: string[];
  verifiedSkills?: string[];
  relevanceExplanation?: string;
  hasApplied?: boolean;
  currentStage?: string;
}
