import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  RolloutItem,
  RolloutStats,
  CreateRolloutPayload,
  CompanyOverrideItem,
  CompanyOverrideStats,
  CreateCompanyOverridePayload,
} from '../types/system-admin-features.types';

export const featureRolloutsApi = {
  async getRollouts(params?: {
    page?: number;
    size?: number;
    search?: string;
    status?: string;
  }): Promise<{ content: RolloutItem[]; totalElements: number }> {
    const headers = await ensureAdminAuthHeaders();
    const q = new URLSearchParams();
    if (params?.page !== undefined) q.set('page', String(params.page));
    if (params?.size !== undefined) q.set('size', String(params.size));
    if (params?.search) q.set('search', params.search);
    if (params?.status && params.status !== 'ALL') q.set('status', params.status);

    try {
      const res = await adminFetch(`/api/v1/system-roles/rollouts?${q.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (data?.content) return { content: data.content, totalElements: data.totalElements ?? data.content.length };
        if (Array.isArray(data)) return { content: data, totalElements: data.length };
      }
    } catch { /* fallback */ }
    return { content: [], totalElements: 0 };
  },

  async getRolloutStats(): Promise<RolloutStats | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/rollouts/stats', headers);
      if (res?.ok) return (await res.json()).data || (await res.json());
    } catch { /* fallback */ }
    return null;
  },

  async createRollout(payload: CreateRolloutPayload): Promise<RolloutItem | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/rollouts', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      if (res?.ok) return (await res.json()).data || (await res.json());
    } catch { /* fallback */ }
    return null;
  },

  async updateRolloutStatus(id: number, action: 'activate' | 'pause' | 'resume' | 'stop'): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/rollouts/${id}/${action}`, headers, { method: 'POST' });
      return res?.ok || false;
    } catch { return false; }
  },

  async getCompanyOverrides(params?: {
    page?: number;
    size?: number;
    search?: string;
    status?: string;
  }): Promise<{ content: CompanyOverrideItem[]; totalElements: number }> {
    const headers = await ensureAdminAuthHeaders();
    const q = new URLSearchParams();
    if (params?.page !== undefined) q.set('page', String(params.page));
    if (params?.size !== undefined) q.set('size', String(params.size));
    if (params?.search) q.set('search', params.search);
    if (params?.status && params.status !== 'ALL') q.set('status', params.status);

    try {
      const res = await adminFetch(`/api/v1/system-roles/company-overrides?${q.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (data?.content) return { content: data.content, totalElements: data.totalElements ?? data.content.length };
        if (Array.isArray(data)) return { content: data, totalElements: data.length };
      }
    } catch { /* fallback */ }
    return { content: [], totalElements: 0 };
  },

  async getCompanyOverrideStats(): Promise<CompanyOverrideStats | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/company-overrides/summary', headers);
      if (res?.ok) return (await res.json()).data || (await res.json());
    } catch { /* fallback */ }
    return null;
  },

  async createCompanyOverride(payload: CreateCompanyOverridePayload): Promise<CompanyOverrideItem | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/company-overrides', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      if (res?.ok) return (await res.json()).data || (await res.json());
    } catch { /* fallback */ }
    return null;
  },

  async revokeCompanyOverride(overrideId: number, reason?: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/company-overrides/${overrideId}/revoke`, headers, {
        method: 'POST',
        body: JSON.stringify({ reason }),
      });
      return res?.ok || false;
    } catch { return false; }
  },
};
