import React, { useState } from 'react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import {
  CompanyCalendarWorkspace, CompanyNotificationsWorkspace, CompanyProfileSettingsPanel, CompanyStateBanner, CompanySupportWorkspace,
} from '../../common/components';
import { CompanyIntelligenceWorkspace } from '../../common/components/intelligence/CompanyIntelligenceWorkspace';
import { CompanyResourceListView } from '../../common/components/recruitment/CompanyResourceListView';
import { companyHiringManagerApi } from '../../common/api/company-hiring-manager.api';
import { companySharedRecruitmentApi } from '../../common/api/company-shared-recruitment.api';
import { useCompanyResource } from '../../common/hooks/useCompanyResource';

export type HiringManagerSecondaryView = 'candidates' | 'decisions' | 'interviews' | 'calendar' | 'reports' | 'notifications' | 'support' | 'profile' | 'settings';

export const HiringManagerSecondarySection: React.FC<{ view: HiringManagerSecondaryView }> = ({ view }) => {
  const [decisionBusy, setDecisionBusy] = useState<number | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const profile = useCompanyResource(() => companyHiringManagerApi.getProfile(), []);

  if (view === 'calendar') return <CompanyCalendarWorkspace />;
  if (view === 'reports') return <CompanyIntelligenceWorkspace mode="analytics" />;
  if (view === 'support') return <CompanySupportWorkspace />;
  if (view === 'settings') return <CompanyProfileSettingsPanel />;

  if (view === 'profile') {
    if (profile.loading) return <CompanyStateBanner variant="loading" title="Loading Profile" />;
    if (profile.error) return <CompanyStateBanner variant="error" title="Unable to load profile" message={profile.error.message} onRetry={() => void profile.reload()} />;
    const d = profile.data || {};
    return (
      <section className={`${companyRoleStyles.card} space-y-2 text-xs`}>
        <h2 className={companyRoleStyles.sectionTitle}>{String(d.name || d.fullName || 'Hiring Manager Profile')}</h2>
        <div className="text-[#52525B] dark:text-[#A1A1AA]">{String(d.email || '—')} &bull; {String(d.department || 'Hiring')}</div>
      </section>
    );
  }

  if (view === 'interviews') {
    return (
      <CompanyResourceListView
        title="Hiring Manager Interviews"
        emptyTitle="No interviews"
        emptyMessage="Interviews for your open positions will appear here."
        loader={() => companySharedRecruitmentApi.getInterviews()}
        columns={[
          { key: 'candidate', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || 'Candidate')}</span> },
          { key: 'job', header: 'Position', render: (r) => String(r.jobTitle || '—') },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'SCHEDULED')}</span> },
        ]}
      />
    );
  }

  if (view === 'notifications') {
    return <CompanyNotificationsWorkspace />;
  }

  const submitDecision = async (appId: number, decision: string) => {
    setDecisionBusy(appId);
    setNotice(null);
    try {
      await companyHiringManagerApi.submitDecision(appId, { decision, rationale: `Marked ${decision} by Hiring Manager` });
      setNotice(`Decision ${decision} recorded for application #${appId}.`);
    } finally {
      setDecisionBusy(null);
    }
  };

  return (
    <div className="space-y-4">
      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700">{notice}</div>}
      <CompanyResourceListView
        title={view === 'decisions' ? 'Hiring Decisions' : 'Candidate Applications'}
        emptyTitle="No candidates to review"
        emptyMessage="Candidates awaiting hiring manager review will appear here."
        loader={() => companyHiringManagerApi.getApplications()}
        columns={[
          { key: 'name', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || r.applicantName || 'Candidate')}</span> },
          { key: 'job', header: 'Position', render: (r) => String(r.jobTitle || '—') },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || r.stage || 'REVIEW')}</span> },
          {
            key: 'act',
            header: 'Decision',
            render: (r) => (
              <div className="flex gap-1.5">
                <button type="button" disabled={decisionBusy === Number(r.id)} onClick={() => void submitDecision(Number(r.id), 'APPROVE')} className={companyRoleStyles.secondaryBtn}>Approve</button>
                <button type="button" disabled={decisionBusy === Number(r.id)} onClick={() => void submitDecision(Number(r.id), 'REJECT')} className={`${companyRoleStyles.secondaryBtn} text-red-600`}>Reject</button>
              </div>
            ),
          },
        ]}
      />
    </div>
  );
};
