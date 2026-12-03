import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  SecretHealthStatus,
  EncryptionKeyMetadata,
  ServiceIdentity,
} from '../types/system-admin-security.types';

export const securityProtectionApi = {
  getSecretHealth: async (): Promise<SecretHealthStatus> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/security-protection/secrets/health', headers);
    if (!res || !res.ok) throw new Error('Failed to evaluate secrets health');
    const json = await res.json();
    return json?.data || json;
  },

  listEncryptionKeys: async (): Promise<EncryptionKeyMetadata[]> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/security-protection/encryption/keys', headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  getActiveKey: async (): Promise<EncryptionKeyMetadata> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/security-protection/encryption/keys/active', headers);
    if (!res || !res.ok) throw new Error('Failed to get active key');
    const json = await res.json();
    return json?.data || json;
  },

  rotateEncryptionKey: async (reason: string) => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/security-protection/encryption/keys/rotate', headers, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    });
    if (!res || !res.ok) throw new Error('Key rotation failed');
    const json = await res.json();
    return json?.data || json;
  },

  listServiceIdentities: async (): Promise<ServiceIdentity[]> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/security-protection/service-identities', headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  rotateServiceKey: async (serviceCode: string) => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/support/security-protection/service-identities/${encodeURIComponent(serviceCode)}/rotate`, headers, {
      method: 'POST',
    });
    if (!res || !res.ok) throw new Error('Service key rotation failed');
    const json = await res.json();
    return json?.data || json;
  },

  revokeServiceIdentity: async (serviceCode: string, reason?: string) => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/support/security-protection/service-identities/${encodeURIComponent(serviceCode)}/revoke?reason=${encodeURIComponent(reason || 'Admin revoked')}`, headers, {
      method: 'POST',
    });
    if (!res || !res.ok) throw new Error('Revocation failed');
    const json = await res.json();
    return json?.data || json;
  },
};
