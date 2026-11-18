import { VerificationCompanyProfile } from '../types/onboarding.types';
import { StageDataModel, StageContext, StageHistoryItem, StageModificationItem } from './verificationStages.types';
import { getStagesPart1 } from './verificationStagesPart1.data';
import { getStagesPart2 } from './verificationStagesPart2.data';

export type { StageDataModel, StageContext, StageHistoryItem, StageModificationItem };

export function getDefaultStagesData(
  profile: VerificationCompanyProfile | null,
  user: { name?: string; email?: string; role?: string } | null,
  savedDossier: any | null
): Record<string, StageDataModel> {
  const adminName = user?.name || (savedDossier?.firstName ? `${savedDossier.firstName} ${savedDossier.lastName}` : 'Koram Reddy');
  const adminEmail = user?.email || savedDossier?.workEmail || 'yashwanthkoram@gmail.com';
  const adminPhone = savedDossier?.phone || '+1 (555) 019-2831';

  const legalName = profile?.legalName || savedDossier?.legalName || localStorage.getItem('hyrr_company_name') || 'Sri Laksmi LMT';
  const brandName = profile?.displayName || savedDossier?.displayName || 'Sri Laksmi LMT';
  const website = profile?.websiteUrl || savedDossier?.website || 'https://www.brandforce.com/';
  const companyType = profile?.companyType || savedDossier?.companyType || 'Private Corporation';
  const industry = profile?.industry || savedDossier?.industry || 'Technology & Software / Other';
  const companySize = profile?.companySize || savedDossier?.companySize || '201-1000 Employees';
  const location = profile?.city || savedDossier?.location || 'Hyderabad, India';
  const taxId = profile?.taxId || savedDossier?.taxId || '123456789dfg';
  const regNum = profile?.businessRegistrationNumber || savedDossier?.registrationNumber || '123456789/525644sdfsdf';
  const description = profile?.description || savedDossier?.description || 'A premium Brand is your sustainable competitive advantage and your Force multiplier. Let us upgrade your Brand, build trust and scale infinitely!';

  const ctx: StageContext = {
    adminName, adminEmail, adminPhone, legalName, brandName, website,
    companyType, industry, companySize, location, taxId, regNum, description,
  };

  return {
    ...getStagesPart1(ctx),
    ...getStagesPart2(ctx),
  };
}

export const STAGES_NAV_ITEMS = [
  { key: 'stage1', num: '01', title: 'Identity & Brand', status: 'CLEARED', label: 'Cleared', remark: 'Domain MX and company nomenclature verified against MCA.' },
  { key: 'stage2', num: '02', title: 'Registration', status: 'ACTION_REQUIRED', label: 'Modifications', remark: 'Please re-upload Certificate of Incorporation with official seal.' },
  { key: 'stage3', num: '03', title: 'Tax Clearance', status: 'UNDER_REVIEW', label: 'In Review', remark: 'Automated GSTIN & PAN verification under active audit.' },
  { key: 'stage4', num: '04', title: 'Signatory', status: 'CLEARED', label: 'Cleared', remark: 'Signatory identity authenticated via corporate OTP.' },
  { key: 'stage5', num: '05', title: 'Premises Proof', status: 'UNDER_REVIEW', label: 'In Review', remark: 'Commercial lease agreement address cross-verification.' },
  { key: 'stage6', num: '06', title: 'Commercial License', status: 'PENDING', label: 'Pending', remark: 'Awaiting completion of Stage 2 & 5 before final issuance.' },
] as const;

export const SECONDARY_NAV_ITEMS = [
  { key: 'overview', label: 'Submitted Dossier' },
  { key: 'company-info', label: 'Company Profile' },
  { key: 'documents', label: 'Evidence Vault' },
  { key: 'corrections', label: 'Reviewer Feedback' },
  { key: 'communication', label: 'Communications' },
  { key: 'analytics', label: 'Telemetry & SLA' },
] as const;
