import { featureRequest } from './feature-request.api';
import type {
  RolloutItem, RolloutStats, CreateRolloutPayload,
  CompanyOverrideItem, CompanyOverrideStats, CreateCompanyOverridePayload,
} from '../types/system-admin-features.types';
import type {
  UpdateRolloutPayload, RolloutPreviewResult,
  CompanyOverrideHistoryItem, CompanyEffectiveFeatureResult,
} from '../types/system-admin-features-extra.types';

export const featureRolloutsApi = {
  getRollouts(params?: {
    page?: number; size?: number; search?: string; status?: string; rolloutUnit?: string;
  }) {
    const query = new URLSearchParams();
    if (params?.page !== undefined) query.set('page', String(params.page));
    if (params?.size !== undefined) query.set('size', String(params.size));
    if (params?.search) query.set('search', params.search);
    if (params?.status && params.status !== 'ALL') query.set('status', params.status);
    if (params?.rolloutUnit && params.rolloutUnit !== 'ALL') query.set('rolloutUnit', params.rolloutUnit);
    return featureRequest<{ content: RolloutItem[]; totalElements: number }>(`rollouts?${query}`);
  },
  getRolloutStats: () => featureRequest<RolloutStats>('rollouts/stats'),
  getRollout: (id: number) => featureRequest<RolloutItem>(`rollouts/${id}`),
  createRollout: (payload: CreateRolloutPayload) =>
    featureRequest<RolloutItem>('rollouts', { method: 'POST', body: JSON.stringify(payload) }),
  updateRollout: (id: number, payload: UpdateRolloutPayload) =>
    featureRequest<RolloutItem>(`rollouts/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  async updateRolloutStatus(
    id: number,
    action: 'activate' | 'pause' | 'resume' | 'stop' | 'archive'
  ): Promise<boolean> {
    await featureRequest<RolloutItem>(`rollouts/${id}/${action}`, { method: 'POST' });
    return true;
  },
  previewRollout: (id: number, payload: { subjectId: string; rolloutUnit?: RolloutItem['rolloutUnit'] }) =>
    featureRequest<RolloutPreviewResult>(`rollouts/${id}/preview`, {
      method: 'POST', body: JSON.stringify(payload),
    }),
  getCompanyOverrides(params?: {
    page?: number; size?: number; search?: string; status?: string;
    companyId?: number; featureFlagId?: number; overrideType?: string;
  }) {
    const query = new URLSearchParams();
    if (params?.page !== undefined) query.set('page', String(params.page));
    if (params?.size !== undefined) query.set('size', String(params.size));
    if (params?.search) query.set('search', params.search);
    if (params?.status && params.status !== 'ALL') query.set('status', params.status);
    if (params?.companyId) query.set('companyId', String(params.companyId));
    if (params?.featureFlagId) query.set('featureFlagId', String(params.featureFlagId));
    if (params?.overrideType && params.overrideType !== 'ALL') query.set('overrideType', params.overrideType);
    return featureRequest<{ content: CompanyOverrideItem[]; totalElements: number }>(`company-overrides?${query}`);
  },
  getCompanyOverrideStats: () => featureRequest<CompanyOverrideStats>('company-overrides/summary'),
  getCompanyOverride: (id: number) => featureRequest<CompanyOverrideItem>(`company-overrides/${id}`),
  createCompanyOverride: (payload: CreateCompanyOverridePayload) =>
    featureRequest<CompanyOverrideItem>('company-overrides', { method: 'POST', body: JSON.stringify(payload) }),
  updateCompanyOverride: (id: number, payload: Partial<CreateCompanyOverridePayload>) =>
    featureRequest<CompanyOverrideItem>(`company-overrides/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  async revokeCompanyOverride(id: number, reason?: string): Promise<boolean> {
    await featureRequest<CompanyOverrideItem>(`company-overrides/${id}/revoke`, {
      method: 'POST', body: JSON.stringify({ reason }),
    });
    return true;
  },
  getCompanyOverrideHistory: (id: number) =>
    featureRequest<CompanyOverrideHistoryItem[]>(`company-overrides/${id}/history`),
  checkCompanyEffectiveFeature: (companyId: number, featureKey: string) =>
    featureRequest<CompanyEffectiveFeatureResult>(
      `company-overrides/companies/${companyId}/features/${encodeURIComponent(featureKey)}/effective`
    ),
};
