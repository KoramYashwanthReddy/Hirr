export interface StageHistoryItem {
  id: string;
  timestamp: string;
  actor: string;
  action: string;
  note: string;
  badge?: string;
}

export interface StageModificationItem {
  fieldKey: string;
  fieldName: string;
  currentValue: string;
  requestedChange: string;
  status: 'PENDING' | 'RESOLVED';
}

export interface StageDataModel {
  stageId: string;
  canonicalKey: string;
  stageNumber: number;
  name: string;
  shortName: string;
  category: string;
  description: string;
  status: 'COMPLETED' | 'UNDER_REVIEW' | 'ACTION_REQUIRED' | 'PENDING' | 'LOCKED' | 'NOT_APPLICABLE' | 'IN_PROGRESS' | 'SUBMITTED';
  statusLabel: string;
  slaText: string;
  reviewerName: string;
  reviewerRole: string;
  reviewedAt: string;
  reviewDecision: 'APPROVED' | 'REQUEST_CHANGES' | 'UNDER_REVIEW' | 'PENDING';
  reviewNotes: string;
  modificationsRequested?: StageModificationItem[];
  companyResponse?: string;
  companyResponseAt?: string;
  history: StageHistoryItem[];
  filledData: Record<string, { label: string; value: string; isSensitive?: boolean; badge?: string; isLink?: boolean; linkUrl?: string }>;
  attachedDocuments?: Array<{ id: string; name: string; type: string; size: string; status: string; uploadedAt: string; checksum?: string }>;
  auditHash?: string;
}

export interface DynamicStageParams {
  rawStages?: any[];
  overview?: any | null;
  evidence?: any[];
  corrections?: any[];
  profile?: any | null;
  user?: { name?: string; email?: string; role?: string } | null;
  savedDossier?: any | null;
}
