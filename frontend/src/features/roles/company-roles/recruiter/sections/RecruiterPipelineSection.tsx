import React from 'react';
import { Link } from 'react-router-dom';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyCalendarWorkspace, CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../../common/components';
import { CompanyTalentPoolWorkspace } from '../../common/components/talent-pool/CompanyTalentPoolWorkspace';
import { CompanyResourceListView } from '../../common/components/recruitment/CompanyResourceListView';
import { companySharedRecruitmentApi } from '../../common/api/company-shared-recruitment.api';
import { companyRecruiterOpsApi } from '../../common/api/company-recruiter-ops.api';
import { useCompanyResource } from '../../common/hooks/useCompanyResource';

export const RecruiterDashboardSection: React.FC = () => {
  const analytics = useCompanyResource(() => companyRecruiterOpsApi.getAnalytics('30d'), []);
  const jobs = useCompanyResource(() => companySharedRecruitmentApi.getJobs(), []);
  const apps = useCompanyResource(() => companySharedRecruitmentApi.getApplications(), []);

  if (analytics.loading && jobs.loading) return <CompanyStateBanner variant="loading" title="Loading Recruiter Dashboard" />;
  if (analytics.error?.status === 403) return <CompanyStateBanner variant="forbidden" title="Access Restricted" message={analytics.error.message} />;

  const a = analytics.data || {};
  const jobList = jobs.data || [];
  const appList = apps.data || [];

  return (
    <div className="space-y-6">
      <CompanyStatGrid
        items={[
          { label: 'Active Jobs', value: Number(a.activeJobs ?? jobList.length), tone: 'blue' },
          { label: 'Applications', value: Number(a.totalApplications ?? appList.length) },
          { label: 'Interviews Scheduled', value: Number(a.scheduledInterviews ?? 0), tone: 'green' },
          { label: 'Pending Offers', value: Number(a.pendingOffers ?? 0), tone: 'amber' },
        ]}
      />
      <section className={companyRoleStyles.card}>
        <div className={companyRoleStyles.cardHeader}>
          <h2 className={companyRoleStyles.sectionTitle}>Recent Applications</h2>
          <Link to="/app/recruiter/applications/" className={companyRoleStyles.secondaryBtn}>View Pipeline</Link>
        </div>
        <CompanyDataTable<Record<string, unknown>>
          rows={appList.slice(0, 6)}
          getRowKey={(r, i) => String(r.id ?? i)}
          emptyTitle="No applications yet"
          emptyMessage="Incoming candidate applications will appear here."
          columns={[
            { key: 'cand', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || r.applicantName || 'Candidate')}</span> },
            { key: 'job', header: 'Position', render: (r) => String(r.jobTitle || '—') },
            { key: 'stage', header: 'Stage', render: (r) => <span className={companyRoleStyles.badge}>{String(r.stage || r.status || 'APPLIED')}</span> },
          ]}
        />
      </section>
    </div>
  );
};

export type RecruiterPipelineView = 'jobs' | 'job-details' | 'applications' | 'application-details' | 'pipeline' | 'candidates' | 'candidate-profile' | 'talent-pools' | 'screening' | 'calendar';

export const RecruiterPipelineSection: React.FC<{ view: RecruiterPipelineView }> = ({ view }) => {
  if (view === 'calendar') return <CompanyCalendarWorkspace />;
  if (view === 'talent-pools') return <CompanyTalentPoolWorkspace />;

  if (view === 'jobs' || view === 'job-details') {
    return (
      <CompanyResourceListView
        title="Recruiter Job Requisitions"
        emptyTitle="No jobs found"
        emptyMessage="Open company jobs will appear here."
        loader={() => companySharedRecruitmentApi.getJobs()}
        columns={[
          { key: 'title', header: 'Title', render: (r) => <span className="font-medium">{String(r.title || 'Untitled')}</span> },
          { key: 'loc', header: 'Location', render: (r) => String(r.location || 'Remote') },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'OPEN')}</span> },
        ]}
      />
    );
  }

  if (view === 'candidates' || view === 'candidate-profile') {
    return (
      <CompanyResourceListView
        title="Candidate Directory"
        emptyTitle="No candidates found"
        emptyMessage="Candidates in your company talent pipeline will appear here."
        loader={() => companySharedRecruitmentApi.getCandidates()}
        columns={[
          { key: 'name', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.name || r.fullName || 'Candidate')}</span> },
          { key: 'email', header: 'Email', render: (r) => String(r.email || '—') },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'ACTIVE')}</span> },
        ]}
      />
    );
  }

  return (
    <CompanyResourceListView
      title={view === 'screening' ? 'Candidate Screening' : view === 'pipeline' ? 'Recruitment Pipeline' : 'Applications'}
      emptyTitle="No applications found"
      emptyMessage="Applications in your recruitment pipeline will appear here."
      loader={() => companySharedRecruitmentApi.getApplications()}
      columns={[
        { key: 'cand', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || r.applicantName || 'Candidate')}</span> },
        { key: 'job', header: 'Position', render: (r) => String(r.jobTitle || '—') },
        { key: 'stage', header: 'Stage', render: (r) => <span className={companyRoleStyles.badge}>{String(r.stage || r.status || 'APPLIED')}</span> },
      ]}
    />
  );
};
