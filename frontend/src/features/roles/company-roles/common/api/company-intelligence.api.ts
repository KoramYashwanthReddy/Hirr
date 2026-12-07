import { getBrowserAccessToken } from '../../../../../core/auth/session';
import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  CompanyDashboardAnalytics,
  IntelligencePeriod,
  RecruiterWorkloadOverview,
} from '../types/company-intelligence.types';

export type CompanyAnalyticsReportType = 'HIRING_FUNNEL' | 'WORKLOAD';

async function requireCompanyId(): Promise<string> {
  const companyId = await resolveActiveCompanyId();
  if (!companyId) throw new Error('Active company context is required.');
  return encodeURIComponent(companyId);
}

export const companyIntelligenceApi = {
  async getCompanyDashboard(period: IntelligencePeriod): Promise<CompanyDashboardAnalytics> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyDashboardAnalytics>(
      `/api/v1/analytics/company/dashboard?companyId=${cid}&period=${encodeURIComponent(period)}`,
    );
  },
  async getRecruiterWorkload(period: IntelligencePeriod): Promise<RecruiterWorkloadOverview> {
    const cid = await requireCompanyId();
    return companyRequest<RecruiterWorkloadOverview>(
      `/api/v1/analytics/recruiters/workload?companyId=${cid}&period=${encodeURIComponent(period)}`,
    );
  },
  async downloadCsvReport(period: IntelligencePeriod, reportType: CompanyAnalyticsReportType): Promise<void> {
    const cid = await requireCompanyId();
    const token = getBrowserAccessToken();
    const res = await fetch(
      `/api/v1/analytics/company/reports/export?companyId=${cid}&reportType=${reportType}&period=${encodeURIComponent(period)}`,
      { headers: token ? { Authorization: `Bearer ${token}` } : {} },
    );
    if (!res.ok) throw new Error(`Export failed with status ${res.status}`);
    const blob = await res.blob();
    const filename = res.headers.get('content-disposition')?.match(/filename="?([^";]+)"?/i)?.[1];
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename || `${reportType.toLowerCase()}-${period}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  },
};
