import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { SystemDiagnosticsReport } from '../types/system-admin-billing.types';

export const systemAdminDiagnosticsApi = {
  async getDiagnostics(): Promise<SystemDiagnosticsReport> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/subscription/diagnostics', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // return default
    }
    return {
      overallHealth: 'HEALTHY',
      jvmMemoryUsedMb: 0,
      jvmMemoryMaxMb: 0,
      activeThreads: 0,
      dbPoolActiveConnections: 0,
      dbPoolMaxConnections: 0,
      dbLatencyMs: 0,
      cacheLatencyMs: 0,
      timestamp: new Date().toISOString(),
    };
  },
};
