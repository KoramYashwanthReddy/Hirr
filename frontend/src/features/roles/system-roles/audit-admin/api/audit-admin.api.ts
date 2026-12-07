import { AuditEventPage, AuditLogEntry, TamperProofChainState, ChainVerificationResult } from '../types/audit-admin.types';
import { authFetch, getBrowserAccessToken } from '../../../../../core/auth/session';

interface AuditEventDto {
  eventId: string;
  recordedAt: string;
  action: string;
  actorEmail: string;
  actorRole: string | null;
  targetResourceType: string;
  targetResourceId: string;
  outcome: string;
  integrityHash: string;
}

const headers = (): Record<string, string> => {
  const token = getBrowserAccessToken();
  return { Accept: 'application/json', 'Content-Type': 'application/json',
    ...(token ? { Authorization: `Bearer ${token}` } : {}) };
};

async function data<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await authFetch(path, { ...init, headers: headers() });
  if (!response.ok) throw new Error(`Audit request failed (${response.status})`);
  const body = await response.json();
  if (!body?.data) throw new Error('Audit response is missing data');
  return body.data as T;
}

const toEntry = (event: AuditEventDto): AuditLogEntry => ({
  id: event.eventId,
  timestamp: event.recordedAt,
  action: event.action,
  actorEmail: event.actorEmail,
  actorRole: event.actorRole ?? 'UNKNOWN',
  targetResource: `${event.targetResourceType}: ${event.targetResourceId}`,
  status: event.outcome,
  tamperProofHash: event.integrityHash,
});

export const auditAdminApi = {
  async getAuditLogs(page: number): Promise<AuditEventPage> {
    const result = await data<{ content: AuditEventDto[]; totalElements: number; totalPages: number }>(
      `/api/v1/audit/events?page=${page}&size=20`);
    return { content: result.content.map(toEntry), totalElements: result.totalElements,
      totalPages: result.totalPages };
  },

  async getChainState(): Promise<TamperProofChainState> {
    const result = await data<{ globalLatestHash: string; totalEvents: number; globalCurrentSequence: number }>(
      '/api/v1/audit/summary');
    return { currentRootHash: result.globalLatestHash, totalAuditedEvents: result.totalEvents,
      currentSequence: result.globalCurrentSequence };
  },

  async verifyChainIntegrity(): Promise<ChainVerificationResult> {
    const result = await data<{ status: string; recordsChecked: number; verifiedAt: string;
      latestHash: string | null; mismatchDetails: string | null }>(
      '/api/v1/audit/integrity/verify', { method: 'POST', body: JSON.stringify({ partitionKey: 'GLOBAL' }) });
    return { verified: result.status === 'VERIFIED', blockCount: result.recordsChecked,
      verifiedAt: result.verifiedAt, latestHash: result.latestHash ?? '',
      message: result.mismatchDetails ?? `Integrity check: ${result.status}` };
  },
};
