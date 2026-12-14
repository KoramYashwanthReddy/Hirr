import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CatalogProvider, PlatformApiKeyItem } from '../types/system-admin-integrations.types';

async function assertJson<T>(res: Response | null, label: string): Promise<T> {
  if (!res?.ok) {
    throw new Error(`${label} failed (HTTP ${res?.status ?? 'network error'})`);
  }
  const json = await res.json();
  return (json.data ?? json) as T;
}

export const systemAdminIntegrationsConnectorsApi = {
  async getCatalog(category?: string, search?: string): Promise<CatalogProvider[]> {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams();
    if (category && category !== 'ALL') params.set('category', category);
    if (search) params.set('search', search);
    const res = await adminFetch(`/api/v1/integrations/catalog?${params.toString()}`, headers);
    const data = await assertJson<{ content?: CatalogProvider[] } | CatalogProvider[]>(res, 'Catalog fetch');
    const content = Array.isArray(data) ? data : (data.content ?? []);
    return Array.isArray(content) ? content : [];
  },

  async getCategories(): Promise<string[]> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/integrations/catalog/categories', headers);
    const list = await assertJson<Array<{ category?: string } | string>>(res, 'Catalog categories');
    return Array.isArray(list)
      ? list.map((item) => (typeof item === 'string' ? item : (item?.category ?? ''))).filter(Boolean)
      : [];
  },

  async getInstances(): Promise<Array<{ id: number; name: string; providerId: string; status: string; enabled: boolean; scope?: string }>> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/integrations/instances', headers);
    const data = await assertJson<{ content?: Array<{ id: number; name: string; providerId: string; status: string; enabled: boolean; scope?: string }> }>(res, 'Instances fetch');
    const content = Array.isArray(data) ? data : (data.content ?? []);
    return Array.isArray(content) ? content : [];
  },

  async createInstance(payload: { providerId: string; name: string; scope: string }): Promise<unknown> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/integrations/instances', headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    return assertJson(res, 'Create instance');
  },

  async toggleInstance(id: number, action: 'enable' | 'disable' | 'decommission'): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/instances/${id}/${action}`, headers, {
      method: 'POST',
    });
    if (!res?.ok) throw new Error(`Instance ${action} failed (HTTP ${res?.status ?? 'network'})`);
    return true;
  },

  async getApiKeys(): Promise<PlatformApiKeyItem[]> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/integrations/api-keys', headers);
    const data = await assertJson<PlatformApiKeyItem[] | { content?: PlatformApiKeyItem[] }>(res, 'API keys fetch');
    return Array.isArray(data) ? data : (data.content ?? []);
  },

  async createApiKey(payload: { name: string; scopes?: string[] }): Promise<PlatformApiKeyItem> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/integrations/api-keys', headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    return assertJson<PlatformApiKeyItem>(res, 'Create API key');
  },

  async rotateApiKey(id: string | number): Promise<PlatformApiKeyItem> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/api-keys/${encodeURIComponent(String(id))}/rotate`, headers, {
      method: 'POST',
    });
    return assertJson<PlatformApiKeyItem>(res, 'Rotate API key');
  },

  async revokeApiKey(id: string | number): Promise<void> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/api-keys/${encodeURIComponent(String(id))}/revoke`, headers, {
      method: 'POST',
    });
    if (!res?.ok) throw new Error(`Revoke API key failed (HTTP ${res?.status ?? 'network'})`);
  },
};
