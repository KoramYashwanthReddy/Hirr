import { featureRequest } from './feature-request.api';
import type {
  TargetingRuleItem, EnvironmentItem, EnvironmentStats,
  FeatureScheduleItem, FeatureDependencyItem,
} from '../types/system-admin-features.types';

export const featureRulesApi = {
  getTargetingRules(featureId: number, environmentId: number): Promise<TargetingRuleItem[]> {
    if (!featureId || !environmentId) return Promise.resolve([]);
    return featureRequest<{ content: TargetingRuleItem[] }>(
      `features/${featureId}/environments/${environmentId}/targeting-rules`
    ).then(page => page.content);
  },
  async archiveTargetingRule(ruleId: number): Promise<boolean> {
    await featureRequest<TargetingRuleItem>(`targeting-rules/${ruleId}/archive`, { method: 'POST' });
    return true;
  },
  getEnvironments: () => featureRequest<{ content: EnvironmentItem[] }>('environments').then(page => page.content),
  getEnvironmentStats: () => featureRequest<EnvironmentStats>('environments/stats'),
  getSchedules(params?: { page?: number; size?: number; status?: string }) {
    const query = new URLSearchParams();
    if (params?.page !== undefined) query.set('page', String(params.page));
    if (params?.size !== undefined) query.set('size', String(params.size));
    if (params?.status && params.status !== 'ALL') query.set('status', params.status);
    return featureRequest<{ content: FeatureScheduleItem[]; totalElements: number }>(`feature-schedules?${query}`);
  },
  async cancelSchedule(id: number, reason?: string): Promise<boolean> {
    await featureRequest<FeatureScheduleItem>(`feature-schedules/${id}/cancel`, {
      method: 'POST', body: JSON.stringify({ reason }),
    });
    return true;
  },
  getDependencies: () => featureRequest<{ content: FeatureDependencyItem[] }>('feature-dependencies').then(page => page.content),
};
