import { featureRequest } from './feature-request.api';
import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import type {
  DiagnosticEvaluationRequest,
  FeatureEvaluationResult,
  FeatureAuditItem,
  FeatureAnalyticsSummary,
  EvaluationTimeSeriesPoint,
} from '../types/system-admin-features.types';
import type {
  FeatureAuditStats,
  FeatureAuditVerifyIntegrity,
  FeatureAuditDetail,
  FeatureAnalyticsHealth,
  TopFeatureMetric,
  EvaluationEventItem,
  DependencyFailureAnalytics,
  EvaluationErrorAnalytics,
} from '../types/system-admin-features-diag.types';

const buildTimeRangeParams = (environmentKey?: string, start?: string) => {
  const q = new URLSearchParams();
  if (environmentKey && environmentKey !== 'ALL') q.set('environmentKey', environmentKey);
  if (start) q.set('start', start);
  return q.toString();
};

export const featureDiagnosticsApi = {
  evaluateDiagnostic: (request: DiagnosticEvaluationRequest) =>
    featureRequest<FeatureEvaluationResult>('features/evaluation/diagnostics', {
      method: 'POST',
      body: JSON.stringify(request),
    }),

  getAuditLogs(params?: {
    page?: number; size?: number; search?: string; category?: string;
    outcome?: string; resourceType?: string; securityOnly?: boolean;
  }) {
    const q = new URLSearchParams();
    if (params?.page !== undefined) q.set('page', String(params.page));
    if (params?.size !== undefined) q.set('size', String(params.size));
    if (params?.search) q.set('search', params.search);
    if (params?.category && params.category !== 'ALL') q.set('category', params.category);
    if (params?.outcome && params.outcome !== 'ALL') q.set('outcome', params.outcome);
    if (params?.resourceType && params.resourceType !== 'ALL') q.set('resourceType', params.resourceType);
    if (params?.securityOnly) q.set('securityOnly', 'true');
    return featureRequest<{ content: FeatureAuditItem[]; totalElements: number }>(`feature-audit?${q}`);
  },

  getAuditStats: () => featureRequest<FeatureAuditStats>('feature-audit/stats'),
  getAuditDetail: (id: number) => featureRequest<FeatureAuditDetail>(`feature-audit/${id}`),
  verifyAuditIntegrity: () =>
    featureRequest<FeatureAuditVerifyIntegrity>('feature-audit/verify-integrity', { method: 'POST' }),

  async exportAuditCsv(params?: { search?: string; category?: string; outcome?: string }): Promise<string> {
    const headers = await ensureAdminAuthHeaders();
    const q = new URLSearchParams();
    if (params?.search) q.set('search', params.search);
    if (params?.category && params.category !== 'ALL') q.set('category', params.category);
    if (params?.outcome && params.outcome !== 'ALL') q.set('outcome', params.outcome);
    const res = await adminFetch(`/api/v1/system-roles/feature-audit/export?${q}`, headers);
    if (!res?.ok) throw new Error('Failed to export audit CSV.');
    return res.text();
  },

  getAnalyticsSummary: (environmentKey?: string, start?: string) =>
    featureRequest<FeatureAnalyticsSummary>(`feature-analytics/summary?${buildTimeRangeParams(environmentKey, start)}`),

  getTimeSeries: (environmentKey?: string, start?: string) =>
    featureRequest<EvaluationTimeSeriesPoint[]>(`feature-analytics/timeseries?${buildTimeRangeParams(environmentKey, start)}`),

  getAnalyticsHealth: () => featureRequest<FeatureAnalyticsHealth>('feature-analytics/health'),

  getTopFeatures: (environmentKey?: string, start?: string) =>
    featureRequest<TopFeatureMetric[]>(`feature-analytics/top-features?${buildTimeRangeParams(environmentKey, start)}`),

  getDependencyFailures: (environmentKey?: string, start?: string) =>
    featureRequest<DependencyFailureAnalytics>(`feature-analytics/dependencies?${buildTimeRangeParams(environmentKey, start)}`),

  getErrorAnalytics: (environmentKey?: string, start?: string) =>
    featureRequest<EvaluationErrorAnalytics>(`feature-analytics/errors?${buildTimeRangeParams(environmentKey, start)}`),

  getRecentEvaluationEvents: (environmentKey?: string) => {
    const q = new URLSearchParams({ size: '15' });
    if (environmentKey && environmentKey !== 'ALL') q.set('environmentKey', environmentKey);
    return featureRequest<EvaluationEventItem[]>(`feature-analytics/events?${q}`).catch(() => []);
  },
};
