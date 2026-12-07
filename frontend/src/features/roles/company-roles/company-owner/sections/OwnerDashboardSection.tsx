import React from 'react';
import { Link } from 'react-router-dom';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyStatGrid } from '../../common/components';
import { CompanyStateBanner } from '../../common/components';
import { CompanyDataTable } from '../../common/components';
import { useOwnerResource } from '../hooks/useOwnerResource';
import { ownerOverviewApi, AuditActivityRow } from '../api/owner-overview.api';
import { ownerRecruitmentApi, OwnerJobRow } from '../api/owner-recruitment.api';

export const OwnerDashboardSection: React.FC = () => {
  const overview = useOwnerResource(() => ownerOverviewApi.getAnalyticsOverview(), []);
  const jobs = useOwnerResource(() => ownerRecruitmentApi.getJobs(), []);
  const activity = useOwnerResource(() => ownerOverviewApi.getAuditLogs(), []);

  if (overview.loading && jobs.loading) {
    return <CompanyStateBanner variant="loading" title="Loading Company Owner Dashboard" />;
  }

  if (overview.error?.status === 403 || jobs.error?.status === 403) {
    return (
      <CompanyStateBanner
        variant="forbidden"
        title="Company Workspace Access Restricted"
        message={overview.error?.message || jobs.error?.message}
      />
    );
  }

  const jobList = jobs.data || [];
  const summary = overview.data || {};

  return (
    <div className="space-y-6">
      <CompanyStatGrid
        items={[
          { label: 'Active Jobs', value: Number(summary.activeJobs ?? jobList.length), tone: 'blue' },
          { label: 'Total Applications', value: Number(summary.totalApplications ?? 0) },
          { label: 'Scheduled Interviews', value: Number(summary.scheduledInterviews ?? 0), tone: 'green' },
          { label: 'Recent Audit Events', value: (activity.data || []).length },
        ]}
      />

      <section aria-labelledby="owner-recent-jobs" className={companyRoleStyles.card}>
        <div className={companyRoleStyles.cardHeader}>
          <h2 id="owner-recent-jobs" className={companyRoleStyles.sectionTitle}>Recent Job Postings</h2>
          <Link to="/app/company-owner/recruitment/jobs/" className={companyRoleStyles.secondaryBtn}>
            View All Jobs
          </Link>
        </div>
        {jobs.error ? (
          <CompanyStateBanner variant="error" title="Could not load jobs" message={jobs.error.message} onRetry={jobs.reload} />
        ) : (
          <CompanyDataTable<OwnerJobRow>
            rows={jobList.slice(0, 5)}
            getRowKey={(r) => r.id}
            emptyTitle="No job postings yet"
            emptyMessage="Jobs created by your team will appear here."
            columns={[
              { key: 'title', header: 'Title', render: (r) => <span className="font-medium">{r.title || 'Untitled'}</span> },
              { key: 'location', header: 'Location', render: (r) => r.location || 'Remote' },
              { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status || 'OPEN'}</span> },
            ]}
          />
        )}
      </section>

      <section aria-labelledby="owner-recent-activity" className={companyRoleStyles.card}>
        <div className={companyRoleStyles.cardHeader}>
          <h2 id="owner-recent-activity" className={companyRoleStyles.sectionTitle}>Recent Activity</h2>
          <Link to="/app/company-owner/audit-logs/" className={companyRoleStyles.secondaryBtn}>
            Full Audit Log
          </Link>
        </div>
        <CompanyDataTable<AuditActivityRow>
          rows={(activity.data || []).slice(0, 5)}
          getRowKey={(r, i) => r.id ?? i}
          emptyTitle="No recent activity"
          emptyMessage="Organization actions and security events will appear here."
          columns={[
            { key: 'action', header: 'Action', render: (r) => <span className="font-mono text-xs">{r.action || 'EVENT'}</span> },
            { key: 'actor', header: 'Actor', render: (r) => r.actorEmail || 'System' },
            { key: 'time', header: 'Timestamp', render: (r) => r.createdAt || '—' },
          ]}
        />
      </section>
    </div>
  );
};
