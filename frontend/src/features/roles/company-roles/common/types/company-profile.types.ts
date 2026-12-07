export interface CompanyProfileData {
  companyId: number;
  name: string;
  legalRegisteredName?: string;
  tagline?: string;
  description?: string;
  industry?: string;
  companySize?: string;
  foundedOnFormatted?: string;
  companyType?: string;
  website?: string;
  email?: string;
  phone?: string;
  address?: string;
  city?: string;
  state?: string;
  country?: string;
  postalCode?: string;
  businessRegistrationNo?: string;
  taxIdEin?: string;
  foundedYear?: number;
  domain?: string;
  headquarters?: string;
  linkedinUrl?: string;
  twitterUrl?: string;
  githubUrl?: string;
  websiteUrl?: string;
  instagramUrl?: string;
  youtubeUrl?: string;
  facebookUrl?: string;
  verificationStatus?: string;
  verifiedDateFormatted?: string;
  activeJobsCount?: number;
  totalApplicationsCount?: number;
  scheduledInterviewsCount?: number;
  teamMembersCount?: number;
  logoUrl?: string;
  bannerUrl?: string;
  primaryBrandColor?: string;
  secondaryBrandColor?: string;
  followerCount?: number;
}

export interface UpdateCompanyProfilePayload {
  name?: string;
  legalRegisteredName?: string;
  tagline?: string;
  description?: string;
  industry?: string;
  companySize?: string;
  foundedYear?: number;
  companyType?: string;
  website?: string;
  email?: string;
  phone?: string;
  address?: string;
  city?: string;
  state?: string;
  country?: string;
  postalCode?: string;
  businessRegistrationNo?: string;
  taxIdEin?: string;
  linkedinUrl?: string;
  twitterUrl?: string;
  githubUrl?: string;
  instagramUrl?: string;
  youtubeUrl?: string;
  facebookUrl?: string;
  primaryBrandColor?: string;
  secondaryBrandColor?: string;
}

export interface CompanyVerificationSummary {
  id: number;
  companyId: number;
  status?: string;
  riskLevel?: string;
  riskScore?: number;
  emailVerified?: boolean;
  domainMatched?: boolean;
  websiteVerified?: boolean;
  additionalInfoRequested?: string;
  rejectionReason?: string;
  reviewedByEmail?: string;
  reviewedAt?: string;
}

export interface CompanyMediaItem {
  id: number;
  title?: string;
  caption?: string;
  mediaType?: string;
  url: string;
  mimeType?: string;
  createdAt?: string;
}

export interface CompanyChangeRequestItem {
  id: number;
  ticketNumber: string;
  section: string;
  targetField?: string;
  requestedValue?: string;
  reason?: string;
  status: string;
  submittedAtFormatted?: string;
}
