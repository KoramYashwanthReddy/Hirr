import { companyRequest } from './company-api.client';

export type DepartmentStatus = 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';
export type WorkMode = 'ONSITE' | 'REMOTE' | 'HYBRID';

export interface DepartmentItem {
  id: number;
  companyId?: number;
  companyName?: string;
  name: string;
  code: string;
  description?: string;
  division?: string;
  costCenter?: string;
  departmentHeadId?: number | null;
  departmentHeadName?: string | null;
  departmentHeadEmail?: string | null;
  departmentHeadTitle?: string | null;
  status: DepartmentStatus;
  hiringQuota?: number | null;
  currentHeadcount?: number;
  openJobsCount?: number;
  pipelineCandidatesCount?: number;
  budgetCode?: string;
  location?: string;
  workMode?: WorkMode;
  visibleToTeamMembers?: boolean;
  restrictJobCreation?: boolean;
}

export interface DepartmentSummary {
  totalDepartments: number;
  activeDepartments: number;
  totalHeadcount: number;
  openRequisitions: number;
  pipelineCandidates: number;
  totalRequisitionQuota: number;
  activeCostCenters: number;
  operationalDivisions: number;
}

export interface DepartmentHeadCandidate {
  userId: number;
  name: string;
  email: string;
  role: string;
  title?: string;
}

export interface DepartmentPayload {
  name: string;
  code: string;
  description?: string;
  division?: string;
  costCenter?: string;
  departmentHeadId?: number | null;
  status?: DepartmentStatus;
  hiringQuota?: number | null;
  location?: string;
  workMode?: WorkMode;
}

export const companyDepartmentsApi = {
  list(status?: DepartmentStatus): Promise<DepartmentItem[]> {
    const q = status ? `?status=${encodeURIComponent(status)}` : '';
    return companyRequest<DepartmentItem[]>(`/api/company/departments${q}`);
  },
  getSummary(): Promise<DepartmentSummary> {
    return companyRequest<DepartmentSummary>('/api/company/departments/summary');
  },
  getLeadershipCandidates(): Promise<DepartmentHeadCandidate[]> {
    return companyRequest<DepartmentHeadCandidate[]>('/api/company/departments/leadership-candidates');
  },
  checkCode(code: string, excludeId?: number): Promise<{ code: string; available: boolean }> {
    const q = new URLSearchParams({ code });
    if (excludeId) q.set('excludeId', String(excludeId));
    return companyRequest<{ code: string; available: boolean }>(`/api/company/departments/check-code?${q.toString()}`);
  },
  create(payload: DepartmentPayload): Promise<DepartmentItem> {
    return companyRequest<DepartmentItem>('/api/company/departments', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  update(id: number, payload: Partial<DepartmentPayload>): Promise<DepartmentItem> {
    return companyRequest<DepartmentItem>(`/api/company/departments/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },
  remove(id: number): Promise<void> {
    return companyRequest<void>(`/api/company/departments/${id}`, {
      method: 'DELETE',
    });
  },
};
