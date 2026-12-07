import React, { useState } from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyJobDto, JobActivityDto, JobLifecycleAction } from '../../types/company-jobs.types';

export interface TeamAssigneeOption {
  userId: number;
  label: string;
}

export interface CompanyJobDetailDrawerProps {
  job: CompanyJobDto | null;
  activity: JobActivityDto[];
  jobForm: Record<string, unknown> | null;
  teamMembers: TeamAssigneeOption[];
  busyAction: string | null;
  shareUrl: string | null;
  onClose: () => void;
  onEdit: (job: CompanyJobDto) => void;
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

export const CompanyJobDetailDrawer: React.FC<CompanyJobDetailDrawerProps> = ({
  job, activity, jobForm, teamMembers, busyAction, shareUrl,
  onClose, onEdit, onLifecycle, onDelete, onAssignRecruiter, onAssignHiringManager, onShare,
}) => {
  const [approvalNotes, setApprovalNotes] = useState('');
  if (!job) return null;

  const actions = getAllowedActions(job.status);
  const breakdown = job.statusBreakdown ? Object.entries(job.statusBreakdown) : [];

  return (
    <div className="fixed inset-0 z-40 flex justify-end bg-black/40" role="dialog" aria-modal="true" aria-labelledby="job-drawer-title">
      <aside className="w-full max-w-2xl h-full overflow-y-auto bg-[#FFFFFF] dark:bg-[#111113] border-l border-[#E4E4E7] dark:border-[#27272A] p-6 space-y-5">
        <div className={companyRoleStyles.cardHeader}>
          <div>
            <p className="text-xs font-mono text-[#71717A]">{job.reqCode || `JOB-${job.id}`}</p>
            <h2 id="job-drawer-title" className={companyRoleStyles.sectionTitle}>{job.title}</h2>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>Close</button>
        </div>

        <div className="flex flex-wrap gap-2 items-center text-xs">
          <span className={companyRoleStyles.badge}>{job.status || 'DRAFT'}</span>
          {job.isExpiringSoon && <span className="px-2 py-0.5 rounded bg-amber-100 text-amber-800 dark:bg-amber-900/40 dark:text-amber-300 font-medium">Expiring Soon</span>}
          {job.department && <span className="text-[#71717A]">{job.department}</span>}
          {job.location && <span className="text-[#71717A]">• {job.location}</span>}
          {job.workMode && <span className="text-[#71717A]">• {job.workMode}</span>}
          {job.employmentType && <span className="text-[#71717A]">• {job.employmentType}</span>}
          {job.salaryRange && <span className="font-medium text-[#2563EB]">• {job.salaryRange}</span>}
        </div>

        <div className="flex flex-wrap gap-2">
          <button type="button" onClick={() => onEdit(job)} className={companyRoleStyles.secondaryBtn} disabled={Boolean(busyAction)}>Edit</button>
          <button type="button" onClick={() => onShare(job.id)} className={companyRoleStyles.secondaryBtn} disabled={Boolean(busyAction)}>Share Link</button>
          {actions.map(({ action, label }) => (
            <button
              key={action}
              type="button"
              onClick={() => onLifecycle(job.id, action, approvalNotes.trim() || undefined)}
              disabled={Boolean(busyAction)}
              className={action === 'publish' || action === 'approve' ? companyRoleStyles.primaryBtn : companyRoleStyles.secondaryBtn}
            >
              {busyAction === action ? '...' : label}
            </button>
          ))}
          <button type="button" onClick={() => onDelete(job.id)} disabled={Boolean(busyAction)} className="px-3 py-1.5 rounded-lg text-xs font-medium text-[#DC2626] border border-[#FECACA] dark:border-[#7F1D1D]">Delete</button>
        </div>

        {shareUrl && <div className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-xs break-all"><span className="font-semibold">Share URL: </span>{shareUrl}</div>}

        {(job.status === 'PENDING_APPROVAL' || job.status === 'DRAFT') && (
          <input value={approvalNotes} onChange={(e) => setApprovalNotes(e.target.value)} placeholder="Optional approval / rejection notes..." className={companyRoleStyles.input} />
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <label className="block text-xs text-[#71717A]">
            Assigned Recruiter
            <select value={job.assignedRecruiterId ?? ''} onChange={(e) => e.target.value && onAssignRecruiter(job.id, Number(e.target.value))} disabled={Boolean(busyAction)} className={`${companyRoleStyles.input} mt-1`}>
              <option value="">Unassigned</option>
              {teamMembers.map((m) => <option key={m.userId} value={m.userId}>{m.label}</option>)}
            </select>
          </label>
          <label className="block text-xs text-[#71717A]">
            Hiring Manager
            <select value={job.assignedHiringManagerId ?? ''} onChange={(e) => e.target.value && onAssignHiringManager(job.id, Number(e.target.value))} disabled={Boolean(busyAction)} className={`${companyRoleStyles.input} mt-1`}>
              <option value="">Unassigned</option>
              {teamMembers.map((m) => <option key={m.userId} value={m.userId}>{m.label}</option>)}
            </select>
          </label>
        </div>

        {breakdown.length > 0 && (
          <div>
            <h3 className="text-xs font-semibold uppercase text-[#71717A] mb-2">Applicant Pipeline Breakdown</h3>
            <div className="flex flex-wrap gap-2">
              {breakdown.map(([stage, count]) => (
                <span key={stage} className={companyRoleStyles.badge}>{stage}: {count}</span>
              ))}
            </div>
          </div>
        )}

        {job.description && <div><h3 className="text-xs font-semibold uppercase text-[#71717A] mb-1">Description</h3><p className="text-sm whitespace-pre-wrap">{job.description}</p></div>}
        {job.responsibilities && <div><h3 className="text-xs font-semibold uppercase text-[#71717A] mb-1">Responsibilities</h3><p className="text-sm whitespace-pre-wrap">{job.responsibilities}</p></div>}
        {job.requirements && <div><h3 className="text-xs font-semibold uppercase text-[#71717A] mb-1">Requirements</h3><p className="text-sm whitespace-pre-wrap">{job.requirements}</p></div>}

        {jobForm && (
          <div className="p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-xs">
            <span className="font-semibold">Application Form: </span>
            {String(jobForm.name || jobForm.title || `Form #${String(jobForm.id || job.dynamicFormId || '')}`)}
          </div>
        )}

        <div>
          <h3 className="text-xs font-semibold uppercase text-[#71717A] mb-2">Recent Activity</h3>
          {activity.length === 0 ? <p className="text-xs text-[#71717A]">No activity recorded yet.</p> : (
            <ul className="space-y-2">
              {activity.map((item, idx) => (
                <li key={item.id ?? idx} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-xs">
                  <div className="font-semibold">{item.action || 'UPDATED'}</div>
                  <div className="text-[#71717A]">{item.details || item.actorEmail || item.actorName || '—'}</div>
                </li>
              ))}
            </ul>
          )}
        </div>
      </aside>
    </div>
  );
};
