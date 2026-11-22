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

export function buildStagesPart2(params: DynamicStageParams): Record<string, StageDataModel> {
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

  // STAGE 4: AUTHORIZED_REPRESENTATIVE / PRIMARY_SIGNATORY
  const raw4 = findRaw('AUTHORIZED_REPRESENTATIVE') || findRaw('PRIMARY_SIGNATORY');
  const d4 = raw4?.stageDataMap?.formValues || raw4?.stageDataMap || {};
  const status4 = (raw4?.status || 'LOCKED').toUpperCase() as StageDataModel['status'];
  const ev4 = findEvidence(['BOARD_RESOLUTION', 'POWER_OF_ATTORNEY', 'AUTHORIZATION_LETTER']);

  const stage4: StageDataModel = {
    stageId: 'stage4',
    canonicalKey: 'AUTHORIZED_REPRESENTATIVE',
    stageNumber: 4,
    name: raw4?.stageName || 'Primary Signatory & Governance Identity',
    shortName: '04 Signatory',
    category: 'Governance & Authority',
    description: raw4?.description || 'Attests designated workspace administrator authority, corporate governance role, and signatory identity.',
    status: status4,
    statusLabel: status4 === 'COMPLETED' ? 'Cleared & Authenticated' : status4 === 'LOCKED' ? 'Locked • Prerequisite Pending' : 'In Review',
    slaText: status4 === 'COMPLETED' ? 'Completed' : 'SLA: < 24 Hours',
    reviewerName: raw4?.reviewerName || (status4 === 'COMPLETED' ? 'Platform Governance Engine' : 'Governance Attestation Unit'),
    reviewerRole: 'Executive Verification Desk',
    reviewedAt: raw4?.reviewedAt ? safeFormatDate(raw4.reviewedAt, 'Queued') : status4 === 'LOCKED' ? 'Pending Unlock' : 'Queued',
    reviewDecision: status4 === 'COMPLETED' ? 'APPROVED' : 'PENDING',
    reviewNotes: raw4?.reviewNotes || (status4 === 'COMPLETED' ? 'Primary signatory credentials confirmed.' : 'Awaiting reviewer evaluation.'),
    modificationsRequested: findCorrections('AUTHORIZED_REPRESENTATIVE'),
    history: [],
    filledData: {
      adminName: { label: 'Primary Workspace Administrator', value: d4.adminName || user?.name || 'Administrator', badge: user?.role || 'Company Owner' },
      adminEmail: { label: 'Corporate Work Email', value: d4.adminEmail || user?.email || 'admin@company.com', badge: 'Verified Email' },
      adminPhone: { label: 'Authorized Contact Phone', value: d4.adminPhone || profile?.contactPhone || 'Registered' },
      governanceRole: { label: 'Corporate Authority Scope', value: user?.role ? user.role.replace(/_/g, ' ') : 'Workspace Administrator' },
    },
    attachedDocuments: ev4,
  };

  // STAGE 5: BUSINESS_ADDRESS / BUSINESS_PREMISES
  const raw5 = findRaw('BUSINESS_ADDRESS') || findRaw('OPERATIONAL_PREMISES');
  const d5 = raw5?.stageDataMap?.formValues || raw5?.stageDataMap || {};
  const status5 = (raw5?.status || 'LOCKED').toUpperCase() as StageDataModel['status'];
  const ev5 = findEvidence(['UTILITY_BILL', 'LEASE_AGREEMENT', 'PROOF_OF_BUSINESS_ADDRESS']);

  const stage5: StageDataModel = {
    stageId: 'stage5',
    canonicalKey: 'BUSINESS_ADDRESS',
    stageNumber: 5,
    name: raw5?.stageName || 'Registered Operating Premises & Facility Proof',
    shortName: '05 Premises Proof',
    category: 'Physical Presence',
    description: raw5?.description || 'Confirms registered headquarters physical office location, utility/lease agreements, and geographic nexus.',
    status: status5,
    statusLabel: status5 === 'COMPLETED' ? 'Cleared & Verified' : status5 === 'LOCKED' ? 'Locked • Prerequisite Pending' : 'Under Review',
    slaText: status5 === 'COMPLETED' ? 'Completed' : 'SLA: < 24 Hours',
    reviewerName: raw5?.reviewerName || 'Physical Inspection Desk',
    reviewerRole: 'Premises Verification Unit',
    reviewedAt: raw5?.reviewedAt ? safeFormatDate(raw5.reviewedAt, 'Queued') : status5 === 'LOCKED' ? 'Pending Unlock' : 'Queued',
    reviewDecision: status5 === 'COMPLETED' ? 'APPROVED' : 'PENDING',
    reviewNotes: raw5?.reviewNotes || (status5 === 'LOCKED' ? 'Complete prior stages to unlock premises verification.' : 'Address validation pending.'),
    modificationsRequested: findCorrections('BUSINESS_ADDRESS'),
    history: [],
    filledData: {
      registeredAddress: { label: 'Registered Operating Address', value: d5.address || profile?.businessAddress || (profile?.city ? `${profile.city}, ${profile.stateOrRegion || ''} ${profile.country || ''}`.trim() : 'Registered Address') },
      city: { label: 'Headquarters City & Jurisdiction', value: profile?.city || 'Headquarters' },
    },
    attachedDocuments: ev5,
    auditHash: safeAuditHash(ev5[0]?.checksum),
  };

  // STAGE 6: FINAL_REVIEW / DECISION_ACTIVATION
  const raw6 = findRaw('FINAL_REVIEW') || findRaw('DECISION_ACTIVATION');
  const status6 = (raw6?.status || 'LOCKED').toUpperCase() as StageDataModel['status'];

  const stage6: StageDataModel = {
    stageId: 'stage6',
    canonicalKey: 'FINAL_REVIEW',
    stageNumber: 6,
    name: raw6?.stageName || 'Super Admin Final Approval & Commercial License',
    shortName: '06 Commercial License',
    category: 'Platform Activation',
    description: raw6?.description || 'Final executive clearance authority. Unlocks corporate recruitment pipeline and official commercial license.',
    status: status6,
    statusLabel: status6 === 'COMPLETED' ? 'Cleared & Active' : status6 === 'LOCKED' ? 'Pending Prior Clearances' : 'In Final Review',
    slaText: 'Estimated: < 48h',
    reviewerName: raw6?.reviewerName || 'HirrApp Super Admin Adjudication Board',
    reviewerRole: 'Executive Platform Governance',
    reviewedAt: raw6?.reviewedAt ? safeFormatDate(raw6.reviewedAt, 'Pending Completion of Prior Stages') : 'Pending Completion of Prior Stages',
    reviewDecision: status6 === 'COMPLETED' ? 'APPROVED' : 'PENDING',
    reviewNotes: raw6?.reviewNotes || 'Final platform activation is queued. Once prior stages are cleared, commercial license will be provisioned.',
    modificationsRequested: findCorrections('FINAL_REVIEW'),
    history: [],
    filledData: {
      caseNumber: { label: 'Platform Compliance Case Reference', value: overview?.caseNumber || 'Active Case', badge: 'Active Dossier' },
      verificationStatus: { label: 'Verification Status', value: overview?.status || 'SUBMITTED' },
      priority: { label: 'Compliance Priority', value: overview?.priority || 'Standard' },
    },
    attachedDocuments: [],
  };

  return { stage4, stage5, stage6 };
}
