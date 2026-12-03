import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  SupplyChainSummary,
  VulnerabilityFinding,
} from '../types/system-admin-security.types';

export const securitySupplyChainApi = {
  getSummary: async (): Promise<SupplyChainSummary> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/supply-chain/summary', headers);
    if (!res || !res.ok) throw new Error('Failed to load supply chain summary');
    const json = await res.json();
    return json?.data || json;
  },

  listVulnerabilities: async (severity?: string, status?: string): Promise<VulnerabilityFinding[]> => {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams();
    if (severity) params.append('severity', severity);
    if (status) params.append('status', status);
    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await adminFetch(`/api/v1/support/supply-chain/vulnerabilities${qs}`, headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  triageVulnerability: async (payload: {
    cveId: string;
    triageDecision: string;
    justification: string;
  }): Promise<VulnerabilityFinding> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/supply-chain/vulnerabilities/triage', headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (!res || !res.ok) throw new Error('Triage failed');
    const json = await res.json();
    return json?.data || json;
  },

  runScan: async () => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/supply-chain/scan', headers, {
      method: 'POST',
    });
    if (!res || !res.ok) throw new Error('Scan failed');
    const json = await res.json();
    return json?.data || json;
  },

  getSbomSummary: async () => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/supply-chain/sbom', headers);
    if (!res || !res.ok) throw new Error('Failed to load SBOM');
    const json = await res.json();
    return json?.data || json;
  },
};
