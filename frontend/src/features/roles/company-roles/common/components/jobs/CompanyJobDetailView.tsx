import React, { useMemo, useState } from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { ScreeningFormDto, ScreeningQuestionField } from '../../api/company-job-forms.api';
import { CompanyJobDto, JobActivityDto, JobLifecycleAction } from '../../types/company-jobs.types';
import { CompanyStatGrid } from '../metrics/CompanyStatGrid';
import { TeamAssigneeOption } from './CompanyJobDetailDrawer';
import { JobActivityTab, JobApplicationsTab, JobFormTab } from './CompanyJobDetailTabs';

type JobDetailTab = 'overview' | 'applications' | 'form' | 'activity';

export interface CompanyJobDetailViewProps {
  job: CompanyJobDto;
  activity: JobActivityDto[];
  jobForm: Record<string, unknown> | null;
  formTemplates: ScreeningFormDto[];
  jobApplications: Array<Record<string, unknown>>;
  teamMembers: TeamAssigneeOption[];
  busyAction: string | null;
  shareUrl: string | null;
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
  job, activity, jobForm, formTemplates, jobApplications, teamMembers, busyAction, shareUrl,
  onBack, onEdit, onSaveQuestions, onPublishForm, onLifecycle, onDelete, onAssignRecruiter, onAssignHiringManager, onShare,
}) => {
  const [tab, setTab] = useState<JobDetailTab>('overview');
  const [approvalNotes, setApprovalNotes] = useState('');
  const actions = getAllowedActions(job.status);
  const breakdown = useMemo(() => deduplicateBreakdown(job.statusBreakdown), [job.statusBreakdown]);

  const tabs: Array<{ id: JobDetailTab; label: string }> = [
    { id: 'overview', label: 'Overview' },
    { id: 'applications', label: `Applications (${jobApplications.length || job.applicationsCount || 0})` },
    { id: 'form', label: 'Application Form' },
    { id: 'activity', label: `Activity (${activity.length})` },
  ];

  return (
    <section aria-labelledby="job-detail-page-title" className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3">
        <div className="space-y-1">
          <button type="button" onClick={onBack} className="text-xs font-medium text-[#2563EB] hover:underline">← Back to All Company Jobs</button>
          <div className="flex flex-wrap items-center gap-2.5">
            <h2 id="job-detail-page-title" className="text-xl font-bold tracking-tight">{job.title}</h2>
            <span className={companyRoleStyles.badge}>{job.status || 'DRAFT'}</span>
            {job.isExpiringSoon && <span className="px-2 py-0.5 rounded text-xs font-medium bg-amber-100 text-amber-800 dark:bg-amber-900/40 dark:text-amber-300">Expiring Soon</span>}
          </div>
          <p className="text-xs text-[#71717A]">{[job.reqCode || `JOB-${job.id}`, job.department, job.location, job.workMode, job.employmentType, job.experienceLevel].filter(Boolean).join(' · ')}</p>
        </div>
        <div className="flex flex-wrap gap-2 shrink-0">
          <button type="button" onClick={() => onEdit(job)} className={companyRoleStyles.secondaryBtn} disabled={Boolean(busyAction)}>Edit Job</button>
          <button type="button" onClick={() => onShare(job.id)} className={companyRoleStyles.secondaryBtn} disabled={Boolean(busyAction)}>Share Link</button>
          <button type="button" onClick={() => onDelete(job.id)} disabled={Boolean(busyAction)} className="px-3 py-1.5 rounded-lg text-xs font-medium text-[#DC2626] border border-[#FECACA] dark:border-[#7F1D1D]">Delete</button>
        </div>
      </div>

      <nav aria-label="Job Sections" className="flex flex-wrap gap-2 border-b border-[#E4E4E7] dark:border-[#27272A] pb-3">
        {tabs.map((t) => (
          <button key={t.id} type="button" onClick={() => setTab(t.id)} className={`px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-colors ${tab === t.id ? 'bg-[#2563EB] text-white' : 'bg-[#F4F4F5] dark:bg-[#18181B] text-[#52525B] dark:text-[#A1A1AA] hover:text-[#09090B] dark:hover:text-[#FAFAFA]'}`}>
            {t.label}
          </button>
        ))}
      </nav>

      {shareUrl && <div className={`${companyRoleStyles.card} text-xs break-all`}><span className="font-semibold">Public Share Link: </span>{shareUrl}</div>}

      {tab === 'applications' && <JobApplicationsTab rows={jobApplications} />}
      {tab === 'form' && (
        <JobFormTab
          jobId={job.id}
          jobTitle={job.title}
          jobForm={jobForm}
          templates={formTemplates}
          saving={busyAction === 'form'}
          onSaveQuestions={onSaveQuestions}
          onPublishForm={onPublishForm}
        />
      )}
      {tab === 'activity' && <JobActivityTab activity={activity} />}

      {tab === 'overview' && (
        <div className="space-y-5">
          <CompanyStatGrid items={[
            { label: 'Applications', value: job.applicationsCount ?? 0 },
            { label: 'Openings', value: job.openingsCount ?? 1 },
            { label: 'Compensation', value: job.salaryRange || 'Not specified' },
            { label: 'Approval', value: job.approvalStatus || job.status || '—' },
          ]} />
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-5 items-start">
            <div className="lg:col-span-2 space-y-5">
              {breakdown.length > 0 && (
                <section className={companyRoleStyles.card}>
                  <h3 className={`${companyRoleStyles.sectionTitle} mb-3`}>Applicant Pipeline Breakdown</h3>
                  <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
                    {breakdown.map(([stage, count]) => (
                      <div key={stage} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between text-xs">
                        <span className="text-[#71717A]">{stage}</span>
                        <span className="font-bold">{count}</span>
                      </div>
                    ))}
                  </div>
                </section>
              )}
              <section className={`${companyRoleStyles.card} space-y-4`}>
                <h3 className={companyRoleStyles.sectionTitle}>Role Specification</h3>
                {job.description && <div><h4 className="text-xs font-semibold uppercase text-[#71717A] mb-1">Description</h4><p className="text-sm whitespace-pre-wrap">{job.description}</p></div>}
                {job.responsibilities && <div><h4 className="text-xs font-semibold uppercase text-[#71717A] mb-1">Responsibilities</h4><p className="text-sm whitespace-pre-wrap">{job.responsibilities}</p></div>}
                {job.requirements && <div><h4 className="text-xs font-semibold uppercase text-[#71717A] mb-1">Requirements & Skills</h4><p className="text-sm whitespace-pre-wrap">{job.requirements}</p></div>}
              </section>
            </div>
            <div className="space-y-5">
              <section className={`${companyRoleStyles.card} space-y-3`}>
                <h3 className={companyRoleStyles.sectionTitle}>Workflow & Lifecycle</h3>
                {(job.status === 'PENDING_APPROVAL' || job.status === 'DRAFT') && (
                  <input value={approvalNotes} onChange={(e) => setApprovalNotes(e.target.value)} placeholder="Optional approval / rejection notes..." className={companyRoleStyles.input} />
                )}
                <div className="flex flex-wrap gap-2">
                  {actions.map(({ action, label }) => (
                    <button key={action} type="button" onClick={() => onLifecycle(job.id, action, approvalNotes.trim() || undefined)} disabled={Boolean(busyAction)} className={action === 'publish' || action === 'approve' ? companyRoleStyles.primaryBtn : companyRoleStyles.secondaryBtn}>
                      {busyAction === action ? '...' : label}
                    </button>
                  ))}
                </div>
              </section>
              <section className={`${companyRoleStyles.card} space-y-3`}>
                <h3 className={companyRoleStyles.sectionTitle}>Team Ownership</h3>
                <label className="block text-xs text-[#71717A]">Assigned Recruiter
                  <select value={job.assignedRecruiterId ?? ''} onChange={(e) => e.target.value && onAssignRecruiter(job.id, Number(e.target.value))} disabled={Boolean(busyAction)} className={`${companyRoleStyles.input} mt-1`}>
                    <option value="">Unassigned</option>
                    {teamMembers.map((m) => <option key={m.userId} value={m.userId}>{m.label}</option>)}
                  </select>
                </label>
                <label className="block text-xs text-[#71717A]">Hiring Manager
                  <select value={job.assignedHiringManagerId ?? ''} onChange={(e) => e.target.value && onAssignHiringManager(job.id, Number(e.target.value))} disabled={Boolean(busyAction)} className={`${companyRoleStyles.input} mt-1`}>
                    <option value="">Unassigned</option>
                    {teamMembers.map((m) => <option key={m.userId} value={m.userId}>{m.label}</option>)}
                  </select>
                </label>
                <dl className="pt-2 border-t border-[#E4E4E7] dark:border-[#27272A] space-y-2 text-xs">
                  {job.postedBy && <div className="flex justify-between gap-2"><dt className="text-[#71717A]">Posted By</dt><dd className="text-right font-medium">{job.postedBy}</dd></div>}
                  {job.contactEmail && <div className="flex justify-between gap-2"><dt className="text-[#71717A]">Contact</dt><dd className="text-right font-medium break-all">{job.contactEmail}</dd></div>}
                  {job.createdOnFormatted && <div className="flex justify-between gap-2"><dt className="text-[#71717A]">Created</dt><dd className="text-right font-medium">{job.createdOnFormatted}</dd></div>}
                </dl>
              </section>
            </div>
          </div>
        </div>
      )}
    </section>
  );
};
