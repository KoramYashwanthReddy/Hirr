import React, { useMemo, useState } from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { ScreeningFormDto, ScreeningQuestionField } from '../../api/company-job-forms.api';
import { CompanyJobDto, JobActivityDto, JobLifecycleAction } from '../../types/company-jobs.types';
import { TeamAssigneeOption } from './CompanyJobDetailDrawer';
import { JobActivityTab, JobApplicationsTab, JobFormTab } from './CompanyJobDetailTabs';
import { JobDetailOverviewTab } from './JobDetailOverviewTab';
import { EnterpriseKanbanBoard } from '../../../../../../shared/pipeline/EnterpriseKanbanBoard';

type JobDetailTab = 'overview' | 'applications' | 'pipeline' | 'form' | 'activity';

export interface CompanyJobDetailViewProps {
  job: CompanyJobDto;
  activity: JobActivityDto[];
  jobForm: Record<string, unknown> | null;
  formTemplates: ScreeningFormDto[];
  jobApplications: Array<Record<string, unknown>>;
  teamMembers: TeamAssigneeOption[];
  busyAction: string | null;
  shareUrl: string | null;
  initialTab?: JobDetailTab;
  onBack: () => void;
  onEdit: (job: CompanyJobDto) => void;
  onSaveQuestions: (jobId: number, title: string, existingFormId: number | undefined, fields: ScreeningQuestionField[]) => Promise<void>;
  onPublishForm: (formId: number) => Promise<void>;
  onLifecycle: (jobId: number, action: JobLifecycleAction, notes?: string) => Promise<void>;
  onDelete: (jobId: number) => Promise<void>;
  onAssignRecruiter: (jobId: number, userId: number) => Promise<void>;
  onAssignHiringManager: (jobId: number, userId: number) => Promise<void>;
  onShare: (jobId: number) => Promise<void>;
}

function getAllowedActions(status?: string): Array<{ action: JobLifecycleAction; label: string }> {
  const s = (status || '').toUpperCase();
  const actions: Array<{ action: JobLifecycleAction; label: string }> = [];
  if (s === 'DRAFT' || s === 'REJECTED') actions.push({ action: 'submit-approval', label: 'Submit Approval' }, { action: 'publish', label: 'Publish' });
  if (s === 'PENDING_APPROVAL') actions.push({ action: 'approve', label: 'Approve' }, { action: 'reject', label: 'Reject' });
  if (s === 'ACTIVE' || s === 'OPEN') actions.push({ action: 'pause', label: 'Pause' }, { action: 'close', label: 'Close' });
  if (s === 'PAUSED') actions.push({ action: 'resume', label: 'Resume' }, { action: 'close', label: 'Close' });
  if (s === 'CLOSED') actions.push({ action: 'reopen', label: 'Reopen' }, { action: 'archive', label: 'Archive' });
  actions.push({ action: 'duplicate', label: 'Duplicate' });
  return actions;
}

function deduplicateBreakdown(raw?: Record<string, number>): Array<[string, number]> {
  if (!raw) return [];
  const seen = new Set<string>();
  const result: Array<[string, number]> = [];
  for (const [key, val] of Object.entries(raw)) {
    const norm = key.toLowerCase().replace(/[^a-z]/g, '').replace('applications', '');
    if (seen.has(norm)) continue;
    seen.add(norm);
    result.push([key.replace(/([A-Z])/g, ' $1').replace(/^./, (c) => c.toUpperCase()).trim(), val]);
  }
  return result;
}

export const CompanyJobDetailView: React.FC<CompanyJobDetailViewProps> = ({
  job, activity, jobForm, formTemplates, jobApplications, teamMembers, busyAction, shareUrl, initialTab = 'overview',
  onBack, onEdit, onSaveQuestions, onPublishForm, onLifecycle, onDelete, onAssignRecruiter, onAssignHiringManager, onShare,
}) => {
  const [tab, setTab] = useState<JobDetailTab>(initialTab);
  React.useEffect(() => { setTab(initialTab); }, [initialTab, job.id]);
  const [approvalNotes, setApprovalNotes] = useState('');
  const actions = getAllowedActions(job.status);
  const breakdown = useMemo(() => deduplicateBreakdown(job.statusBreakdown), [job.statusBreakdown]);

  const tabs: Array<{ id: JobDetailTab; label: string }> = [
    { id: 'overview', label: 'Overview' },
    { id: 'applications', label: `Applications (${jobApplications.length || job.applicationsCount || 0})` },
    { id: 'pipeline', label: 'Kanban Pipeline' },
    { id: 'form', label: 'Application Form' },
    { id: 'activity', label: `Activity (${activity.length})` },
  ];

  return (
    <section aria-labelledby="job-detail-page-title" className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3">
        <div className="space-y-1">
          <button type="button" onClick={onBack} className="text-xs font-medium text-[#2563EB] hover:underline cursor-pointer">← Back to All Company Jobs</button>
          <div className="flex flex-wrap items-center gap-2.5">
            <h2 id="job-detail-page-title" className="text-xl font-bold tracking-tight font-space-grotesk">{job.title}</h2>
            <span className={companyRoleStyles.badge}>{job.status || 'DRAFT'}</span>
            {job.isExpiringSoon && <span className="px-2 py-0.5 rounded text-xs font-medium bg-amber-100 text-amber-800">Expiring Soon</span>}
          </div>
          <p className="text-xs text-[#71717A]">
            {[job.reqCode || `JOB-${job.id}`, job.categoryName, job.department, job.location, job.workMode, job.employmentType, job.experienceLevel].filter(Boolean).join(' · ')}
          </p>
        </div>
        <div className="flex flex-wrap gap-2 shrink-0">
          <button type="button" onClick={() => onEdit(job)} className={companyRoleStyles.secondaryBtn} disabled={Boolean(busyAction)}>Edit Job</button>
          <button type="button" onClick={() => void onShare(job.id)} className={companyRoleStyles.secondaryBtn} disabled={Boolean(busyAction)}>Share Link</button>
          <button type="button" onClick={() => void onDelete(job.id)} disabled={Boolean(busyAction)} className="px-3 py-1.5 rounded-lg text-xs font-medium text-[#DC2626] border border-[#FECACA]">Delete</button>
        </div>
      </div>

      <nav aria-label="Job Sections" className="flex flex-wrap gap-2 border-b border-[#E4E4E7] pb-3">
        {tabs.map((t) => (
          <button key={t.id} type="button" onClick={() => setTab(t.id)} className={`px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-colors cursor-pointer ${tab === t.id ? 'bg-[#2563EB] text-white' : 'bg-[#F4F4F5] text-[#52525B] hover:text-[#09090B]'}`}>
            {t.label}
          </button>
        ))}
      </nav>

      {shareUrl && <div className={`${companyRoleStyles.card} text-xs break-all`}><span className="font-semibold">Public Share Link: </span>{shareUrl}</div>}

      {tab === 'applications' && <JobApplicationsTab rows={jobApplications} />}
      {tab === 'pipeline' && <EnterpriseKanbanBoard initialDomain="RECRUITMENT_APPLICATIONS" initialJobId={job.id} />}
      {tab === 'form' && (
        <JobFormTab jobId={job.id} jobTitle={job.title} jobForm={jobForm} templates={formTemplates} saving={busyAction === 'form'} onSaveQuestions={onSaveQuestions} onPublishForm={onPublishForm} />
      )}
      {tab === 'activity' && <JobActivityTab activity={activity} />}
      {tab === 'overview' && (
        <JobDetailOverviewTab
          job={job} breakdown={breakdown} actions={actions} teamMembers={teamMembers}
          busyAction={busyAction} approvalNotes={approvalNotes} onApprovalNotesChange={setApprovalNotes}
          onLifecycle={onLifecycle} onAssignRecruiter={onAssignRecruiter} onAssignHiringManager={onAssignHiringManager}
          onOpenPipeline={() => setTab('pipeline')}
        />
      )}
    </section>
  );
};
