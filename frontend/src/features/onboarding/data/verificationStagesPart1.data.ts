import { StageDataModel, DynamicStageParams, StageModificationItem } from './verificationStages.types';

function safeFormatDate(val?: string | null, fallback = 'Recent'): string {
  if (!val) return fallback;
  try {
    const d = new Date(val);
    return isNaN(d.getTime()) ? fallback : d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
  } catch {
    return fallback;
  }
}

function safeAuditHash(checksum?: string | null): string | undefined {
  if (typeof checksum === 'string' && checksum.length >= 8) {
    return `${checksum.slice(0, 4)}...${checksum.slice(-4)}`;
  }
  return undefined;
}

export function buildStagesPart1(params: DynamicStageParams): Record<string, StageDataModel> {
  const rawStages = Array.isArray(params?.rawStages) ? params.rawStages : [];
  const evidence = Array.isArray(params?.evidence) ? params.evidence : [];
  const corrections = Array.isArray(params?.corrections) ? params.corrections : [];
  const { overview, profile, user } = params || {};

  const findRaw = (key: string) => rawStages.find((s) => s && (s.stageKey === key || s.canonicalKey === key));
  const findEvidence = (types: string[]) =>
    evidence
      .filter((e) => e && (types.includes(e.documentType || '') || types.includes(e.type || '')))
      .map((e) => ({
        id: String(e.id || 'doc'),
        name: e.fileName || e.originalFileName || 'document.pdf',
        type: e.documentType || e.type || 'DOCUMENT',
        size: e.formattedFileSize || (e.fileSize ? `${Math.round(e.fileSize / 1024)} KB` : 'Attached'),
        status: e.status || 'SUBMITTED',
        uploadedAt: safeFormatDate(e.uploadedAt, 'Recent'),
        checksum: typeof e.checksum === 'string' ? e.checksum : undefined,
      }));

  const findCorrections = (key: string): StageModificationItem[] =>
    corrections
      .filter((c) => c && c.stageKey === key)
      .map((c) => ({
        fieldKey: String(c.id || c.title || 'mod'),
        fieldName: c.title || 'Required Modification',
        currentValue: c.description || 'Submitted Value',
        requestedChange: c.reviewerNotes || c.description || 'Update required by compliance officer.',
        status: c.status === 'RESOLVED' ? 'RESOLVED' : 'PENDING',
      }));

  // STAGE 1: COMPANY_IDENTITY
  const raw1 = findRaw('COMPANY_IDENTITY');
  const d1 = raw1?.stageDataMap?.formValues || raw1?.stageDataMap || {};
  const status1 = (raw1?.status || 'IN_PROGRESS').toUpperCase() as StageDataModel['status'];
  const ev1 = findEvidence(['DOMAIN_PROOF', 'BUSINESS_REGISTRATION', 'OTHER']);
  const cor1 = findCorrections('COMPANY_IDENTITY');

  const stage1: StageDataModel = {
    stageId: 'stage1',
    canonicalKey: 'COMPANY_IDENTITY',
    stageNumber: 1,
    name: raw1?.stageName || 'Corporate Identity & Brand Nomenclature',
    shortName: '01 Identity',
    category: 'Enterprise Identity',
    description: raw1?.description || 'Validates legal enterprise brand nomenclature, official corporate website, and domain MX records.',
    status: status1 === 'COMPLETED' ? 'COMPLETED' : status1 === 'ACTION_REQUIRED' ? 'ACTION_REQUIRED' : 'UNDER_REVIEW',
    statusLabel: status1 === 'COMPLETED' ? 'Cleared & Verified' : status1 === 'ACTION_REQUIRED' ? 'Modifications Requested' : 'In Review',
    slaText: status1 === 'COMPLETED' ? 'Completed' : 'SLA: < 24 Hours',
    reviewerName: raw1?.reviewerName || (status1 === 'COMPLETED' ? 'Automated Attestation Desk' : 'Compliance Review Desk'),
    reviewerRole: 'Enterprise Identity Verification',
    reviewedAt: raw1?.reviewedAt ? safeFormatDate(raw1.reviewedAt, 'Review Queued') : 'Review Queued',
    reviewDecision: status1 === 'COMPLETED' ? 'APPROVED' : status1 === 'ACTION_REQUIRED' ? 'REQUEST_CHANGES' : 'UNDER_REVIEW',
    reviewNotes: raw1?.reviewNotes || (status1 === 'COMPLETED' ? 'Corporate domain and brand nomenclature verified against registry.' : 'Applicant registration telemetry received. In verification queue.'),
    modificationsRequested: cor1,
    history: [
      { id: 'h1-1', timestamp: safeFormatDate(overview?.submittedAt, 'Recent'), actor: `${user?.name || 'Applicant'}`, action: 'Identity Telemetry Submitted', note: 'Corporate registration data transmitted.' }
    ],
    filledData: {
      legalName: { label: 'Legal Registered Name', value: d1.legalName || profile?.legalName || overview?.companyName || 'Not specified', badge: 'Official Name' },
      tradeName: { label: 'Operating Brand Name', value: d1.tradeName || profile?.displayName || overview?.companyName || 'Not specified' },
      website: { label: 'Official Corporate Website', value: d1.website || profile?.websiteUrl || 'Not specified', isLink: Boolean(d1.website || profile?.websiteUrl), linkUrl: d1.website || profile?.websiteUrl },
      domain: { label: 'Corporate Email Domain', value: d1.domain || (user?.email ? user.email.split('@')[1] : 'domain.com'), badge: 'Domain MX' },
      industry: { label: 'Industry & Sector', value: d1.industry || profile?.industry || 'Enterprise' },
      scale: { label: 'Operating Scale & Headcount', value: d1.scale || profile?.companySize || 'Not specified' },
      mission: { label: 'Corporate Value Proposition', value: d1.mission || profile?.description || 'Corporate workspace account' },
    },
    attachedDocuments: ev1,
    auditHash: safeAuditHash(ev1[0]?.checksum),
  };

  // STAGE 2: BUSINESS_REGISTRATION
  const raw2 = findRaw('BUSINESS_REGISTRATION');
  const d2 = raw2?.stageDataMap?.formValues || raw2?.stageDataMap || {};
  const status2 = (raw2?.status || 'LOCKED').toUpperCase() as StageDataModel['status'];
  const ev2 = findEvidence(['CERTIFICATE_OF_INCORPORATION', 'MEMORANDUM_OF_ASSOCIATION', 'ARTICLES_OF_INCORPORATION']);
  const cor2 = findCorrections('BUSINESS_REGISTRATION');

  const stage2: StageDataModel = {
    stageId: 'stage2',
    canonicalKey: 'BUSINESS_REGISTRATION',
    stageNumber: 2,
    name: raw2?.stageName || 'Business Registration & Incorporation',
    shortName: '02 Registration',
    category: 'Statutory Registration',
    description: raw2?.description || 'Verifies corporate registration number (CIN/LLPIN/Registration No.), incorporation date, and official statutory certificate.',
    status: status2,
    statusLabel: status2 === 'COMPLETED' ? 'Cleared & Verified' : status2 === 'ACTION_REQUIRED' ? 'Modifications Requested' : status2 === 'LOCKED' ? 'Locked • Prerequisite Pending' : 'Under Review',
    slaText: status2 === 'COMPLETED' ? 'Completed' : 'SLA: < 24 Hours',
    reviewerName: raw2?.reviewerName || (status2 === 'COMPLETED' ? 'Statutory Registrar Desk' : 'Compliance Officer'),
    reviewerRole: 'Corporate Registry Division',
    reviewedAt: raw2?.reviewedAt ? safeFormatDate(raw2.reviewedAt, 'In Review') : status2 === 'LOCKED' ? 'Pending Unlock' : 'In Review',
    reviewDecision: status2 === 'COMPLETED' ? 'APPROVED' : status2 === 'ACTION_REQUIRED' ? 'REQUEST_CHANGES' : 'PENDING',
    reviewNotes: raw2?.reviewNotes || (status2 === 'LOCKED' ? 'Complete prior stages to unlock statutory registration review.' : 'Awaiting reviewer evaluation.'),
    modificationsRequested: cor2,
    history: [],
    filledData: {
      legalName: { label: 'Legal Registered Entity', value: d2.legalName || profile?.legalName || overview?.companyName || 'Not specified' },
      regNum: { label: 'Corporate Identification Number (CIN)', value: d2.regNum || profile?.businessRegistrationNumber || 'Not specified', badge: 'National Registry' },
      companyType: { label: 'Corporate Entity Structure', value: d2.companyType || profile?.companyType || 'Private Corporation' },
      incorporationDate: { label: 'Date of Incorporation', value: d2.incorporationDate || (profile?.foundedYear ? String(profile.foundedYear) : 'Registered') },
      issuingAuthority: { label: 'Issuing Statutory Authority', value: d2.issuingAuthority || 'Ministry of Corporate Affairs / Registrar of Companies' },
      jurisdiction: { label: 'Registered Jurisdiction', value: d2.location || profile?.city || 'Headquarters' },
    },
    attachedDocuments: ev2,
    auditHash: safeAuditHash(ev2[0]?.checksum),
  };

  // STAGE 3: TAX_IDENTIFICATION
  const raw3 = findRaw('TAX_IDENTIFICATION');
  const d3 = raw3?.stageDataMap?.formValues || raw3?.stageDataMap || {};
  const status3 = (raw3?.status || 'LOCKED').toUpperCase() as StageDataModel['status'];
  const ev3 = findEvidence(['TAX_REGISTRATION', 'PAN_CARD', 'GSTIN_CERTIFICATE']);
  const cor3 = findCorrections('TAX_IDENTIFICATION');

  const stage3: StageDataModel = {
    stageId: 'stage3',
    canonicalKey: 'TAX_IDENTIFICATION',
    stageNumber: 3,
    name: raw3?.stageName || 'Tax Identification & GSTIN Clearance',
    shortName: '03 Tax Clearance',
    category: 'Fiscal Compliance',
    description: raw3?.description || 'Verifies corporate tax identifiers (GSTIN, Corporate PAN, or W-8/W-9 EIN) and statutory fiscal certificates.',
    status: status3,
    statusLabel: status3 === 'COMPLETED' ? 'Cleared & Verified' : status3 === 'NOT_APPLICABLE' ? 'Not Applicable' : status3 === 'LOCKED' ? 'Locked • Prerequisite Pending' : 'Under Review',
    slaText: status3 === 'COMPLETED' ? 'Completed' : 'SLA: < 36 Hours',
    reviewerName: raw3?.reviewerName || 'Fiscal Governance Desk',
    reviewerRole: 'Platform Tax Compliance',
    reviewedAt: raw3?.reviewedAt ? safeFormatDate(raw3.reviewedAt, 'Queued') : status3 === 'NOT_APPLICABLE' ? 'Exempt' : 'Queued',
    reviewDecision: status3 === 'COMPLETED' ? 'APPROVED' : 'PENDING',
    reviewNotes: raw3?.reviewNotes || (status3 === 'NOT_APPLICABLE' ? 'Stage is marked as not applicable for current entity filing category.' : 'Fiscal document validation.'),
    modificationsRequested: cor3,
    history: [],
    filledData: {
      taxId: { label: 'Corporate Tax ID (GSTIN / EIN / PAN)', value: d3.taxId || profile?.taxId || 'Not specified', badge: 'Tax Registry' },
      jurisdiction: { label: 'Tax Jurisdiction', value: profile?.country || 'India' },
    },
    attachedDocuments: ev3,
  };

  return { stage1, stage2, stage3 };
}
