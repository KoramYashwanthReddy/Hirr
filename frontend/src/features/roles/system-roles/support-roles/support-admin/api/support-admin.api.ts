import { supportRequest } from '../../common/api/support-http';
import {
  SupportCategoryRecord,
  SupportPriorityRecord,
  SupportStatusRecord,
  SupportTeamRecord,
} from '../types/support-admin.types';

export const supportAdminApi = {
  getTeamsSummary: () => supportRequest<Record<string, number>>('/api/v1/support/teams/summary'),
  getTeams: () => supportRequest<SupportTeamRecord[]>('/api/v1/support/teams'),
  createTeam: (payload: { name: string; scopeType: string; description?: string }) =>
    supportRequest<SupportTeamRecord>('/api/v1/support/teams', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateTeamStatus: (teamId: string | number, status: string) =>
    supportRequest<unknown>(
      `/api/v1/support/teams/${encodeURIComponent(String(teamId))}/status?status=${encodeURIComponent(status)}`,
      { method: 'PUT' },
    ),
  getCategories: () => supportRequest<SupportCategoryRecord[]>('/api/v1/support/classification/admin/categories'),
  createCategory: (payload: { code: string; displayName: string; displayOrder: number }) =>
    supportRequest<SupportCategoryRecord>('/api/v1/support/classification/admin/categories', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateCategoryStatus: (categoryId: string | number, active: boolean) =>
    supportRequest<unknown>(
      `/api/v1/support/classification/admin/categories/${encodeURIComponent(String(categoryId))}/status?active=${active}`,
      { method: 'PUT' },
    ),
  getPriorities: () => supportRequest<SupportPriorityRecord[]>('/api/v1/support/priority-classification/priorities'),
  createPriority: (payload: {
    code: string;
    displayName: string;
    targetFirstResponseMinutes: number;
    targetResolutionMinutes: number;
  }) =>
    supportRequest<SupportPriorityRecord>('/api/v1/support/priority-classification/admin/priorities', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  getStatuses: () => supportRequest<SupportStatusRecord[]>('/api/v1/support/lifecycle/statuses'),
  createStatus: (payload: { code: string; displayName: string; terminal: boolean }) =>
    supportRequest<SupportStatusRecord>('/api/v1/support/lifecycle/statuses', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};
