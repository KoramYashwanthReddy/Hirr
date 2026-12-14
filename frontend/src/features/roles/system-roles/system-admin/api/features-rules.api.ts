import { featureRequest } from './feature-request.api';
import type {
  TargetingRuleItem, EnvironmentItem, EnvironmentStats,
  FeatureScheduleItem, FeatureDependencyItem,
} from '../types/system-admin-features.types';
import type {
  CreateTargetingRulePayload, TargetingEvaluationResult,
  CreateEnvironmentPayload, FeatureEnvironmentConfigItem,
  FeatureScheduleStats, CreateFeatureSchedulePayload, FeatureScheduleHistoryItem,
  FeatureDependencyStats, DependencyValidationResult,
  DependencyEvaluationPreview, FeatureDependencyHistoryItem,
} from '../types/system-admin-features-extra.types';

export const featureRulesApi = {
  getTargetingRules(featureId: number, environmentId: number): Promise<TargetingRuleItem[]> {
    if (!featureId || !environmentId) return Promise.resolve([]);
    return featureRequest<{ content: TargetingRuleItem[] }>(
      `features/${featureId}/environments/${environmentId}/targeting-rules`
    ).then(page => page.content);
  },
  createTargetingRule: (featureId: number, envId: number, payload: CreateTargetingRulePayload) =>
    featureRequest<TargetingRuleItem>(`features/${featureId}/environments/${envId}/targeting-rules`, {
      method: 'POST', body: JSON.stringify(payload),
    }),
  updateTargetingRule: (ruleId: number, payload: Partial<CreateTargetingRulePayload>) =>
    featureRequest<TargetingRuleItem>(`targeting-rules/${ruleId}`, {
      method: 'PUT', body: JSON.stringify(payload),
    }),
  updateTargetingRuleStatus: (ruleId: number, status: 'ACTIVE' | 'INACTIVE') =>
    featureRequest<TargetingRuleItem>(`targeting-rules/${ruleId}/status`, {
      method: 'PATCH', body: JSON.stringify({ status }),
    }),
  async archiveTargetingRule(ruleId: number): Promise<boolean> {
    await featureRequest<TargetingRuleItem>(`targeting-rules/${ruleId}/archive`, { method: 'POST' });
    return true;
  },
  previewTargeting: (featureId: number, envId: number, payload: { companyId?: number; userId?: number; role?: string }) =>
    featureRequest<TargetingEvaluationResult>(`features/${featureId}/environments/${envId}/targeting-preview`, {
      method: 'POST', body: JSON.stringify(payload),
    }),
  getEnvironments(params?: { search?: string; status?: string; size?: number }): Promise<EnvironmentItem[]> {
    const q = new URLSearchParams();
    if (params?.search) q.set('search', params.search);
    if (params?.status && params.status !== 'ALL') q.set('status', params.status);
    if (params?.size) q.set('size', String(params.size));
    return featureRequest<{ content: EnvironmentItem[] }>(`environments?${q}`).then(p => p.content);
  },
  getEnvironmentStats: () => featureRequest<EnvironmentStats>('environments/stats'),
  createEnvironment: (payload: CreateEnvironmentPayload) =>
    featureRequest<EnvironmentItem>('environments', { method: 'POST', body: JSON.stringify(payload) }),
  archiveEnvironment: (id: number) =>
    featureRequest<EnvironmentItem>(`environments/${id}/archive`, { method: 'POST' }),
  getEnvironmentFeatures: (envId: number, search?: string) => {
    const q = new URLSearchParams({ size: '100' });
    if (search) q.set('search', search);
    return featureRequest<{ content: FeatureEnvironmentConfigItem[] }>(`environments/${envId}/features?${q}`);
  },
  toggleEnvironmentFeature: (envId: number, featureId: number, enabled: boolean) =>
    featureRequest<FeatureEnvironmentConfigItem>(`environments/${envId}/features/${featureId}`, {
      method: 'PATCH', body: JSON.stringify({ enabled }),
    }),
  getSchedules(params?: { page?: number; size?: number; status?: string; operationType?: string; search?: string }) {
    const query = new URLSearchParams();
    if (params?.page !== undefined) query.set('page', String(params.page));
    if (params?.size !== undefined) query.set('size', String(params.size));
    if (params?.status && params.status !== 'ALL') query.set('status', params.status);
    if (params?.operationType && params.operationType !== 'ALL') query.set('operationType', params.operationType);
    if (params?.search) query.set('search', params.search);
    return featureRequest<{ content: FeatureScheduleItem[]; totalElements: number }>(`feature-schedules?${query}`);
  },
  getScheduleStats: () => featureRequest<FeatureScheduleStats>('feature-schedules/summary'),
  getSchedule: (id: number) => featureRequest<FeatureScheduleItem>(`feature-schedules/${id}`),
  createSchedule: (payload: CreateFeatureSchedulePayload) =>
    featureRequest<FeatureScheduleItem>('feature-schedules', { method: 'POST', body: JSON.stringify(payload) }),
  updateSchedule: (id: number, payload: Partial<CreateFeatureSchedulePayload>) =>
    featureRequest<FeatureScheduleItem>(`feature-schedules/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  async cancelSchedule(id: number, reason?: string): Promise<boolean> {
    await featureRequest<FeatureScheduleItem>(`feature-schedules/${id}/cancel`, {
      method: 'POST', body: JSON.stringify({ reason }),
    });
    return true;
  },
  retrySchedule: (id: number) =>
    featureRequest<FeatureScheduleItem>(`feature-schedules/${id}/retry`, { method: 'POST' }),
  getScheduleHistory: (id: number) =>
    featureRequest<FeatureScheduleHistoryItem[]>(`feature-schedules/${id}/history`),
  getDependencies(params?: { page?: number; size?: number; search?: string; status?: string }) {
    const q = new URLSearchParams();
    if (params?.page !== undefined) q.set('page', String(params.page));
    if (params?.size !== undefined) q.set('size', String(params.size));
    if (params?.search) q.set('search', params.search);
    if (params?.status && params.status !== 'ALL') q.set('status', params.status);
    return featureRequest<{ content: FeatureDependencyItem[]; totalElements: number }>(`feature-dependencies?${q}`)
      .then(page => page.content);
  },
  getDependencyStats: () => featureRequest<FeatureDependencyStats>('feature-dependencies/summary'),
  createDependency: (payload: { dependentFlagId: number; requiredFlagId: number; description?: string }) =>
    featureRequest<FeatureDependencyItem>('feature-dependencies', { method: 'POST', body: JSON.stringify(payload) }),
  updateDependency: (id: number, payload: { description?: string }) =>
    featureRequest<FeatureDependencyItem>(`feature-dependencies/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deactivateDependency: (id: number) =>
    featureRequest<FeatureDependencyItem>(`feature-dependencies/${id}/deactivate`, { method: 'POST' }),
  deleteDependency: (id: number, permanent = false) =>
    featureRequest<void>(`feature-dependencies/${id}?permanent=${permanent}`, { method: 'DELETE' }),
  validateDependency: (dependentFlagId: number, requiredFlagId: number) =>
    featureRequest<DependencyValidationResult>('feature-dependencies/validate', {
      method: 'POST', body: JSON.stringify({ dependentFlagId, requiredFlagId }),
    }),
  previewDependencyEvaluation: (featureId: number) =>
    featureRequest<DependencyEvaluationPreview>(`feature-dependencies/features/${featureId}/preview`),
  getDependencyHistory: (id: number) =>
    featureRequest<FeatureDependencyHistoryItem[]>(`feature-dependencies/${id}/history`),
};
