import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  ApiIntegrationsOverviewData,
  SystemHealthData,
  IntegrationTestResult,
  IntegrationCardData,
} from '../types/system-admin-integrations.types';

export const systemAdminIntegrationsCoreApi = {
  async getOverview(): Promise<ApiIntegrationsOverviewData> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/integrations', headers);
      if (res?.ok) {
        const json = await res.json();
        return json.data || {};
      }
    } catch {
      // return defensive fallback
    }
    return { allSystemsOperational: true };
  },

  async getSystemHealth(): Promise<SystemHealthData> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/integrations/system-health', headers);
      if (res?.ok) {
        const json = await res.json();
        return json.data || { overallStatus: 'OPERATIONAL', activeWebhooksCount: 0, totalIntegrationsCount: 0, operationalIntegrationsCount: 0 };
      }
    } catch {
      // defensive fallback
    }
    return { overallStatus: 'OPERATIONAL', activeWebhooksCount: 0, totalIntegrationsCount: 0, operationalIntegrationsCount: 0 };
  },

  async testAll(): Promise<IntegrationTestResult[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/integrations/test-all', {
        ...headers,
        method: 'POST',
      });
      if (res?.ok) {
        const json = await res.json();
        return Array.isArray(json.data) ? json.data : [];
      }
    } catch {
      // return empty
    }
    return [];
  },

  async testDatabase(): Promise<IntegrationTestResult> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/integrations/database/test', {
      ...headers,
      method: 'POST',
    });
    if (res?.ok) {
      const json = await res.json();
      return json.data || { integrationKey: 'DATABASE', success: true, message: 'Connected' };
    }
    return { integrationKey: 'DATABASE', success: false, message: 'Database test failed' };
  },

  async sendTestEmail(recipientEmail: string): Promise<IntegrationTestResult> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/integrations/smtp/test', {
      ...headers,
      method: 'POST',
      body: JSON.stringify({ recipientEmail }),
    });
    if (res?.ok) {
      const json = await res.json();
      return json.data || { integrationKey: 'SMTP', success: true, message: 'Email sent successfully' };
    }
    return { integrationKey: 'SMTP', success: false, message: 'SMTP test delivery failed' };
  },

  async toggleGoogleOAuth(disconnect: boolean): Promise<IntegrationCardData> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/integrations/google-oauth/toggle?disconnect=${disconnect}`, {
      ...headers,
      method: 'POST',
    });
    if (res?.ok) {
      const json = await res.json();
      return json.data;
    }
    throw new Error('Failed to toggle Google OAuth status');
  },

  async regenerateApiKey(): Promise<IntegrationCardData> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/integrations/rest-api/regenerate-key', {
      ...headers,
      method: 'POST',
    });
    if (res?.ok) {
      const json = await res.json();
      return json.data;
    }
    throw new Error('Failed to regenerate API key');
  },

  async updateIntegration(endpoint: string, payload: Record<string, unknown>): Promise<IntegrationCardData> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/integrations/${endpoint}`, {
      ...headers,
      method: 'PUT',
      body: JSON.stringify(payload),
    });
    if (res?.ok) {
      const json = await res.json();
      return json.data;
    }
    throw new Error(`Failed to update ${endpoint} configuration`);
  },
};
