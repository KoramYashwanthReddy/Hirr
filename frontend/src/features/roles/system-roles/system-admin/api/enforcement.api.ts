import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import type {
  DecisionComparison,
  DiscrepancyLifecycleState,
  DomainAdapter,
  EnforcementDiscrepancy,
  EnforcementMode,
  EnforcementModeConfig,
  EnforcementOverview,
  EnforcementPoint,
  ModeTransitionPreview,
  ParityCoverageReport,
  Phase08ReadinessReport,
  PolicyConsumer,
} from '../types/enforcement.types';

export class EnforcementApiError extends Error {
  constructor(
    message: string,
    public readonly status: number,
    public readonly code?: string,
  ) {
    super(message);
    this.name = 'EnforcementApiError';
  }
}

async function unwrap<T>(response: Response | null): Promise<T> {
  if (!response) {
    throw new EnforcementApiError('Network error communicating with enforcement API', 0, 'NETWORK_ERROR');
  }
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new EnforcementApiError(
      body?.message || `Enforcement request failed (${response.status})`,
      response.status,
      body?.code,
    );
  }
  return (body?.data ?? body) as T;
}

async function requestJson<T>(url: string, init: RequestInit = {}, tenantId?: string | null): Promise<T> {
  const baseHeaders = await ensureAdminAuthHeaders();
  const correlationId = globalThis.crypto?.randomUUID?.() ?? `corr-${Date.now()}`;
  const headers: Record<string, string> = {
    ...baseHeaders,
    'X-Correlation-ID': correlationId,
    ...(tenantId ? { 'X-Company-ID': tenantId } : {}),
  };
  return unwrap<T>(await adminFetch(url, headers, init));
}

export const enforcementApi = {
  getOverview: (signal?: AbortSignal) =>
    requestJson<EnforcementOverview>('/api/v1/iam/enforcement/overview', { signal }),

  getAdapters: (signal?: AbortSignal) =>
    requestJson<DomainAdapter[]>('/api/v1/iam/domain-adapters', { signal }),

  validateAdapter: (adapterId: string) =>
    requestJson<DomainAdapter>(`/api/v1/iam/domain-adapters/${encodeURIComponent(adapterId)}/validate-compatibility`, { method: 'POST' }),

  suspendAdapter: (adapterId: string, reason: string) =>
    requestJson<DomainAdapter>(`/api/v1/iam/domain-adapters/${encodeURIComponent(adapterId)}/suspend`, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    }),

  getPoints: (domainId?: string, signal?: AbortSignal) =>
    requestJson<EnforcementPoint[]>(`/api/v1/iam/enforcement/points${domainId ? `?domainId=${encodeURIComponent(domainId)}` : ''}`, { signal }),

  getConsumers: (signal?: AbortSignal) =>
    requestJson<PolicyConsumer[]>('/api/v1/iam/policy-consumers', { signal }),

  reconcileConsumer: (consumerId: string, tenantId?: number) =>
    requestJson<PolicyConsumer>(`/api/v1/iam/policy-consumers/${encodeURIComponent(consumerId)}/reconcile${tenantId ? `?tenantId=${tenantId}` : ''}`, { method: 'POST' }),

  getModes: (domainId?: string, tenantId?: string | null, signal?: AbortSignal) => {
    const params = new URLSearchParams();
    if (domainId) params.set('domainId', domainId);
    if (tenantId) params.set('tenantId', tenantId);
    const qs = params.toString();
    return requestJson<{ supportedModes: EnforcementMode[]; configurations: EnforcementModeConfig[] }>(
      `/api/v1/iam/enforcement/modes${qs ? `?${qs}` : ''}`, { signal }, tenantId);
  },

  previewModeTransition: (payload: Record<string, unknown>) =>
    requestJson<ModeTransitionPreview>('/api/v1/iam/enforcement/modes/preview', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  transitionMode: (payload: Record<string, unknown>) =>
    requestJson<EnforcementModeConfig>('/api/v1/iam/enforcement/modes/transition', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  emergencyRestrict: (payload: Record<string, unknown>) =>
    requestJson<EnforcementModeConfig>('/api/v1/iam/enforcement/modes/emergency-restrict', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  getParityOverview: (domainId?: string, tenantId?: string | null, signal?: AbortSignal) => {
    const params = new URLSearchParams();
    if (domainId) params.set('domainId', domainId);
    if (tenantId) params.set('tenantId', tenantId);
    const qs = params.toString();
    return requestJson<{ coverage: ParityCoverageReport; recentComparisons: DecisionComparison[] }>(
      `/api/v1/iam/decision-parity/overview${qs ? `?${qs}` : ''}`, { signal }, tenantId);
  },

  reproduceComparison: (comparisonId: string) =>
    requestJson<Record<string, unknown>>(`/api/v1/iam/decision-parity/comparisons/${encodeURIComponent(comparisonId)}/reproduce`, { method: 'POST' }),

  getDiscrepancies: (domainId?: string, tenantId?: string | null, signal?: AbortSignal) => {
    const params = new URLSearchParams();
    if (domainId) params.set('domainId', domainId);
    if (tenantId) params.set('tenantId', tenantId);
    const qs = params.toString();
    return requestJson<EnforcementDiscrepancy[]>(`/api/v1/iam/enforcement-discrepancies${qs ? `?${qs}` : ''}`, { signal }, tenantId);
  },

  updateDiscrepancyStatus: (id: string, nextState: DiscrepancyLifecycleState, remediationEvidence: string) =>
    requestJson<EnforcementDiscrepancy>(`/api/v1/iam/enforcement-discrepancies/${encodeURIComponent(id)}/status`, {
      method: 'POST',
      body: JSON.stringify({ nextState, remediationEvidence }),
    }),

  getPhase08Readiness: (signal?: AbortSignal) =>
    requestJson<Phase08ReadinessReport>('/api/v1/iam/enforcement/readiness/phase-08', { signal }),

  triggerVerificationRun: (scope: string, domainId?: string) =>
    requestJson<Record<string, unknown>>(
      `/api/v1/iam/enforcement/verification-runs?scope=${encodeURIComponent(scope)}${domainId ? `&domainId=${encodeURIComponent(domainId)}` : ''}`,
      { method: 'POST' }),
};
