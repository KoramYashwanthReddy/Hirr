import React from 'react';
import { Link } from 'react-router-dom';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../../common/components';
import { useCompanyResource } from '../../common/hooks/useCompanyResource';
import { companySharedRecruitmentApi } from '../../common/api/company-shared-recruitment.api';

export const CompanyAdminDashboardSection: React.FC = () => {
  const overview = useCompanyResource(() => companySharedRecruitmentApi.getAnalyticsOverview(), []);
  const jobs = useCompanyResource(() => companySharedRecruitmentApi.getJobs(), []);
  const audit = useCompanyResource(() => companySharedRecruitmentApi.getAuditLogs(), []);

  if (overview.loading && jobs.loading) {
    return <CompanyStateBanner variant="loading" title="Loading Company Admin Dashboard" />;
  }
  if (overview.error?.status === 403 || jobs.error?.status === 403) {
    return <CompanyStateBanner variant="forbidden" title="Access Restricted" message={overview.error?.message || jobs.error?.message} />;
  }

  const jobList = jobs.data || [];
  const summary = overview.data || {};
  const auditList = audit.data || [];

  return (
    <div className="space-y-6">
      <CompanyStatGrid
        items={[
          { label: 'Active Jobs', value: Number(summary.activeJobs ?? jobList.length), tone: 'blue' },
          { label: 'Total Applications', value: Number(summary.totalApplications ?? 0) },
          { label: 'Scheduled Interviews', value: Number(summary.scheduledInterviews ?? 0), tone: 'green' },
          { label: 'Audit Events', value: auditList.length },
        ]}
      />

      <section className={companyRoleStyles.card}>
        <div className={companyRoleStyles.cardHeader}>
          <h2 className={companyRoleStyles.sectionTitle}>Recent Job Postings</h2>
          <Link to="/app/company-admin/jobs/" className={companyRoleStyles.secondaryBtn}>View All Jobs</Link>
        </div>
        <CompanyDataTable<Record<string, unknown>>
          rows={jobList.slice(0, 6)}
          getRowKey={(r, i) => String(r.id ?? i)}
          emptyTitle="No job postings yet"
          emptyMessage="Company job postings will appear here."
          columns={[
            { key: 'title', header: 'Title', render: (r) => <span className="font-medium">{String(r.title || 'Untitled')}</span> },
            { key: 'location', header: 'Location', render: (r) => String(r.location || 'Remote') },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'DRAFT')}</span> },
          ]}
        />
      </section>
    </div>
  );
};
