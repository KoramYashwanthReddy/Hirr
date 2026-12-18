export interface InvitationValidationData {
  valid: boolean;
  invitationToken?: string;
  companyId?: number | string;
  companyName?: string;
  companyDomain?: string;
  companyLogoUrl?: string | null;
  companyDescription?: string | null;
  companyIndustry?: string | null;
  jobsCount?: number;
  invitedEmail: string;
  fullName?: string;
  department?: string;
  role?: string;
  roleDisplayName?: string;
  invitedByName?: string;
  expiresAtFormatted?: string;
  expiresAt?: string;
  requiresAccountCreation?: boolean;
  isAlreadyMember?: boolean;
  statusMessage?: string;
}

export interface AcceptInvitationPayload { firstName?: string; lastName?: string; password?: string }

export interface AcceptInvitationResponse {
  token?: string;
  user?: string;
  companyId?: number | string;
  companyName?: string;
  role?: string;
  message?: string;
}
