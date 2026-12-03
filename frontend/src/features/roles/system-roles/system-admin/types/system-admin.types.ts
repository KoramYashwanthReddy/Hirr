export interface RecentCompanyItem {
  id: string;
  name: string;
  slug: string;
  domain: string;
  tier: 'ENTERPRISE' | 'GROWTH' | 'STARTER';
  verificationStatus: 'VERIFIED' | 'PENDING' | 'ACTION_REQUIRED';
  membersCount: number;
  jobsCount: number;
  joinedAt: string;
}

export interface SystemAdminCompanyItem {
  id: number | string;
  name: string;
  slug?: string;
  domain?: string;
  website?: string;
  industry?: string;
  companySize?: string;
  tier: 'ENTERPRISE' | 'GROWTH' | 'STARTER' | string;
  verificationStatus: 'VERIFIED' | 'PENDING' | 'ACTION_REQUIRED' | string;
  membersCount: number;
  jobsCount: number;
  legalRegisteredName?: string;
  taxIdEin?: string;
  createdAt: string;
}

export interface SystemAdminCompaniesResponse {
  content: SystemAdminCompanyItem[];
  totalElements: number;
  totalPages: number;
  page: number;
  size: number;
}

export interface RecentUserItem {
  id: string;
  name: string;
  email: string;
  role: string;
  companyName?: string;
  status: 'ACTIVE' | 'PENDING_VERIFICATION' | 'SUSPENDED';
  createdAt: string;
}

export interface SystemAdminUserItem {
  id: number | string;
  userCode?: string;
  name: string;
  firstName?: string;
  lastName?: string;
  email: string;
  phone?: string;
  role: string;
  status: string;
  active?: boolean;
  company?: string;
  location?: string;
  department?: string;
  createdAt: string;
}

export interface SystemAdminUsersResponse {
  content: SystemAdminUserItem[];
  totalElements: number;
  totalPages: number;
  page: number;
  size: number;
}

export interface SystemAdminDashboardMetrics {
  totalUsersCount: number;
  activeUsersCount: number;
  newUsersThisMonth: number;
  totalCompaniesCount: number;
  verifiedCompaniesCount: number;
  pendingVerificationsCount: number;
  enterpriseSubscriptionsCount: number;
  recentCompanies: RecentCompanyItem[];
  recentUsers: RecentUserItem[];
}

export interface JobQueueItem {
  name: string;
  queued: number;
  inFlight: number;
  failed: number;
  status: 'ACTIVE' | 'IDLE' | 'STALLED';
}

export interface SystemClusterMetrics {
  clusterStatus: 'HEALTHY' | 'DEGRADED' | 'CRITICAL';
  uptimeFormatted: string;
  activeNodes: number;
  totalNodes: number;
  cpuUsagePct: number;
  memoryUsagePct: number;
  jvmHeapUsedMb: number;
  jvmHeapMaxMb: number;
  activeJobQueues: JobQueueItem[];
  cacheHitRatioPct: number;
  redisLatencyMs: number;
  hikariActiveConnections: number;
  hikariIdleConnections: number;
}

export interface RunbookAction {
  id: string;
  name: string;
  category: 'CACHE' | 'MEMORY' | 'WORKER' | 'DATABASE' | 'MAINTENANCE';
  description: string;
  riskLevel: 'LOW' | 'MEDIUM' | 'HIGH';
  isSafeDuringPeak: boolean;
}

export interface RunbookExecutionResult {
  runbookId: string;
  success: boolean;
  message: string;
  executedAt: string;
  correlationId: string;
}

export interface UserActivityLogItem {
  id: number;
  eventRef?: string;
  actorEmail?: string;
  action: string;
  details?: string;
  ipAddress?: string;
  timestamp: string;
  severity?: string;
}

export interface UserJobPostingItem {
  id: number;
  title: string;
  company?: string;
  department?: string;
  location?: string;
  employmentType?: string;
  status?: string;
  applicationsCount?: number;
  salaryRange?: string;
  postedBy?: string;
  createdAt?: string;
}

export interface UserJobApplicationItem {
  id: number;
  jobId?: number;
  jobTitle?: string;
  companyName?: string;
  location?: string;
  employmentType?: string;
  appliedDate?: string;
  status?: string;
  salary?: number;
  coverLetterContent?: string;
}

export interface UserDetailData {
  id: number;
  userCode?: string;
  name: string;
  firstName?: string;
  lastName?: string;
  email: string;
  role: string;
  active: boolean;
  phone?: string;
  department?: string;
  title?: string;
  company?: string;
  companyName?: string;
  workLocation?: string;
  timezone?: string;
  employeeId?: string;
  twoFactorEnabled?: boolean;
  profileCompletionPercentage?: number;
  bio?: string;
  headline?: string;
  city?: string;
  state?: string;
  country?: string;
  address?: string;
  assignedManager?: string;
  accountExpiryDate?: string;
  notes?: string;
  status?: string;
  profilePhotoUrl?: string;
  createdAt: string;
  updatedAt?: string;
  accountType?: string;
  accountSource?: string;
  accountAgeDays?: number;
  loginCount?: number;
  applicationsCount?: number;
  interviewsCount?: number;
  savedJobsCount?: number;
  documentsCount?: number;
  educationCount?: number;
  experienceCount?: number;
  lastLogin?: string;
  timeZone?: string;
  recentActivity?: UserActivityLogItem[];
}

export interface CompanyDetailData {
  id: number | string;
  name: string;
  domain?: string;
  website?: string;
  industry?: string;
  companySize?: string;
  email?: string;
  phone?: string;
  address?: string;
  country?: string;
  state?: string;
  city?: string;
  description?: string;
  contactPersonName?: string;
  contactJobTitle?: string;
  contactEmail?: string;
  contactPhone?: string;
  sendDirectMessage?: boolean;
  status?: string;
  verification?: string;
  adminNotes?: string;
  membersCount?: number;
  jobsCount?: number;
  legalRegisteredName?: string;
  businessRegistrationNo?: string;
  taxIdEin?: string;
  foundedYear?: number;
  companyType?: string;
  socialLinkedin?: string;
  socialTwitter?: string;
  socialGithub?: string;
  totalApplicationsCount?: number;
  interviewsCount?: number;
  hiresCount?: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface CompanyTeamMemberItem {
  id: number;
  name: string;
  email: string;
  roleTitle?: string;
  department?: string;
  accessPermission?: string;
  rolePill?: string;
  roleColor?: string;
  roleBg?: string;
  status?: string;
  joinedDate?: string;
  lastActive?: string;
  phone?: string;
}

export interface CompanyJobItem {
  id: number;
  title: string;
  department?: string;
  location?: string;
  type?: string;
  status?: string;
  applicationsCount?: number;
  postedDate?: string;
}

export interface CompanyApplicationItem {
  id: number;
  candidateName: string;
  candidateEmail: string;
  candidatePhone?: string;
  appliedJobTitle?: string;
  stageStatus?: string;
  stageClass?: string;
  appliedDate?: string;
  matchPercentage?: string;
  experience?: string;
  resumeFileName?: string;
}

export interface CompanyActivityItem {
  id: number;
  title: string;
  actor?: string;
  timestamp: string;
  category?: string;
  ipAddress?: string;
  logId?: string;
  dotColor?: string;
}

export interface CompanyVerificationItem {
  id: number;
  companyId: number;
  companyName: string;
  legalName?: string;
  domain?: string;
  website?: string;
  ownerName?: string;
  ownerEmail?: string;
  ownerPhone?: string;
  status: 'PENDING' | 'SUBMITTED' | 'IN_REVIEW' | 'APPROVED' | 'REJECTED' | 'ACTION_REQUIRED' | string;
  riskLevel?: 'LOW' | 'MEDIUM' | 'HIGH' | string;
  riskScore?: number;
  emailVerified?: boolean;
  domainMatched?: boolean;
  websiteVerified?: boolean;
  duplicateCheckStatus?: string;
  riskReasons?: string[];
  additionalInfoRequested?: string;
  rejectionReason?: string;
  reviewedByEmail?: string;
  reviewedAt?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface VerificationEventItem {
  id: number;
  companyId: number;
  fromStatus?: string;
  toStatus: string;
  actorEmail?: string;
  notes?: string;
  createdAt: string;
}

export interface VerificationQueueResponse {
  content: CompanyVerificationItem[];
  totalElements: number;
  totalPages: number;
  page: number;
  size: number;
}

export interface AuditLogItem {
  id: number;
  eventRef?: string;
  actorId?: number;
  actorEmail?: string;
  targetId?: number;
  targetEmail?: string;
  action: string;
  details?: string;
  ipAddress?: string;
  timestamp: string;
  tenantId?: number | null;
  correlationId?: string;
  sanitizedMetadata?: string;
  integrityHash?: string;
  actor?: string;
  actorRole?: string;
  category?: string;
  target?: string;
  result?: 'SUCCESS' | 'FAILURE' | 'WARNING' | string;
  severity?: 'INFO' | 'WARNING' | 'ERROR' | 'CRITICAL' | string;
}

export interface AuditLogStats {
  totalLogs: number;
  securityEvents: number;
  adminActions: number;
  criticalEvents: number;
}

export interface AuditVerificationResult {
  partitionKey?: string;
  recordsChecked: number;
  status: string;
  algorithm: string;
  latestHash?: string;
  verifiedAt: string;
  verifiedBy: string;
  durationMs: number;
  warnings?: string[];
}

export interface AuditLogsResponse {
  content: AuditLogItem[];
  totalElements: number;
  totalPages: number;
  page: number;
  size: number;
}

export interface SystemAdminJobItem {
  id: number;
  title: string;
  subtitle?: string;
  company?: string;
  companyDomain?: string;
  companyId?: number;
  location?: string;
  employmentType?: string;
  department?: string;
  experienceLevel?: string;
  salaryRange?: string;
  description?: string;
  responsibilities?: string;
  skills?: string;
  openingsCount?: number;
  applicationsCount?: number;
  viewsCount?: number;
  savedCount?: number;
  status: 'ACTIVE' | 'DRAFT' | 'PAUSED' | 'CLOSED' | 'EXPIRED' | string;
  approvalStatus?: string;
  approvalNotes?: string;
  approvedBy?: string;
  approvedAt?: string;
  postedBy?: string;
  contactEmail?: string;
  notificationEmail?: string;
  applicationDeadline?: string;
  requireResume?: boolean;
  autoReply?: boolean;
  publiclyDiscoverable?: boolean;
  flagsCount?: number;
  assignedRecruiterId?: number;
  assignedRecruiterName?: string;
  assignedHiringManagerId?: number;
  assignedHiringManagerName?: string;
  publishedAt?: string;
  expiresAt?: string;
  pausedAt?: string;
  closedAt?: string;
  closeReason?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface JobActivityLogItem {
  id: number | string;
  action: string;
  actorEmail?: string;
  actor?: string;
  details?: string;
  ipAddress?: string;
  timestamp?: string;
  createdAt?: string;
  severity?: 'INFO' | 'WARN' | 'ERROR' | 'CRITICAL' | string;
}

export interface SystemAdminJobDetailData {
  job: SystemAdminJobItem;
  company?: {
    id?: number;
    name?: string;
    domain?: string;
    email?: string;
    website?: string;
    phone?: string;
    verificationStatus?: string;
    industry?: string;
    size?: string;
    description?: string;
  };
  applicationsCount?: number;
  applications?: JobApplicationItem[];
  activityLogs?: JobActivityLogItem[];
  moderation?: {
    riskScore?: number;
    flagged?: boolean;
    flagsCount?: number;
    moderationNotes?: string;
    moderatedBy?: string;
  };
}

export interface SystemAdminJobStats {
  totalJobs: number;
  activeJobs: number;
  draftJobs: number;
  pendingApprovalJobs: number;
  pausedJobs: number;
  closedJobs: number;
  expiredJobs: number;
  suspendedJobs: number;
  flaggedJobs: number;
  moderationQueueCount: number;
}

export interface SystemAdminJobsResponse {
  content: SystemAdminJobItem[];
  totalElements: number;
  totalPages: number;
  page: number;
  size: number;
}

export interface JobApplicationItem {
  id: number;
  jobId?: number;
  companyId?: number;
  companyName?: string;
  jobTitle?: string;
  location?: string;
  employmentType?: string;
  salary?: number;
  appliedDate?: string;
  status?: string;
  stage?: string;
  notes?: string;
  coverLetterContent?: string;
  applicantName?: string;
  applicantEmail?: string;
  candidatePhone?: string;
  candidateTags?: string;
  skills?: string[];
  createdAt?: string;
  updatedAt?: string;
}


