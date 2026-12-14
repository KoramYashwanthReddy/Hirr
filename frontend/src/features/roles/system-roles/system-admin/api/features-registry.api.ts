import { featureRequest } from './feature-request.api';
import type {
  FeatureFlagItem,
  FeatureFlagStats,
  CreateFeatureFlagPayload,
} from '../types/system-admin-features.types';
import type {
  FeatureFlagHistoryItem,
  UpdateFeatureFlagPayload,
} from '../types/system-admin-features-extra.types';
import type { FeatureCatalogDiscovery } from '../types/system-admin-features-core.types';

type FeaturePage = { content: FeatureFlagItem[]; totalElements: number; totalPages?: number };

export const featureRegistryApi = {
  getFeatures(params?: {
    page?: number;
    size?: number;
    search?: string;
    category?: string;
    status?: string;
    enabled?: boolean;
    owner?: string;
    sortBy?: string;
    sortDirection?: 'ASC' | 'DESC';
  }): Promise<FeaturePage> {
    const query = new URLSearchParams();
    if (params?.page !== undefined) query.set('page', String(params.page));
    if (params?.size !== undefined) query.set('size', String(params.size));
    if (params?.search) query.set('search', params.search);
    if (params?.category && params.category !== 'ALL') query.set('category', params.category);
    if (params?.status && params.status !== 'ALL') query.set('status', params.status);
    if (params?.enabled !== undefined) query.set('enabled', String(params.enabled));
    if (params?.owner) query.set('owner', params.owner);
    if (params?.sortBy) query.set('sortBy', params.sortBy);
    if (params?.sortDirection) query.set('sortDirection', params.sortDirection);
    return featureRequest<FeaturePage>(`features?${query}`);
  },
  getFeature: (id: number) => featureRequest<FeatureFlagItem>(`features/${id}`),
  getFeatureStats: () => featureRequest<FeatureFlagStats>('features/stats'),
  createFeature: (payload: CreateFeatureFlagPayload) =>
    featureRequest<FeatureFlagItem>('features', { method: 'POST', body: JSON.stringify(payload) }),
  updateFeature: (id: number, payload: UpdateFeatureFlagPayload) =>
    featureRequest<FeatureFlagItem>(`features/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  async toggleFeature(id: number, status?: string): Promise<boolean> {
    await featureRequest<FeatureFlagItem>(`features/${id}/toggle`, {
      method: 'PUT',
      body: JSON.stringify(status ? { status } : {}),
    });
    return true;
  },
  async archiveFeature(id: number, reason?: string): Promise<boolean> {
    await featureRequest<FeatureFlagItem>(`features/${id}/archive`, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    });
    return true;
  },
  getFeatureHistory: (id: number) =>
    featureRequest<FeatureFlagHistoryItem[]>(`features/${id}/history`),
  discoverFeatureCatalog: () =>
    featureRequest<FeatureCatalogDiscovery>('features/catalog'),
};
