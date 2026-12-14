import React, { useMemo, useState } from 'react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyCalendarWorkspace, CompanyDataTable, CompanyStateBanner } from '../../common/components';
import { CompanyTalentPoolWorkspace } from '../../common/components/talent-pool/CompanyTalentPoolWorkspace';
import { EnterpriseKanbanBoard } from '../../../../../shared/pipeline/EnterpriseKanbanBoard';
import { useOwnerResource } from '../hooks/useOwnerResource';
import { ownerRecruitmentApi } from '../api/owner-recruitment.api';

export type RecruitmentView = 'jobs' | 'applications' | 'pipeline' | 'interviews' | 'calendar' | 'candidates' | 'talent-pool';

export interface OwnerRecruitmentSectionProps {
  view: RecruitmentView;
}

type GenericRecRow = Record<string, unknown> & { id?: number | string };
type ListRecruitmentView = Exclude<RecruitmentView, 'calendar' | 'talent-pool' | 'pipeline'>;

const VIEW_TITLES: Record<ListRecruitmentView, string> = {
  jobs: 'Company Job Postings',
  applications: 'Candidate Applications',
  interviews: 'Scheduled Interviews',
  candidates: 'Company Candidates',
};

const OwnerRecruitmentListSection: React.FC<{ view: ListRecruitmentView }> = ({ view }) => {
  const [query, setQuery] = useState('');
  const resource = useOwnerResource(async (): Promise<GenericRecRow[]> => {
    switch (view) {
      case 'jobs': return (await ownerRecruitmentApi.getJobs()) as GenericRecRow[];
      case 'applications': return (await ownerRecruitmentApi.getApplications()) as GenericRecRow[];
      case 'interviews': return (await ownerRecruitmentApi.getInterviews()) as GenericRecRow[];
      case 'candidates': return (await ownerRecruitmentApi.getCandidates()) as GenericRecRow[];
    }
  }, [view]);

  const filteredRows = useMemo(() => {
    const rows = resource.data || [];
    const q = query.trim().toLowerCase();
    if (!q) return rows;
    return rows.filter((r) => JSON.stringify(r).toLowerCase().includes(q));
  }, [resource.data, query]);

  if (resource.loading) return <CompanyStateBanner variant="loading" title={`Loading ${VIEW_TITLES[view]}`} />;
  if (resource.error) {
    return (
      <CompanyStateBanner
        variant={resource.error.status === 403 ? 'forbidden' : 'error'}
        title={resource.error.status === 403 ? 'Access Restricted' : `Unable to load ${VIEW_TITLES[view]}`}
        message={resource.error.message}
        correlationId={resource.error.correlationId}
        onRetry={resource.reload}
      />
    );
  }

  return (
    <section aria-labelledby="rec-section-title" className="space-y-4">
      <div className={companyRoleStyles.cardHeader}>
        <h2 id="rec-section-title" className={companyRoleStyles.sectionTitle}>{VIEW_TITLES[view]}</h2>
        <div className="w-full sm:w-64">
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Filter records..."
            aria-label="Filter records"
            className={companyRoleStyles.input}
          />
        </div>
      </div>
      <CompanyDataTable<GenericRecRow>
        rows={filteredRows}
        getRowKey={(r, i) => r.id ?? i}
        emptyTitle={`No ${VIEW_TITLES[view].toLowerCase()} found`}
        emptyMessage="Records for your active company will appear here."
        columns={[
          {
            key: 'primary',
            header: 'Name / Title',
            render: (r) => (
              <span className="font-medium">
                {String(r.title || r.candidateName || r.name || r.jobTitle || `#${r.id ?? ''}`)}
              </span>
            ),
          },
          {
            key: 'secondary',
            header: 'Details',
            render: (r) => String(r.location || r.candidateEmail || r.email || r.jobTitle || r.headline || '—'),
          },
          {
            key: 'status',
            header: 'Status / Date',
            render: (r) => (
              <span className={companyRoleStyles.badge}>
                {String(r.status || r.scheduledAt || r.appliedAt || r.createdAt || 'ACTIVE')}
              </span>
            ),
          },
        ]}
      />
    </section>
  );
};

export const OwnerRecruitmentSection: React.FC<OwnerRecruitmentSectionProps> = ({ view }) => {
  if (view === 'pipeline') return <EnterpriseKanbanBoard initialDomain="RECRUITMENT_APPLICATIONS" />;
  if (view === 'calendar') return <CompanyCalendarWorkspace />;
  if (view === 'talent-pool') return <CompanyTalentPoolWorkspace />;
  return <OwnerRecruitmentListSection view={view} />;
};
