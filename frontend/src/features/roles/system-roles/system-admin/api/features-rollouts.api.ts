import { featureRequest } from './feature-request.api';
import type {
  RolloutItem, RolloutStats, CreateRolloutPayload,
  CompanyOverrideItem, CompanyOverrideStats, CreateCompanyOverridePayload,
} from '../types/system-admin-features.types';

export const featureRolloutsApi = {
  getRollouts(params?: { page?: number; size?: number; search?: string; status?: string }) {
    const query = new URLSearchParams();
    if (params?.page !== undefined) query.set('page', String(params.page));
    if (params?.size !== undefined) query.set('size', String(params.size));
    if (params?.search) query.set('search', params.search);
    if (params?.status && params.status !== 'ALL') query.set('status', params.status);
    return featureRequest<{ content: RolloutItem[]; totalElements: number }>(`rollouts?${query}`);
  },
  getRolloutStats: () => featureRequest<RolloutStats>('rollouts/stats'),
  createRollout: (payload: CreateRolloutPayload) => featureRequest<RolloutItem>('rollouts', {
    method: 'POST', body: JSON.stringify(payload),
  }),
  async updateRolloutStatus(id: number, action: 'activate' | 'pause' | 'resume' | 'stop'): Promise<boolean> {
    await featureRequest<RolloutItem>(`rollouts/${id}/${action}`, { method: 'POST' });
    return true;
  },
  getCompanyOverrides(params?: { page?: number; size?: number; search?: string; status?: string }) {
    const query = new URLSearchParams();
    if (params?.page !== undefined) query.set('page', String(params.page));
    if (params?.size !== undefined) query.set('size', String(params.size));
    if (params?.search) query.set('search', params.search);
    if (params?.status && params.status !== 'ALL') query.set('status', params.status);
    return featureRequest<{ content: CompanyOverrideItem[]; totalElements: number }>(`company-overrides?${query}`);
  },
  getCompanyOverrideStats: () => featureRequest<CompanyOverrideStats>('company-overrides/summary'),
  createCompanyOverride: (payload: CreateCompanyOverridePayload) => featureRequest<CompanyOverrideItem>('company-overrides', {
    method: 'POST', body: JSON.stringify(payload),
  }),
  async revokeCompanyOverride(id: number, reason?: string): Promise<boolean> {
    await featureRequest<CompanyOverrideItem>(`company-overrides/${id}/revoke`, {
      method: 'POST', body: JSON.stringify({ reason }),
    });
    return true;
  },
};
