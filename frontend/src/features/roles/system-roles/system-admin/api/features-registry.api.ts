import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  FeatureFlagItem,
  FeatureFlagStats,
  CreateFeatureFlagPayload,
} from '../types/system-admin-features.types';

export const featureRegistryApi = {
  async getFeatures(params?: {
    page?: number;
    size?: number;
    search?: string;
    category?: string;
    status?: string;
    enabled?: boolean;
  }): Promise<{ content: FeatureFlagItem[]; totalElements: number }> {
    const headers = await ensureAdminAuthHeaders();
    const q = new URLSearchParams();
    if (params?.page !== undefined) q.set('page', String(params.page));
    if (params?.size !== undefined) q.set('size', String(params.size));
    if (params?.search) q.set('search', params.search);
    if (params?.category && params.category !== 'ALL') q.set('category', params.category);
    if (params?.status && params.status !== 'ALL') q.set('status', params.status);
    if (params?.enabled !== undefined) q.set('enabled', String(params.enabled));

    try {
      const res = await adminFetch(`/api/v1/system-roles/features?${q.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (Array.isArray(data)) return { content: data, totalElements: data.length };
        if (data?.content) return { content: data.content, totalElements: data.totalElements ?? data.content.length };
      }
    } catch {
      // fallback
    }
    return { content: [], totalElements: 0 };
  },

  async getFeatureStats(): Promise<FeatureFlagStats | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/features/stats', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // fallback
    }
    return null;
  },

  async createFeature(payload: CreateFeatureFlagPayload): Promise<FeatureFlagItem | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/features', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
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

  async toggleFeature(id: number, status?: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/features/${id}/toggle`, headers, {
        method: 'PUT',
        body: JSON.stringify({ status }),
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async archiveFeature(id: number, reason?: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/features/${id}/archive`, headers, {
        method: 'POST',
        body: JSON.stringify({ reason }),
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },
};
