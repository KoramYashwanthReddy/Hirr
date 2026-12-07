import { supportRequest } from '../../common/api/support-http';
import {
  CustomerObjectiveItem,
  CustomerRelationshipItem,
  CustomerSuccessDashboardMetrics,
} from '../types/customer-success.types';

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];
  }
  return [];
}

export const customerSuccessApi = {
  getDashboard: () => supportRequest<CustomerSuccessDashboardMetrics>('/api/v1/customer-success/dashboard'),
  getRelationships: async (health = 'ALL') => {
    const params = new URLSearchParams({ page: '0', size: '50' });
    if (health && health !== 'ALL') params.set('healthStatus', health);
    const res = await supportRequest<unknown>(`/api/v1/customer-success/relationships?${params.toString()}`);
    return { ...res, data: unwrapList<CustomerRelationshipItem>(res.data) };
  },
  createRelationship: (payload: { companyName: string; healthStatus: string; tier: string }) =>
    supportRequest<CustomerRelationshipItem>('/api/v1/customer-success/relationships', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  getObjectives: (relationshipId: string | number) =>
    supportRequest<CustomerObjectiveItem[]>(
      `/api/v1/customer-success/relationships/${encodeURIComponent(String(relationshipId))}/objectives`,
    ),
};
