import React from 'react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyNotificationsWorkspace, CompanyProfileSettingsPanel, CompanyStateBanner } from '../../common/components';
import { CompanyIntelligenceWorkspace } from '../../common/components/intelligence/CompanyIntelligenceWorkspace';
import { CompanyResourceListView } from '../../common/components/recruitment/CompanyResourceListView';
import { companyRecruiterOpsApi } from '../../common/api/company-recruiter-ops.api';
import { companySharedRecruitmentApi } from '../../common/api/company-shared-recruitment.api';
import { useCompanyResource } from '../../common/hooks/useCompanyResource';

export type RecruiterSecondaryView =
  | 'interviews' | 'interview-details' | 'interview-scheduling' | 'feedback'
  | 'decisions' | 'offers' | 'offer-details' | 'calibration' | 'communications'
  | 'referrals' | 'tasks' | 'workflows' | 'analytics' | 'notifications' | 'profile' | 'settings';

export const RecruiterSecondarySection: React.FC<{ view: RecruiterSecondaryView }> = ({ view }) => {
  const calib = useCompanyResource(() => (view === 'calibration' ? companyRecruiterOpsApi.getCalibration() : Promise.resolve(null)), [view]);

  if (view === 'analytics') return <CompanyIntelligenceWorkspace mode="analytics" />;
  if (view === 'settings' || view === 'profile') return <CompanyProfileSettingsPanel />;
  if (view === 'notifications') return <CompanyNotificationsWorkspace />;

  if (view === 'calibration') {
    if (calib.loading) return <CompanyStateBanner variant="loading" title="Loading Calibration" />;
    if (calib.error) return <CompanyStateBanner variant="error" title="Unable to load calibration" message={calib.error.message} onRetry={() => void calib.reload()} />;
    return <CompanyStateBanner variant="empty" title="Interviewer Calibration" message="Calibration metrics and rubric alignment scores are synchronized with active scorecards." />;
  }

  if (view === 'interviews' || view === 'interview-details' || view === 'interview-scheduling' || view === 'feedback') {
    return (
      <CompanyResourceListView
        title={view === 'feedback' ? 'Interview Feedback' : 'Interview Scheduling & Sessions'}
        emptyTitle="No interviews"
        emptyMessage="Scheduled candidate interviews will appear here."
        loader={() => companySharedRecruitmentApi.getInterviews()}
        columns={[
          { key: 'cand', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || 'Candidate')}</span> },
          { key: 'job', header: 'Position', render: (r) => String(r.jobTitle || '—') },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'SCHEDULED')}</span> },
        ]}
      />
    );
  }

  if (view === 'decisions') {
    return (
      <CompanyResourceListView
        title="Hiring Decisions"
        emptyTitle="No hiring decisions"
        emptyMessage="Recorded hiring decisions will appear here."
        loader={() => companyRecruiterOpsApi.getDecisions()}
        columns={[
          { key: 'cand', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || r.applicationId || 'Decision')}</span> },
          { key: 'dec', header: 'Decision', render: (r) => <span className={companyRoleStyles.badge}>{String(r.decision || r.status || 'PENDING')}</span> },
        ]}
      />
    );
  }

  if (view === 'offers' || view === 'offer-details') {
    return (
      <CompanyResourceListView
        title="Candidate Offers"
        emptyTitle="No offers issued"
        emptyMessage="Extended job offers and approval statuses will appear here."
        loader={() => companyRecruiterOpsApi.getOffers()}
        columns={[
          { key: 'cand', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || r.title || 'Offer')}</span> },
          { key: 'comp', header: 'Compensation', render: (r) => String(r.compensation || r.salary || '—') },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'DRAFT')}</span> },
        ]}
      />
    );
  }

  if (view === 'communications') {
    return (
      <CompanyResourceListView
        title="Candidate Communications"
        emptyTitle="No messages sent"
        emptyMessage="Candidate email and messaging logs will appear here."
        loader={() => companyRecruiterOpsApi.getCommunications()}
        columns={[
          { key: 'subj', header: 'Subject', render: (r) => <span className="font-medium">{String(r.subject || r.templateName || 'Message')}</span> },
          { key: 'to', header: 'Recipient', render: (r) => String(r.recipientEmail || r.candidateName || '—') },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'SENT')}</span> },
        ]}
      />
    );
  }

  if (view === 'referrals') {
    return (
      <CompanyResourceListView
        title="Referral Campaigns"
        emptyTitle="No referral campaigns"
        emptyMessage="Active employee and network referral campaigns will appear here."
        loader={() => companyRecruiterOpsApi.getReferralCampaigns()}
        columns={[
          { key: 'name', header: 'Campaign', render: (r) => <span className="font-medium">{String(r.name || r.title || 'Campaign')}</span> },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'ACTIVE')}</span> },
        ]}
      />
    );
  }

  if (view === 'workflows') {
    return (
      <CompanyResourceListView
        title="Recruitment Workflows"
        emptyTitle="No workflows"
        emptyMessage="Automated hiring workflows will appear here."
        loader={() => companyRecruiterOpsApi.getWorkflows()}
        columns={[
          { key: 'name', header: 'Workflow', render: (r) => <span className="font-medium">{String(r.name || 'Workflow')}</span> },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'ACTIVE')}</span> },
        ]}
      />
    );
  }

  return (
    <CompanyResourceListView
      title="Recruiter Tasks & Next Actions"
      emptyTitle="No pending tasks"
      emptyMessage="Recommended hiring actions and recruiter tasks will appear here."
      loader={() => companyRecruiterOpsApi.getHiringActions()}
      columns={[
        { key: 'title', header: 'Action', render: (r) => <span className="font-medium">{String(r.title || r.actionType || 'Task')}</span> },
        { key: 'prio', header: 'Priority', render: (r) => <span className={companyRoleStyles.badge}>{String(r.priority || 'NORMAL')}</span> },
      ]}
    />
  );
};
