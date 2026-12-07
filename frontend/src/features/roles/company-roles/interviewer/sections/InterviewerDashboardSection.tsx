import React from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyCalendarWorkspace, CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../../common/components';
import { CompanyResourceListView } from '../../common/components/recruitment/CompanyResourceListView';
import { companyInterviewerApi } from '../../common/api/company-interviewer.api';
import { useCompanyResource } from '../../common/hooks/useCompanyResource';

export const InterviewerDashboardSection: React.FC = () => {
  const dash = useCompanyResource(() => companyInterviewerApi.getDashboard(), []);
  const interviews = useCompanyResource(() => companyInterviewerApi.getInterviews(), []);

  if (dash.loading && interviews.loading) return <CompanyStateBanner variant="loading" title="Loading Interviewer Dashboard" />;
  if (dash.error?.status === 403) return <CompanyStateBanner variant="forbidden" title="Access Restricted" message={dash.error.message} />;

  const d = dash.data || {};
  const list = interviews.data || [];

  return (
    <div className="space-y-6">
      <CompanyStatGrid
        items={[
          { label: 'Upcoming Interviews', value: Number(d.upcomingInterviews ?? list.length), tone: 'blue' },
          { label: 'Pending Evaluations', value: Number(d.pendingEvaluations ?? 0), tone: 'amber' },
          { label: 'Completed This Week', value: Number(d.completedEvaluations ?? 0), tone: 'green' },
          { label: 'Total Assigned', value: list.length },
        ]}
      />
      <section className={companyRoleStyles.card}>
        <div className={companyRoleStyles.cardHeader}>
          <h2 className={companyRoleStyles.sectionTitle}>Assigned Interviews</h2>
          <Link to="/app/interviewer/interviews/" className={companyRoleStyles.secondaryBtn}>View All</Link>
        </div>
        <CompanyDataTable<Record<string, unknown>>
          rows={list.slice(0, 6)}
          getRowKey={(r, i) => String(r.id ?? r.interviewId ?? i)}
          emptyTitle="No interviews assigned"
          emptyMessage="Your scheduled candidate interviews will appear here."
          columns={[
            { key: 'candidate', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || 'Candidate')}</span> },
            { key: 'job', header: 'Role', render: (r) => String(r.jobTitle || '—') },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'SCHEDULED')}</span> },
            {
              key: 'act',
              header: 'Action',
              render: (r) => (
                <Link to={`/app/interviewer/evaluation-form/?interviewId=${r.id ?? r.interviewId}`} className={companyRoleStyles.secondaryBtn}>
                  Evaluate
                </Link>
              ),
            },
          ]}
        />
      </section>
    </div>
  );
};

export const InterviewerInterviewsSection: React.FC<{ view: 'interviews' | 'interview-details' | 'calendar' }> = ({ view }) => {
  const [params] = useSearchParams();
  const id = params.get('id') || params.get('interviewId');
  const detail = useCompanyResource(() => (id ? companyInterviewerApi.getInterviewDetail(id) : Promise.resolve(null)), [id]);
  const dossier = useCompanyResource(() => (id ? companyInterviewerApi.getPrepDossier(id) : Promise.resolve(null)), [id]);

  if (view === 'calendar') return <CompanyCalendarWorkspace />;

  if (view === 'interview-details' && id) {
    if (detail.loading) return <CompanyStateBanner variant="loading" title="Loading Interview Details" />;
    if (detail.error) return <CompanyStateBanner variant="error" title="Unable to load interview" message={detail.error.message} onRetry={() => void detail.reload()} />;
    const d = detail.data || {};
    return (
      <div className="space-y-6">
        <section className={`${companyRoleStyles.card} space-y-3 text-xs`}>
          <div className={companyRoleStyles.cardHeader}>
            <h2 className={companyRoleStyles.sectionTitle}>{String(d.candidateName || 'Interview Session')}</h2>
            <Link to={`/app/interviewer/evaluation-form/?interviewId=${id}`} className={companyRoleStyles.primaryBtn}>Open Evaluation Form</Link>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            <div><span className="text-[#71717A] block">Position</span><strong>{String(d.jobTitle || '—')}</strong></div>
            <div><span className="text-[#71717A] block">Round</span><strong>{String(d.roundName || d.interviewType || '—')}</strong></div>
            <div><span className="text-[#71717A] block">Status</span><strong>{String(d.status || 'SCHEDULED')}</strong></div>
            <div><span className="text-[#71717A] block">Scheduled</span><strong>{d.scheduledAt ? new Date(String(d.scheduledAt)).toLocaleString() : '—'}</strong></div>
          </div>
        </section>
        {dossier.data && (
          <section className={`${companyRoleStyles.card} space-y-2 text-xs`}>
            <h3 className={companyRoleStyles.sectionTitle}>Interview Prep Dossier</h3>
            <p className="text-[#52525B] dark:text-[#A1A1AA]">{String(dossier.data.summary || dossier.data.focusAreas || 'Review candidate resume and role rubric before joining.')}</p>
          </section>
        )}
      </div>
    );
  }

  return (
    <CompanyResourceListView
      title="My Interviews"
      emptyTitle="No interviews scheduled"
      emptyMessage="Assigned interviews will appear here."
      loader={() => companyInterviewerApi.getInterviews()}
      columns={[
        { key: 'candidate', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || 'Candidate')}</span> },
        { key: 'job', header: 'Position', render: (r) => String(r.jobTitle || '—') },
        { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'SCHEDULED')}</span> },
        {
          key: 'act',
          header: 'Actions',
          render: (r) => (
            <div className="flex gap-2">
              <Link to={`/app/interviewer/interview-details/?id=${r.id ?? r.interviewId}`} className={companyRoleStyles.secondaryBtn}>Details</Link>
              <Link to={`/app/interviewer/evaluation-form/?interviewId=${r.id ?? r.interviewId}`} className={companyRoleStyles.primaryBtn}>Evaluate</Link>
            </div>
          ),
        },
      ]}
    />
  );
};
