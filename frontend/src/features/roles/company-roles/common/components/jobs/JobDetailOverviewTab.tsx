import React from 'react';
import { Briefcase, Users, Banknote, ShieldCheck, Kanban, Clock, Mail, CheckCircle2 } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import type { CompanyJobDto, JobLifecycleAction } from '../../types/company-jobs.types';
import type { TeamAssigneeOption } from './CompanyJobDetailDrawer';

interface Props {
  job: CompanyJobDto;
  breakdown: Array<[string, number]>;
  actions: Array<{ action: JobLifecycleAction; label: string }>;
  teamMembers: TeamAssigneeOption[];
  busyAction: string | null;
  approvalNotes: string;
  onApprovalNotesChange: (v: string) => void;
  onLifecycle: (jobId: number, action: JobLifecycleAction, notes?: string) => Promise<void>;
  onAssignRecruiter: (jobId: number, userId: number) => Promise<void>;
  onAssignHiringManager: (jobId: number, userId: number) => Promise<void>;
  onOpenPipeline: () => void;
}

const fmtDate = (iso?: string) => (iso ? new Date(iso).toLocaleString() : null);

const SkillChips: React.FC<{ title: string; raw?: string }> = ({ title, raw }) => {
  if (!raw?.trim()) return null;
  const items = raw.split(',').map((s) => s.trim()).filter(Boolean);
  if (items.length === 0) return null;
  return (
    <div>
      <h4 className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-1.5">{title}</h4>
      <div className="flex flex-wrap gap-1.5">
        {items.map((skill) => (
          <span key={skill} className="px-2.5 py-0.5 rounded-full text-xs bg-slate-100 text-slate-700 border border-slate-200">{skill}</span>
        ))}
      </div>
    </div>
  );
};

export const JobDetailOverviewTab: React.FC<Props> = ({
  job, breakdown, actions, teamMembers, busyAction, approvalNotes,
  onApprovalNotesChange, onLifecycle, onAssignRecruiter, onAssignHiringManager, onOpenPipeline,
}) => {
  const compText = job.salaryRange || (job.salaryMin != null || job.salaryMax != null ? `${job.currency || ''} ${job.salaryMin ?? '—'} – ${job.salaryMax ?? '—'}`.trim() : 'Not disclosed');

  return (
    <div className="space-y-5">
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="rounded-2xl border border-slate-200/90 bg-white p-4 shadow-xs">
          <div className="flex items-center justify-between text-[10px] font-semibold uppercase tracking-wider text-slate-500">
            <span>Applications</span><Users className="w-4 h-4 text-blue-600" />
          </div>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900">{job.applicationsCount ?? 0}</div>
          <div className="mt-1 text-xs text-slate-500">{job.viewsCount ?? 0} views · {job.savedCount ?? 0} saved</div>
        </div>
        <div className="rounded-2xl border border-slate-200/90 bg-white p-4 shadow-xs">
          <div className="flex items-center justify-between text-[10px] font-semibold uppercase tracking-wider text-slate-500">
            <span>Openings</span><Briefcase className="w-4 h-4 text-emerald-600" />
          </div>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900">{job.openingsCount ?? 1}</div>
          <div className="mt-1 text-xs text-slate-500">{job.experienceRangeFormatted || job.experienceLevel || 'All levels'}</div>
        </div>
        <div className="rounded-2xl border border-slate-200/90 bg-white p-4 shadow-xs">
          <div className="flex items-center justify-between text-[10px] font-semibold uppercase tracking-wider text-slate-500">
            <span>Compensation</span><Banknote className="w-4 h-4 text-indigo-600" />
          </div>
          <div className="mt-2 text-base font-bold font-space-grotesk text-slate-900 leading-snug">{compText}</div>
          <div className="mt-1 text-xs text-slate-500">
            {[job.payPeriod, job.isSalaryNegotiable ? 'Negotiable' : null].filter(Boolean).join(' · ') || 'Standard'}
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200/90 bg-white p-4 shadow-xs">
          <div className="flex items-center justify-between text-[10px] font-semibold uppercase tracking-wider text-slate-500">
            <span>Governance &amp; Trust</span><ShieldCheck className="w-4 h-4 text-amber-600" />
          </div>
          <div className="mt-2 text-lg font-bold font-space-grotesk text-slate-900">{job.approvalStatus || job.status || '—'}</div>
          <div className="mt-1 text-xs text-slate-500 truncate">{job.trustBadgeLabel || job.jobAuthenticityStatus || 'Verified'}</div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-5 items-start">
        <div className="lg:col-span-2 space-y-5">
          {breakdown.length > 0 && (
            <section className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs space-y-3">
              <div className="flex items-center justify-between gap-2">
                <h3 className={companyRoleStyles.sectionTitle}>Applicant Pipeline Breakdown</h3>
                <button type="button" onClick={onOpenPipeline} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-blue-50 text-blue-700 border border-blue-200 hover:bg-blue-100 text-xs font-medium cursor-pointer">
                  <Kanban className="w-3.5 h-3.5" /> Open Kanban Pipeline
                </button>
              </div>
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
                {breakdown.map(([stage, count]) => (
                  <div key={stage} className="p-3 rounded-xl border border-slate-200/80 bg-slate-50/60 flex items-center justify-between text-xs">
                    <span className="text-slate-600">{stage}</span>
                    <span className="font-mono font-bold text-slate-900">{count}</span>
                  </div>
                ))}
              </div>
            </section>
          )}

          <section className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs space-y-4">
            <h3 className={companyRoleStyles.sectionTitle}>Role Specification &amp; Qualifications</h3>
            {job.subtitle && <p className="text-xs font-medium text-slate-600">{job.subtitle}</p>}
            {job.description && <div><h4 className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-1">Description</h4><p className="text-xs leading-relaxed text-slate-700 whitespace-pre-wrap">{job.description}</p></div>}
            {job.responsibilities && <div><h4 className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-1">Responsibilities</h4><p className="text-xs leading-relaxed text-slate-700 whitespace-pre-wrap">{job.responsibilities}</p></div>}
            {job.requirements && <div><h4 className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-1">Requirements &amp; Skills</h4><p className="text-xs leading-relaxed text-slate-700 whitespace-pre-wrap">{job.requirements}</p></div>}
            <SkillChips title="Required Skills" raw={job.requiredSkills || job.skills} />
            <SkillChips title="Preferred Skills" raw={job.preferredSkills} />
            {job.requiredQualifications && <div><h4 className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-1">Required Qualifications</h4><p className="text-xs text-slate-700 whitespace-pre-wrap">{job.requiredQualifications}</p></div>}
            {job.preferredQualifications && <div><h4 className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-1">Preferred Qualifications</h4><p className="text-xs text-slate-700 whitespace-pre-wrap">{job.preferredQualifications}</p></div>}
            {job.educationRequirement && <div><h4 className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-1">Education</h4><p className="text-xs text-slate-700">{job.educationRequirement}</p></div>}
            {job.certificationsRequirement && <div><h4 className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-1">Certifications</h4><p className="text-xs text-slate-700">{job.certificationsRequirement}</p></div>}
            {job.benefits && <div><h4 className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-1">Benefits &amp; Perks</h4><p className="text-xs text-slate-700 whitespace-pre-wrap">{job.benefits}</p></div>}
          </section>
        </div>

        <div className="space-y-5">
          <section className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs space-y-3">
            <h3 className={companyRoleStyles.sectionTitle}>Workflow &amp; Lifecycle</h3>
            {(job.status === 'PENDING_APPROVAL' || job.status === 'DRAFT') && (
              <input value={approvalNotes} onChange={(e) => onApprovalNotesChange(e.target.value)} placeholder="Optional approval / rejection notes..." className={companyRoleStyles.input} />
            )}
            <div className="flex flex-wrap gap-2">
              {actions.map(({ action, label }) => (
                <button key={action} type="button" onClick={() => void onLifecycle(job.id, action, approvalNotes.trim() || undefined)} disabled={Boolean(busyAction)} className={action === 'publish' || action === 'approve' ? companyRoleStyles.primaryBtn : companyRoleStyles.secondaryBtn}>
                  {label}
                </button>
              ))}
            </div>
            {job.approvedBy && <div className="text-xs text-slate-500 pt-2 border-t border-slate-100">Approved by <strong className="text-slate-800">{job.approvedBy}</strong>{job.approvedAt ? ` on ${fmtDate(job.approvedAt)}` : ''}</div>}
            {job.closeReason && <div className="text-xs text-rose-700 bg-rose-50 border border-rose-200 rounded-lg p-2.5">Close reason: {job.closeReason}</div>}
          </section>

          <section className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs space-y-3">
            <h3 className={companyRoleStyles.sectionTitle}>Team Ownership &amp; Settings</h3>
            <label className="block text-xs text-slate-600">Assigned Recruiter
              <select value={job.assignedRecruiterId ?? ''} onChange={(e) => e.target.value && void onAssignRecruiter(job.id, Number(e.target.value))} disabled={Boolean(busyAction)} className={`${companyRoleStyles.input} mt-1`}>
                <option value="">Unassigned</option>
                {teamMembers.map((m) => <option key={m.userId} value={m.userId}>{m.label}</option>)}
              </select>
            </label>
            <label className="block text-xs text-slate-600">Hiring Manager
              <select value={job.assignedHiringManagerId ?? ''} onChange={(e) => e.target.value && void onAssignHiringManager(job.id, Number(e.target.value))} disabled={Boolean(busyAction)} className={`${companyRoleStyles.input} mt-1`}>
                <option value="">Unassigned</option>
                {teamMembers.map((m) => <option key={m.userId} value={m.userId}>{m.label}</option>)}
              </select>
            </label>
            <div className="pt-2 border-t border-slate-100 space-y-1.5 text-xs text-slate-600">
              <div className="flex items-center justify-between"><span className="inline-flex items-center gap-1"><CheckCircle2 className="w-3.5 h-3.5 text-slate-400" /> Resume Required</span><span className="font-medium text-slate-900">{job.requireResume === false ? 'Optional' : 'Required'}</span></div>
              <div className="flex items-center justify-between"><span className="inline-flex items-center gap-1"><Mail className="w-3.5 h-3.5 text-slate-400" /> Auto-Reply</span><span className="font-medium text-slate-900">{job.autoReply === false ? 'Disabled' : 'Enabled'}</span></div>
              {job.applicationDeadline && <div className="flex items-center justify-between"><span className="inline-flex items-center gap-1"><Clock className="w-3.5 h-3.5 text-slate-400" /> Deadline</span><span className="font-medium text-slate-900">{job.applicationDeadline}</span></div>}
              {job.contactEmail && <div className="flex justify-between gap-2"><span>Contact</span><span className="font-medium text-slate-900 break-all">{job.contactEmail}</span></div>}
              {job.notificationEmail && <div className="flex justify-between gap-2"><span>Notify Email</span><span className="font-medium text-slate-900 break-all">{job.notificationEmail}</span></div>}
            </div>
          </section>

          <section className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs space-y-2.5">
            <h3 className={companyRoleStyles.sectionTitle}>Audit &amp; Lifecycle Metadata</h3>
            <dl className="space-y-1.5 text-xs">
              <div className="flex justify-between gap-2"><dt className="text-slate-500">Created By</dt><dd className="font-medium text-slate-900">{job.postedBy || '—'}</dd></div>
              <div className="flex justify-between gap-2"><dt className="text-slate-500">Created</dt><dd className="font-medium text-slate-900">{job.createdOnFormatted || fmtDate(job.createdAt) || '—'}</dd></div>
              {job.updatedAt && <div className="flex justify-between gap-2"><dt className="text-slate-500">Last Updated</dt><dd className="text-slate-700">{fmtDate(job.updatedAt)}</dd></div>}
              {job.publishedAt && <div className="flex justify-between gap-2"><dt className="text-slate-500">Published</dt><dd className="text-slate-700">{fmtDate(job.publishedAt)}</dd></div>}
              {job.expiresAt && <div className="flex justify-between gap-2"><dt className="text-slate-500">Expires</dt><dd className="text-slate-700">{fmtDate(job.expiresAt)}</dd></div>}
              {job.closedAt && <div className="flex justify-between gap-2"><dt className="text-slate-500">Closed</dt><dd className="text-slate-700">{fmtDate(job.closedAt)}</dd></div>}
              {job.promotionTier && <div className="flex justify-between gap-2"><dt className="text-slate-500">Promotion</dt><dd className="font-medium text-blue-700">{job.promotionTier}</dd></div>}
              <div className="flex justify-between gap-2"><dt className="text-slate-500">Record Version</dt><dd className="font-mono text-slate-700">v{job.version ?? 1}</dd></div>
            </dl>
          </section>
        </div>
      </div>
    </div>
  );
};
