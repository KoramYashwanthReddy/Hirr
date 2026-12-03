import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  DiagnosticEvaluationRequest,
  FeatureEvaluationResult,
  FeatureAuditItem,
  FeatureAnalyticsSummary,
  EvaluationTimeSeriesPoint,
} from '../types/system-admin-features.types';

export const featureDiagnosticsApi = {
  async evaluateDiagnostic(request: DiagnosticEvaluationRequest): Promise<FeatureEvaluationResult | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/features/evaluation/diagnostics', headers, {
        method: 'POST',
        body: JSON.stringify(request),
      });
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // fallback
    }
    return null;
  },

  async getAuditLogs(params?: {
    page?: number;
    size?: number;
    search?: string;
    category?: string;
    outcome?: string;
  }): Promise<{ content: FeatureAuditItem[]; totalElements: number }> {
    const headers = await ensureAdminAuthHeaders();
    const q = new URLSearchParams();
    if (params?.page !== undefined) q.set('page', String(params.page));
    if (params?.size !== undefined) q.set('size', String(params.size));
    if (params?.search) q.set('search', params.search);
    if (params?.category && params.category !== 'ALL') q.set('category', params.category);
    if (params?.outcome && params.outcome !== 'ALL') q.set('outcome', params.outcome);

    try {
      const res = await adminFetch(`/api/v1/system-roles/feature-audit?${q.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (data?.content) return { content: data.content, totalElements: data.totalElements ?? data.content.length };
        if (Array.isArray(data)) return { content: data, totalElements: data.length };
      }
    } catch {
      // fallback
    }
    return { content: [], totalElements: 0 };
  },

  async getAnalyticsSummary(environmentKey?: string): Promise<FeatureAnalyticsSummary | null> {
    const headers = await ensureAdminAuthHeaders();
    const q = new URLSearchParams();
    if (environmentKey && environmentKey !== 'ALL') q.set('environmentKey', environmentKey);

    try {
      const res = await adminFetch(`/api/v1/system-roles/feature-analytics/summary?${q.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // fallback
    }
    return null;
  },

  async getTimeSeries(environmentKey?: string): Promise<EvaluationTimeSeriesPoint[]> {
    const headers = await ensureAdminAuthHeaders();
    const q = new URLSearchParams();
    if (environmentKey && environmentKey !== 'ALL') q.set('environmentKey', environmentKey);

    try {
      const res = await adminFetch(`/api/v1/system-roles/feature-analytics/timeseries?${q.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        if (Array.isArray(list)) return list;
      }
    } catch {
      // fallback
    }
    return [];
  },
};
