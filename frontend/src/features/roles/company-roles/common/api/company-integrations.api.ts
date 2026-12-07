import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  ActivityFilterOptions,
  ApiKeyMetadata,
  CreateApiKeyPayload,
  CreateApiKeyResult,
  IntegrationActivityLog,
  IntegrationCategoryCount,
  IntegrationHealthSummary,
  IntegrationInstance,
  IntegrationProvider,
  SynchronizationRun,
  WizardRequirements,
} from '../types/company-integrations.types';

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

export const companyIntegrationsApi = {
  async getCatalog(search = '', category = ''): Promise<IntegrationProvider[]> {
    const params = new URLSearchParams({ size: '48', page: '0' });
    if (search.trim()) params.set('search', search.trim());
    if (category) params.set('category', category);
    const res = await companyRequest<{ content?: IntegrationProvider[] }>(
      `/api/v1/integrations/catalog?${params.toString()}`
    );
    return res?.content || [];
  },

  async getCategories(): Promise<IntegrationCategoryCount[]> {
    return unwrapList(await companyRequest<IntegrationCategoryCount[]>('/api/v1/integrations/catalog/categories'));
  },

  async listInstances(): Promise<IntegrationInstance[]> {
    const cid = await resolveActiveCompanyId();
    const qs = cid ? `?scope=COMPANY&companyId=${encodeURIComponent(cid)}` : '';
    return unwrapList(await companyRequest<IntegrationInstance[]>(`/api/v1/integrations/instances${qs}`));
  },

  async loadWizardRequirements(providerId: string): Promise<WizardRequirements> {
    const session = await companyRequest<{ sessionId: string }>('/api/v1/integrations/wizard/sessions', { method: 'POST' });
    await companyRequest<unknown>(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(session.sessionId)}/provider`, {
      method: 'PUT',
      body: JSON.stringify({ providerId }),
    });
    return companyRequest<WizardRequirements>(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(session.sessionId)}/requirements`);
  },

  async createInstance(providerId: string, name: string, config: Record<string, unknown>): Promise<IntegrationInstance> {
    const cid = await resolveActiveCompanyId();
    return companyRequest<IntegrationInstance>('/api/v1/integrations/instances', {
      method: 'POST',
      body: JSON.stringify({
        providerId,
        name,
        scope: 'COMPANY',
        companyId: cid ? Number(cid) : undefined,
        configMetadata: JSON.stringify(config),
      }),
    });
  },

  async validateInstance(id: number): Promise<{ valid?: boolean; message?: string }> {
    return companyRequest<{ valid?: boolean; message?: string }>(`/api/v1/integrations/instances/${id}/validate`, { method: 'POST' });
  },

  async toggleInstance(id: number, enable: boolean): Promise<IntegrationInstance> {
    return companyRequest<IntegrationInstance>(`/api/v1/integrations/instances/${id}/${enable ? 'enable' : 'disable'}`, { method: 'POST' });
  },

  async disconnectInstance(id: number): Promise<void> {
    await companyRequest<unknown>(`/api/v1/integrations/instances/${id}/disconnect`, { method: 'POST', body: '{}' });
  },

  async getSyncRuns(instanceId: number): Promise<SynchronizationRun[]> {
    return unwrapList(await companyRequest<{ content?: SynchronizationRun[] }>(`/api/v1/integrations/instances/${instanceId}/sync-runs`));
  },

  async triggerSync(instanceId: number): Promise<SynchronizationRun> {
    return companyRequest<SynchronizationRun>(`/api/v1/integrations/instances/${instanceId}/sync-runs`, {
      method: 'POST',
      body: JSON.stringify({ syncType: 'MANUAL' }),
    });
  },

  async getInstanceActivity(instanceId: number): Promise<IntegrationActivityLog[]> {
    return unwrapList(await companyRequest<IntegrationActivityLog[]>(`/api/v1/integrations/instances/${instanceId}/activity`));
  },

  async getHealthSummary(): Promise<IntegrationHealthSummary> {
    return companyRequest<IntegrationHealthSummary>('/api/v1/integrations/health/summary');
  },

  async ackAlert(alertId: string): Promise<void> {
    await companyRequest<unknown>(`/api/v1/integrations/health/alerts/${encodeURIComponent(alertId)}/ack`, { method: 'POST', body: '{}' });
  },

  async listApiKeys(): Promise<ApiKeyMetadata[]> {
    const cid = await resolveActiveCompanyId();
    const qs = cid ? `?scope=COMPANY&companyId=${encodeURIComponent(cid)}&size=50` : '?size=50';
    return unwrapList(await companyRequest<{ content?: ApiKeyMetadata[] }>(`/api/v1/integrations/api-keys${qs}`));
  },

  async createApiKey(payload: CreateApiKeyPayload): Promise<CreateApiKeyResult> {
    const cid = await resolveActiveCompanyId();
    return companyRequest<CreateApiKeyResult>('/api/v1/integrations/api-keys', {
      method: 'POST',
      body: JSON.stringify({ ...payload, ownershipScope: 'COMPANY', companyId: cid ? Number(cid) : undefined }),
    });
  },

  async rotateApiKey(id: number): Promise<CreateApiKeyResult> {
    return companyRequest<CreateApiKeyResult>(`/api/v1/integrations/api-keys/${id}/rotate`, { method: 'POST', body: '{}' });
  },

  async revokeApiKey(id: number): Promise<void> {
    await companyRequest<unknown>(`/api/v1/integrations/api-keys/${id}/revoke`, { method: 'POST', body: '{}' });
  },

  async getActivityFilterOptions(): Promise<ActivityFilterOptions> {
    return companyRequest<ActivityFilterOptions>('/api/v1/integrations/logs/filters');
  },

  async searchActivities(category = '', outcome = '', query = ''): Promise<IntegrationActivityLog[]> {
    const params = new URLSearchParams({ page: '0', size: '30' });
    if (category) params.set('category', category);
    if (outcome) params.set('outcome', outcome);
    if (query.trim()) params.set('query', query.trim());
    return unwrapList(await companyRequest<{ content?: IntegrationActivityLog[] }>(`/api/v1/integrations/logs/activities?${params.toString()}`));
  },
};
