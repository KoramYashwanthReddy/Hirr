export interface AuditLogEntry {
  id: string;
  timestamp: string;
  action: string;
  actorEmail: string;
  actorRole: string;
  targetResource: string;
  status: 'SUCCESS' | 'FAILURE' | 'SECURITY_CHALLENGE';
  tamperProofHash: string;
  ipAddress: string;
}

export interface TamperProofChainState {
  currentRootHash: string;
  previousBlockHash: string;
  isChainIntact: boolean;
  totalAuditedEvents: number;
  lastAttestationTimestamp: string;
  cryptographicSeal: string;
}

export interface ChainVerificationResult {
  verified: boolean;
  blockCount: number;
  verifiedAt: string;
  proofSignature: string;
  message: string;
}
