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
  stageId: 'stage1' | 'stage2' | 'stage3' | 'stage4' | 'stage5' | 'stage6';
  canonicalKey: string;
  stageNumber: number;
  name: string;
  shortName: string;
  category: string;
  description: string;
  status: 'COMPLETED' | 'UNDER_REVIEW' | 'ACTION_REQUIRED' | 'PENDING' | 'LOCKED';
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
  attachedDocuments?: Array<{ id: string; name: string; type: string; size: string; status: string; uploadedAt: string }>;
}

export interface StageContext {
  adminName: string;
  adminEmail: string;
  adminPhone: string;
  legalName: string;
  brandName: string;
  website: string;
  companyType: string;
  industry: string;
  companySize: string;
  location: string;
  taxId: string;
  regNum: string;
  description: string;
}
