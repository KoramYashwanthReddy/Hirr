import { useState, useEffect, useCallback } from 'react';
import { securityProtectionApi } from '../api/security-protection.api';
import { SecretHealthStatus, EncryptionKeyMetadata, ServiceIdentity } from '../types/system-admin-security.types';

export function useSecurityProtection() {
  const [health, setHealth] = useState<SecretHealthStatus | null>(null);
  const [keys, setKeys] = useState<EncryptionKeyMetadata[]>([]);
  const [services, setServices] = useState<ServiceIdentity[]>([]);
  const [loading, setLoading] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [healthData, keysData, servData] = await Promise.all([
        securityProtectionApi.getSecretHealth().catch(() => null),
        securityProtectionApi.listEncryptionKeys().catch(() => []),
        securityProtectionApi.listServiceIdentities().catch(() => []),
      ]);
      setHealth(healthData);
      setKeys(keysData);
      setServices(servData);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const rotateKey = async (reason: string) => {
    await securityProtectionApi.rotateEncryptionKey(reason);
    await loadData();
  };

  const rotateServiceKey = async (code: string) => {
    await securityProtectionApi.rotateServiceKey(code);
    await loadData();
  };

  const revokeService = async (code: string, reason?: string) => {
    await securityProtectionApi.revokeServiceIdentity(code, reason);
    await loadData();
  };

  return {
    health,
    keys,
    services,
    loading,
    refresh: loadData,
    rotateKey,
    rotateServiceKey,
    revokeService,
  };
}
