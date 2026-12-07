export type CompanyRoleCode =
  | 'COMPANY_OWNER'
  | 'COMPANY_ADMIN'
  | 'RECRUITER'
  | 'HIRING_MANAGER'
  | 'INTERVIEWER';

export type CompanyMemberStatusCode =
  | 'INVITED'
  | 'PENDING'
  | 'ACTIVE'
  | 'INACTIVE'
  | 'SUSPENDED'
  | 'REMOVED'
  | 'DELETED';

export type InvitationStatusCode = 'PENDING' | 'ACCEPTED' | 'EXPIRED' | 'REVOKED';

export interface TeamMember {
  id: number;
  userId?: number;
  name?: string;
  email?: string;
  avatarUrl?: string;
  companyId?: number;
  companyName?: string;
  role?: CompanyRoleCode;
  status?: CompanyMemberStatusCode;
  department?: string;
  departmentId?: number;
  title?: string;
  workEmail?: string;
  employmentType?: string;
  reportsToMemberId?: number;
  reportsToMemberName?: string;
  phone?: string;
  location?: string;
  timeZone?: string;
  about?: string;
  accessType?: string;
  accessDescription?: string;
  permissions?: string[];
  lastActive?: string;
  lastActiveFormatted?: string;
  joinedAt?: string;
  joinedAtFormatted?: string;
  removedAt?: string;
  removedAtFormatted?: string;
  removedByName?: string;
}

export interface TeamMemberJobSummary {
  id: number;
  title: string;
  department?: string;
  location?: string;
  status?: string;
  applicantsCount?: number;
  postedAtFormatted?: string;
}

export interface TeamMemberInterviewSummary {
  id: number;
  candidateName?: string;
  jobTitle?: string;
  scheduledAtFormatted?: string;
  status?: string;
  type?: string;
}

export interface TeamMemberActivityItem {
  id: number;
  action?: string;
  description?: string;
  timestampFormatted?: string;
}

export interface TeamMemberDetail extends TeamMember {
  assignedJobs?: TeamMemberJobSummary[];
  interviews?: TeamMemberInterviewSummary[];
  activityLogs?: TeamMemberActivityItem[];
}

export interface TeamSectionStats {
  totalMembersCount: number;
  activeMembersCount: number;
  pendingInvitationsCount: number;
  rolesConfiguredCount: number;
  deletedMembersCount: number;
  departmentBreakdown?: Record<string, number>;
  roleBreakdown?: Record<string, number>;
}

export interface TeamInvitation {
  id: number;
  companyId?: number;
  companyName?: string;
  email: string;
  fullName?: string;
  department?: string;
  role: CompanyRoleCode;
  accessType?: string;
  permissions?: string[];
  personalMessage?: string;
  token?: string;
  status: InvitationStatusCode;
  statusFormatted?: string;
  invitedByName?: string;
  invitedByEmail?: string;
  expiresAt?: string;
  expiresAtFormatted?: string;
  lastEmailSentAt?: string;
  lastEmailSentAtFormatted?: string;
  lastEmailStatus?: string;
  createdAt?: string;
  createdAtFormatted?: string;
}

export interface InvitationEmailLog {
  id: number;
  emailType?: string;
  emailTypeFormatted?: string;
  subject?: string;
  recipientEmail?: string;
  status?: string;
  errorMessage?: string;
  retryCount?: number;
  createdAtFormatted?: string;
  sentAtFormatted?: string;
}

export interface InviteMemberPayload {
  email: string;
  fullName?: string;
  role: CompanyRoleCode;
  department?: string;
  accessType?: string;
  permissions?: string[];
  personalMessage?: string;
  expiresInDays?: number;
  sendEmailNotification?: boolean;
}

export interface UpdateMemberPayload {
  role: CompanyRoleCode;
  status?: CompanyMemberStatusCode;
  department?: string;
  departmentId?: number;
  title?: string;
  workEmail?: string;
  employmentType?: string;
  reportsToMemberId?: number;
  phone?: string;
  location?: string;
  timeZone?: string;
  about?: string;
  accessType?: string;
}

export interface RolePermissionConfig {
  role: CompanyRoleCode;
  roleNameFormatted: string;
  badgeClass?: string;
  accessScope: string;
  assignedMembersCount: number;
  assignedMembersFormatted?: string;
  memberNames?: string[];
  status?: string;
  permissions: string[];
}

export interface UpdateRolePermissionsPayload {
  role: CompanyRoleCode;
  accessScopeDescription?: string;
  permissions: string[];
}

export interface OwnershipTransferInfo {
  id?: number;
  companyId?: number;
  companyName?: string;
  currentOwnerName?: string;
  currentOwnerEmail?: string;
  proposedOwnerName?: string;
  proposedOwnerEmail?: string;
  status?: 'PENDING' | 'ACCEPTED' | 'CANCELLED' | 'REJECTED' | 'EXPIRED' | string;
  expiresAt?: string;
  createdAt?: string;
}

export interface CompanyTeamActivityLog {
  id: number;
  actorName?: string;
  actor?: string;
  action?: string;
  description?: string;
  details?: string;
  targetEmail?: string;
  targetRole?: string;
  timestampFormatted?: string;
  relativeTime?: string;
}

export interface TeamFilterState {
  search: string;
  role: string;
  department: string;
}
