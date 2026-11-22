import { VerificationCompanyProfile } from '../types/onboarding.types';
import { StageDataModel, DynamicStageParams, StageHistoryItem, StageModificationItem } from './verificationStages.types';
import { buildStagesPart1 } from './verificationStagesPart1.data';
import { buildStagesPart2 } from './verificationStagesPart2.data';

export type { StageDataModel, DynamicStageParams, StageHistoryItem, StageModificationItem };

export function buildDynamicStagesData(params: DynamicStageParams): Record<string, StageDataModel> {
  return {
    ...buildStagesPart1(params),
    ...buildStagesPart2(params),
  };
}

export function getDefaultStagesData(
  profile: VerificationCompanyProfile | null,
  user: { name?: string; email?: string; role?: string } | null,
  savedDossier: any | null,
  rawStages?: any[],
  overview?: any | null,
  evidence?: any[],
  corrections?: any[]
): Record<string, StageDataModel> {
  return buildDynamicStagesData({
    profile,
    user,
    savedDossier,
    rawStages: rawStages || overview?.stages || [],
    overview,
    evidence: evidence || [],
    corrections: corrections || [],
  });
}

export interface NavItemModel {
  key: string;
  num: string;
  title: string;
  status: string;
  label: string;
  remark: string;
}

export function getDynamicNavItems(stagesData?: Record<string, StageDataModel>): NavItemModel[] {
  if (!stagesData) return [...STAGES_NAV_ITEMS];

  const keys = ['stage1', 'stage2', 'stage3', 'stage4', 'stage5', 'stage6'];
  return keys
    .filter((k) => Boolean(stagesData[k]))
    .map((k, idx) => {
      const s = stagesData[k];
      return {
        key: k,
        num: String(idx + 1).padStart(2, '0'),
        title: s.shortName.replace(/^[0-9]+\s*/, '') || s.name,
        status: s.status,
        label: s.statusLabel,
        remark: s.description,
      };
    });
}

export const STAGES_NAV_ITEMS: readonly NavItemModel[] = [
  { key: 'stage1', num: '01', title: 'Identity & Brand', status: 'IN_PROGRESS', label: 'In Progress', remark: 'Enterprise identity & domain MX validation.' },
  { key: 'stage2', num: '02', title: 'Registration', status: 'LOCKED', label: 'Locked', remark: 'Corporate CIN registration verification.' },
  { key: 'stage3', num: '03', title: 'Tax Clearance', status: 'NOT_APPLICABLE', label: 'Not Applicable', remark: 'Tax identification & GSTIN verification.' },
  { key: 'stage4', num: '04', title: 'Signatory', status: 'LOCKED', label: 'Locked', remark: 'Authorized workspace administrator verification.' },
  { key: 'stage5', num: '05', title: 'Premises Proof', status: 'LOCKED', label: 'Locked', remark: 'Registered office premises verification.' },
  { key: 'stage6', num: '06', title: 'Commercial License', status: 'LOCKED', label: 'Locked', remark: 'Super Admin final approval and license issuance.' },
] as const;

export const SECONDARY_NAV_ITEMS = [
  { key: 'overview', label: 'Submitted Dossier' },
  { key: 'company-info', label: 'Company Profile' },
  { key: 'documents', label: 'Evidence Vault' },
  { key: 'corrections', label: 'Reviewer Feedback' },
  { key: 'communication', label: 'Communications' },
  { key: 'analytics', label: 'Telemetry & SLA' },
] as const;
