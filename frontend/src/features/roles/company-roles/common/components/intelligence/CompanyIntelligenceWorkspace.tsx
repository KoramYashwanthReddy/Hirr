import React, { useEffect, useState } from 'react';
import { Briefcase, Download, GitBranch, RefreshCw, Users, Video } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyIntelligenceApi } from '../../api/company-intelligence.api';
import {
  CompanyDashboardAnalytics,
  IntelligencePeriod,
  IntelligenceTab,
  JobPerformanceItem,
  RecruiterWorkloadMember,
  RecruiterWorkloadOverview,
} from '../../types/company-intelligence.types';
import { CompanyApiError } from '../../types/company-common.types';
import { COMPANY_INTELLIGENCE_PERIODS } from '../../data/company-intelligence.data';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../index';
import { IntelligencePipelinePanel } from './IntelligencePipelinePanel';
import { CompanyWorkforceIntelligencePanel } from './CompanyWorkforceIntelligencePanel';

function normalizeCompanyApiError(error: unknown, fallbackMessage: string): CompanyApiError {
  if (typeof error === 'object' && error !== null) {
    const candidate = error as Partial<CompanyApiError>;
    if (typeof candidate.status === 'number' && typeof candidate.message === 'string') {
      return {
        status: candidate.status,
        message: candidate.message,
        correlationId: candidate.correlationId,
      };
    }
  }
  return {
    status: 0,
    message: error instanceof Error ? error.message : fallbackMessage,
  };
}

export const CompanyIntelligenceWorkspace: React.FC<{ mode?: 'intelligence' | 'analytics' }> = ({ mode = 'intelligence' }) => {
  const [period, setPeriod] = useState<IntelligencePeriod>('30d');
  const [tab, setTab] = useState<IntelligenceTab>('pipeline');
  const [dashboard, setDashboard] = useState<CompanyDashboardAnalytics | null>(null);
  const [workload, setWorkload] = useState<RecruiterWorkloadOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [workloadLoading, setWorkloadLoading] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [workloadError, setWorkloadError] = useState<CompanyApiError | null>(null);

  const load = async (p: IntelligencePeriod) => {
    setLoading(true);
    setError(null);
    try {
      setDashboard(await companyIntelligenceApi.getCompanyDashboard(p));
    } catch (err: unknown) {
      setError(normalizeCompanyApiError(err, 'Unable to load recruitment analytics.'));
    } finally {
      setLoading(false);
    }
  };

  const loadWorkload = async (p: IntelligencePeriod) => {
    setWorkloadLoading(true);
    setWorkloadError(null);
    try {
      setWorkload(await companyIntelligenceApi.getRecruiterWorkload(p));
    } catch (err: unknown) {
      setWorkloadError(normalizeCompanyApiError(err, 'Unable to load recruiter workload.'));
      setWorkload(null);
    } finally {
      setWorkloadLoading(false);
    }
  };

  useEffect(() => {
    if (mode === 'analytics') void load(period);
  }, [mode, period]);

  useEffect(() => {
    if (mode === 'analytics' && tab === 'workload') void loadWorkload(period);
  }, [mode, tab, period]);

  const handleExport = async () => {
    setExporting(true);
    try {
      await companyIntelligenceApi.downloadCsvReport(period, 'HIRING_FUNNEL');
    } catch (err: unknown) {
      setError(normalizeCompanyApiError(err, 'Unable to export the report.'));
    } finally {
      setExporting(false);
    }
  };

  if (mode === 'intelligence') {
    return <CompanyWorkforceIntelligencePanel />;
  }

  if (loading && !dashboard) {
    return <CompanyStateBanner variant="loading" title="Loading Recruitment Analytics" />;
  }

  if (error && !dashboard) {
    return (
      <CompanyStateBanner
        variant={error.status === 403 ? 'forbidden' : 'error'}
        title={error.status === 403 ? 'Access Restricted' : 'Unable to load Recruitment Analytics'}
        message={error.message}
        correlationId={error.correlationId}
        onRetry={() => void load(period)}
      />
    );
  }

  const ov = dashboard?.overview;
  const iv = dashboard?.interviewSummary;
  const usage = dashboard?.usageSummary;
  const refresh = () => {
    void load(period);
    if (tab === 'workload') void loadWorkload(period);
  };

  return (
    <div className="space-y-6">
      <div className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
        <div>
          <h2 className="font-display text-base font-semibold tracking-tight">
            Recruitment Analytics {dashboard?.companyName ? `— ${dashboard.companyName}` : ''}
          </h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Hiring funnel, job conversion, recruitment activity, and interview health.</p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <select aria-label="Reporting period" value={period} onChange={(e) => setPeriod(e.target.value as IntelligencePeriod)} className={`${companyRoleStyles.input} w-40`}>
            {COMPANY_INTELLIGENCE_PERIODS.map((p) => <option key={p.value} value={p.value}>{p.label}</option>)}
          </select>
          <button type="button" disabled={exporting} onClick={handleExport} className={companyRoleStyles.secondaryBtn}>
            <Download className="w-4 h-4" /> {exporting ? 'Exporting...' : 'Export CSV'}
          </button>
          <button type="button" disabled={loading || workloadLoading} onClick={refresh} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
        </div>
      </div>

      {error && <CompanyStateBanner variant="error" title="Analytics warning" message={error.message} correlationId={error.correlationId} />}

      {ov && (
        <CompanyStatGrid
          items={[
            { label: 'Active Jobs', value: ov.activeJobs, subtext: `${ov.totalJobs} total · ${ov.totalJobViews} views`, tone: 'blue' },
            { label: 'Total Applications', value: ov.totalApplications, subtext: `${ov.screeningCount} screening · ${ov.offerCount} offers` },
            { label: 'Interviews', value: ov.interviewCount, subtext: `${ov.completedInterviewsCount} completed`, tone: 'green' },
            { label: 'Hires Completed', value: ov.hiredCount, subtext: `${Number(ov.overallConversionRate ?? 0).toFixed(1)}% conversion` },
          ]}
        />
      )}

      <div className="flex flex-wrap gap-2 border-b border-[#E4E4E7] dark:border-[#27272A] pb-2">
        {([
          ['pipeline', 'Pipeline & Conversion', GitBranch],
          ['jobs', `Job Performance (${dashboard?.topPerformingJobs?.length ?? 0})`, Briefcase],
          ['workload', workload ? `Team Workload (${workload.recruiters.length})` : 'Team Workload', Users],
          ['interviews', 'Interviews & Quota', Video],
        ] as [IntelligenceTab, string, React.FC<{ className?: string }>][]).map(([key, label, Icon]) => (
          <button key={key} type="button" onClick={() => setTab(key)} className={tab === key ? companyRoleStyles.primaryBtn : companyRoleStyles.secondaryBtn}>
            <Icon className="w-4 h-4" /> {label}
          </button>
        ))}
      </div>

      {tab === 'pipeline' && ov && (
        <IntelligencePipelinePanel overview={ov} stages={dashboard?.funnelStages || []} trend={dashboard?.dailyApplicationsTrend || []} />
      )}

      {tab === 'jobs' && (
        <CompanyDataTable<JobPerformanceItem>
          rows={dashboard?.topPerformingJobs || []}
          getRowKey={(r) => r.jobId}
          emptyTitle="No job performance data"
          emptyMessage="Publish jobs and receive applications to compare per-role conversion metrics."
          columns={[
            { key: 'title', header: 'Job Title', render: (r) => <div><div className="font-medium">{r.jobTitle}</div><div className="text-xs text-[#71717A]">{r.department || r.location || '—'}</div></div> },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
            { key: 'apps', header: 'Applications', render: (r) => r.applicationsCount },
            { key: 'iv', header: 'Interviews', render: (r) => r.interviewCount },
            { key: 'hired', header: 'Hired', render: (r) => r.hiredCount },
            { key: 'conv', header: 'Conversion', render: (r) => `${Number(r.conversionRate ?? 0).toFixed(1)}%` },
          ]}
        />
      )}

      {tab === 'workload' && workloadLoading && (
        <CompanyStateBanner variant="loading" title="Loading recruiter workload" />
      )}

      {tab === 'workload' && workloadError && (
        <CompanyStateBanner
          variant={workloadError.status === 403 ? 'forbidden' : 'error'}
          title={workloadError.status === 403 ? 'Access Restricted' : 'Unable to load recruiter workload'}
          message={workloadError.message}
          correlationId={workloadError.correlationId}
          onRetry={() => void loadWorkload(period)}
        />
      )}

      {tab === 'workload' && workload && !workloadLoading && !workloadError && (
        <CompanyDataTable<RecruiterWorkloadMember>
          rows={workload.recruiters}
          getRowKey={(r) => r.recruiterId}
          emptyTitle="No recruiter workload data"
          emptyMessage="Team workload metrics will populate as recruiters manage assigned jobs and applications."
          columns={[
            { key: 'name', header: 'Recruiter', render: (r) => <div><div className="font-medium">{r.recruiterName}</div><div className="text-xs text-[#71717A]">{r.recruiterEmail}</div></div> },
            { key: 'jobs', header: 'Assigned Jobs', render: (r) => `${r.activeJobsCount} / ${r.assignedJobsCount}` },
            { key: 'pending', header: 'Pending Review', render: (r) => r.pendingReviewCount },
            { key: 'iv', header: 'Scheduled Interviews', render: (r) => r.scheduledInterviewsCount },
            { key: 'hired', header: 'Hires', render: (r) => r.hiredCount },
            { key: 'conv', header: 'Conversion', render: (r) => `${Number(r.conversionRate ?? 0).toFixed(1)}%` },
          ]}
        />
      )}

      {tab === 'interviews' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className={companyRoleStyles.card}>
            <h3 className={companyRoleStyles.sectionTitle}>Interview Execution Health</h3>
            <div className="mt-4 grid grid-cols-2 gap-3 text-xs">
              <div><span className="text-[#71717A] block">Total Interviews</span><span className="font-semibold text-base">{iv?.totalInterviews ?? 0}</span></div>
              <div><span className="text-[#71717A] block">Completion Rate</span><span className="font-semibold text-base text-emerald-600">{Number(iv?.completionRate ?? 0).toFixed(1)}%</span></div>
              <div><span className="text-[#71717A] block">Cancelled / No-Show</span><span className="font-semibold text-base">{iv?.cancelledCount ?? 0} / {iv?.noShowCount ?? 0}</span></div>
              <div><span className="text-[#71717A] block">Avg Duration</span><span className="font-semibold text-base">{iv?.averageDurationMinutes ? `${Math.round(iv.averageDurationMinutes)} min` : '—'}</span></div>
            </div>
          </div>
          <div className={companyRoleStyles.card}>
            <h3 className={companyRoleStyles.sectionTitle}>Plan Metering & Capacity</h3>
            <div className="mt-4 grid grid-cols-2 gap-3 text-xs">
              <div><span className="text-[#71717A] block">Plan</span><span className="font-semibold text-base">{usage?.planName || usage?.planCode || '—'}</span></div>
              <div><span className="text-[#71717A] block">Active Jobs Quota</span><span className="font-semibold text-base">{usage ? `${usage.activeJobsCount} / ${usage.activeJobsLimit < 0 ? 'Unlimited' : usage.activeJobsLimit}` : '—'}</span></div>
              <div><span className="text-[#71717A] block">Metered Applications</span><span className="font-semibold text-base">{usage?.totalApplicationsMetered ?? 0}</span></div>
              <div><span className="text-[#71717A] block">Metered Interviews</span><span className="font-semibold text-base">{usage?.totalInterviewsMetered ?? 0}</span></div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
