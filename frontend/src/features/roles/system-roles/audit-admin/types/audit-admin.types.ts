export interface AuditLogEntry {
  id: string;
  timestamp: string;
  action: string;
  actorEmail: string;
  actorRole: string;
  targetResource: string;
  status: string;
  tamperProofHash: string;
}

export interface AuditEventPage {
  content: AuditLogEntry[];
  totalElements: number;
  totalPages: number;
}

export interface TamperProofChainState {
  currentRootHash: string;
  totalAuditedEvents: number;
  currentSequence: number;
}

export interface ChainVerificationResult {
  verified: boolean;
  blockCount: number;
  verifiedAt: string;
  latestHash: string;
  message: string;
}
