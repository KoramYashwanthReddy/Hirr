import { authFetch } from '../../core/auth/session';
import type {
  EnterprisePipelineBoard,
  PipelineCard,
  PipelineDomainOption,
  PipelineTransitionPayload,
} from './pipeline.types';

function readActiveCompanyId(): string | null {
  try {
    for (const key of ['current_company_id', 'active_company_id', 'company_id']) {
      const v = localStorage.getItem(key);
      if (v && /^\d+$/.test(v.trim())) return v.trim();
    }
  } catch {
    // ignore storage errors
  }
  return null;
}

async function pipelineRequest<T>(path: string, init?: RequestInit): Promise<T> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    'X-Correlation-ID': globalThis.crypto?.randomUUID?.() ?? `pipe-${Date.now()}`,
  };
  const companyId = readActiveCompanyId();
  if (companyId) headers['X-Company-ID'] = companyId;

  const response = await authFetch(`/api/v1/pipelines/${path}`, {
    ...init,
    headers: { ...headers, ...(init?.headers as Record<string, string> | undefined) },
  });
  const body = await response.json().catch(() => null);
  if (!response.ok) {
    throw new Error(body?.message || `Pipeline request failed (${response.status}).`);
  }
  if (body?.data === undefined) throw new Error('Pipeline response payload is missing.');
  return body.data as T;
}

export const enterprisePipelineApi = {
  getDomains: () => pipelineRequest<PipelineDomainOption[]>('domains'),
  getBoard: (params?: { domain?: string; jobId?: number; search?: string; priority?: string }) => {
    const q = new URLSearchParams();
    if (params?.domain) q.set('domain', params.domain);
    if (params?.jobId) q.set('jobId', String(params.jobId));
    if (params?.search) q.set('search', params.search);
    if (params?.priority && params.priority !== 'ALL') q.set('priority', params.priority);
    return pipelineRequest<EnterprisePipelineBoard>(`board?${q}`);
  },
  transition: (payload: PipelineTransitionPayload) =>
    pipelineRequest<PipelineCard>('transition', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};
