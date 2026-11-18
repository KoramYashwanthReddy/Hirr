export interface TeamInviteItem {
  email: string;
  role: 'ADMIN' | 'RECRUITER' | 'HIRING_MANAGER' | 'INTERVIEWER';
}

export interface DomainCheckResult {
  emailDomain: string;
  websiteDomain: string;
  domainMatched: boolean;
}

export interface CompanyRegistrationPayload {
  firstName: string;
  lastName: string;
  workEmail: string;
  password?: string;
  phone?: string;
  verificationSessionToken?: string;
  termsAccepted: boolean;
  legalName: string;
  displayName?: string;
  website: string;
  industry?: string;
  companySize?: string;
  location?: string;
  city?: string;
  country?: string;
  description?: string;
  companyType?: string;
  taxId?: string;
  registrationNumber?: string;
  teamInvites?: TeamInviteItem[];
}

export interface CompanyRegistrationResult {
  companyId: number;
  companyName: string;
  domain?: string;
  status?: string;
  verificationStatus?: string;
  token?: string;
  message?: string;
  caseId?: number | string;
  caseNumber?: string;
  ownerUserId?: number;
}
