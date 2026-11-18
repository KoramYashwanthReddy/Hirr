export interface CompanyLicense {
  licenseNumber: string;
  companyId: string | number;
  companyName: string;
  legalName: string;
  domain?: string;
  licenseType: string;
  tier: string;
  issuedAt: string;
  expiresAt: string;
  status: 'ACTIVE_LICENSED' | 'SUSPENDED' | 'EXPIRED' | string;
  complianceCert: string;
  authorizedBy: string;
  verificationHash: string;
  privileges: string[];
}
