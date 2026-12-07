import React from 'react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyCalendarWorkspace } from '../../common/components';
import { CompanyResourceListView } from '../../common/components/recruitment/CompanyResourceListView';
import { companySharedRecruitmentApi } from '../../common/api/company-shared-recruitment.api';

export type CompanyAdminRecruitmentView = 'jobs' | 'applications' | 'pipeline' | 'interviews' | 'calendar';

export const CompanyAdminRecruitmentSection: React.FC<{ view: CompanyAdminRecruitmentView }> = ({ view }) => {
  if (view === 'calendar') return <CompanyCalendarWorkspace />;

  if (view === 'jobs') {
    return (
      <CompanyResourceListView
        title="Company Job Postings"
        emptyTitle="No job postings"
        emptyMessage="Published and draft company jobs will appear here."
        loader={() => companySharedRecruitmentApi.getJobs()}
        columns={[
          { key: 'title', header: 'Title', render: (r) => <span className="font-medium">{String(r.title || 'Untitled')}</span> },
          { key: 'dept', header: 'Department', render: (r) => String(r.department || '—') },
          { key: 'loc', header: 'Location', render: (r) => String(r.location || 'Remote') },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'DRAFT')}</span> },
        ]}
      />
    );
  }

  if (view === 'interviews') {
    return (
      <CompanyResourceListView
        title="Company Interviews"
        emptyTitle="No interviews scheduled"
        emptyMessage="Scheduled company interviews will appear here."
        loader={() => companySharedRecruitmentApi.getInterviews()}
        columns={[
          { key: 'candidate', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || r.candidateEmail || 'Candidate')}</span> },
          { key: 'job', header: 'Job', render: (r) => String(r.jobTitle || '—') },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'SCHEDULED')}</span> },
        ]}
      />
    );
  }

  return (
    <CompanyResourceListView
      title={view === 'pipeline' ? 'Hiring Pipeline' : 'Candidate Applications'}
      emptyTitle="No applications found"
      emptyMessage="Candidate applications in the company pipeline will appear here."
      loader={() => companySharedRecruitmentApi.getApplications()}
      columns={[
        { key: 'candidate', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || r.applicantName || 'Candidate')}</span> },
        { key: 'job', header: 'Position', render: (r) => String(r.jobTitle || '—') },
        { key: 'stage', header: 'Stage', render: (r) => <span className={companyRoleStyles.badge}>{String(r.stage || r.status || 'APPLIED')}</span> },
      ]}
    />
  );
};
