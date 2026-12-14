import type { CompanyJobDetailFields } from './company-jobs-detail.types';

export interface CompanyJobDto extends CompanyJobDetailFields {
  id: number;
  reqCode?: string;
  title: string;
  department?: string;
  location?: string;
  workMode?: string;
  employmentType?: string;
  experienceLevel?: string;
  openingsCount?: number;
  applicationsCount?: number;
  status?: string;
  createdOnFormatted?: string;
  createdAt?: string;
  salaryRange?: string;
  currency?: string;
  salaryMin?: number;
  salaryMax?: number;
  displaySalary?: boolean;
  allowOnline?: boolean;
  allowReferrals?: boolean;
  description?: string;
  responsibilities?: string;
  requirements?: string;
  postedBy?: string;
  contactEmail?: string;
  dynamicFormId?: number;
  formVersion?: number;
  version?: number;
  statusBreakdown?: Record<string, number>;
  assignedRecruiterId?: number;
  assignedRecruiterName?: string;
  assignedHiringManagerId?: number;
  assignedHiringManagerName?: string;
  publishedAt?: string;
  expiresAt?: string;
  approvalStatus?: string;
  isExpiringSoon?: boolean;
  [key: string]: unknown;
}

export interface CompanyJobStatsDto {
  totalJobs?: number;
  totalJobsChange?: string;
  activeJobs?: number;
  activeJobsChange?: string;
  pausedJobs?: number;
  closedJobs?: number;
  draftJobs?: number;
  pendingApprovalJobs?: number;
  expiringSoonJobs?: number;
  totalApplicants?: number;
  activePipeline?: number;
  totalHires?: number;
  quotaUsed?: number;
  quotaLimit?: number;
  quotaRemaining?: number;
  planName?: string;
}

export interface CompanyJobDashboardDto {
  companyId?: number;
  companyName?: string;
  stats?: CompanyJobStatsDto;
  funnelOverview?: Record<string, number>;
  expiringSoonJobs?: CompanyJobDto[];
  recentJobs?: CompanyJobDto[];
  recentActivity?: JobActivityDto[];
}

export interface JobFormFieldConfigDto {
  fieldKey: string;
  label: string;
  fieldType: string;
  required?: boolean;
  placeholder?: string;
  helpText?: string;
  defaultValue?: unknown;
  displayOrder?: number;
  options?: string[];
  validationRules?: Record<string, unknown>;
  conditionalRule?: { dependsOnFieldKey?: string; operator?: string; expectedValue?: unknown };
}

export interface JobFormSectionConfigDto {
  sectionKey: string;
  title: string;
  description?: string;
  displayOrder: number;
  fields: JobFormFieldConfigDto[];
}

export interface JobFormConfigDto {
  version?: string;
  description?: string;
  sections: JobFormSectionConfigDto[];
}

export interface JobActivityDto {
  id?: number | string;
  action?: string;
  actorName?: string;
  actorEmail?: string;
  details?: string;
  createdAt?: string;
}

export interface CompanyJobQuery {
  search?: string;
  status?: string;
  department?: string;
  location?: string;
  sort?: string;
  page?: number;
  size?: number;
}

export interface CompanyJobPage {
  content: CompanyJobDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type JobLifecycleAction =
  | 'publish'
  | 'pause'
  | 'resume'
  | 'close'
  | 'reopen'
  | 'archive'
  | 'duplicate'
  | 'submit-approval'
  | 'approve'
  | 'reject';
