import React from 'react';
import { Briefcase, MapPin, Users, Kanban, Eye, Pencil, UserCheck } from 'lucide-react';
import type { CompanyJobDto } from '../../types/company-jobs.types';

interface Props {
  jobs: CompanyJobDto[];
  viewMode: 'table' | 'cards';
  onOpenDetail: (job: CompanyJobDto, tab?: 'overview' | 'pipeline') => void;
  onEdit: (job: CompanyJobDto) => void;
}

const statusClasses = (status?: string) => {
  const s = (status || 'DRAFT').toUpperCase();
  if (s === 'ACTIVE' || s === 'OPEN') return 'bg-emerald-50 text-emerald-700 border-emerald-200';
  if (s === 'PENDING_APPROVAL') return 'bg-amber-50 text-amber-700 border-amber-200';
  if (s === 'PAUSED') return 'bg-blue-50 text-blue-700 border-blue-200';
  if (s === 'CLOSED' || s === 'ARCHIVED') return 'bg-slate-100 text-slate-600 border-slate-200';
  return 'bg-slate-100 text-slate-700 border-slate-200';
};

const formatCompensation = (j: CompanyJobDto) => {
  if (j.salaryRange) return j.salaryRange;
  if (j.salaryMin != null || j.salaryMax != null) {
    const cur = j.currency || '';
    return `${cur} ${j.salaryMin ?? '—'} – ${j.salaryMax ?? '—'}`.trim();
  }
  return 'Not disclosed';
};

export const CompanyJobsEnterpriseBoard: React.FC<Props> = ({
  jobs, viewMode, onOpenDetail, onEdit,
}) => {
  if (jobs.length === 0) {
    return (
      <div className="rounded-2xl border border-slate-200/90 bg-white py-16 text-center text-xs text-slate-400">
        <Briefcase className="w-10 h-10 text-slate-300 mx-auto mb-3" />
        <p className="font-semibold text-slate-700">No job postings found</p>
        <p className="mt-1">Create a new requisition or adjust your filter criteria.</p>
      </div>
    );
  }

  if (viewMode === 'cards') {
    return (
      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
        {jobs.map((j) => (
          <article key={j.id} className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs flex flex-col justify-between gap-4 hover:border-blue-300 transition-colors">
            <div className="space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <span className="font-mono text-[10px] font-semibold px-2 py-0.5 rounded bg-slate-100 text-slate-600">
                  {j.reqCode || `JOB-${j.id}`}
                </span>
                <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-semibold border ${statusClasses(j.status)}`}>
                  {j.status || 'DRAFT'}
                </span>
              </div>
              <button type="button" onClick={() => onOpenDetail(j, 'overview')} className="text-left block w-full cursor-pointer">
                <h3 className="text-sm font-semibold text-slate-900 hover:text-blue-600 line-clamp-1">{j.title}</h3>
                <p className="text-xs text-slate-500 mt-0.5">{[j.department, j.employmentType, j.experienceLevel].filter(Boolean).join(' · ') || 'General'}</p>
              </button>
              <div className="flex flex-wrap gap-3 text-[11px] text-slate-500 pt-1">
                <span className="inline-flex items-center gap-1"><MapPin className="w-3.5 h-3.5" /> {[j.location, j.workMode].filter(Boolean).join(' · ') || '—'}</span>
                <span className="inline-flex items-center gap-1"><Users className="w-3.5 h-3.5" /> {j.applicationsCount ?? 0} applicants</span>
              </div>
              <div className="text-[11px] text-slate-500">
                Compensation: <span className="font-medium text-slate-700">{formatCompensation(j)}</span>
              </div>
            </div>

            <div className="pt-3 border-t border-slate-100 flex items-center justify-between gap-2">
              <button
                type="button"
                onClick={() => onOpenDetail(j, 'pipeline')}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-blue-50 text-blue-700 border border-blue-200 hover:bg-blue-100 text-xs font-medium cursor-pointer"
              >
                <Kanban className="w-3.5 h-3.5" /> Kanban Pipeline
              </button>
              <div className="flex items-center gap-1">
                <button type="button" onClick={() => onOpenDetail(j, 'overview')} className="p-1.5 rounded-lg text-slate-500 hover:bg-slate-100 cursor-pointer" title="Manage Job"><Eye className="w-4 h-4" /></button>
                <button type="button" onClick={() => onEdit(j)} className="p-1.5 rounded-lg text-slate-500 hover:bg-slate-100 cursor-pointer" title="Edit Job"><Pencil className="w-4 h-4" /></button>
              </div>
            </div>
          </article>
        ))}
      </div>
    );
  }

  return (
    <div className="rounded-2xl border border-slate-200/90 bg-white shadow-xs overflow-hidden">
      <div className="overflow-x-auto">
        <table className="w-full text-xs text-left">
          <thead>
            <tr className="border-b border-slate-200 bg-slate-50/70 text-[10px] font-semibold uppercase tracking-wider text-slate-500">
              <th className="py-3 px-4">Requisition &amp; Role</th>
              <th className="py-3 px-4">Department &amp; Team</th>
              <th className="py-3 px-4">Location &amp; Compensation</th>
              <th className="py-3 px-4">Applicants</th>
              <th className="py-3 px-4">Status</th>
              <th className="py-3 px-4 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {jobs.map((j) => (
              <tr key={j.id} className="hover:bg-slate-50/70 transition-colors">
                <td className="py-3.5 px-4">
                  <button type="button" onClick={() => onOpenDetail(j, 'overview')} className="text-left font-semibold text-slate-900 hover:text-blue-600 cursor-pointer">
                    {j.title}
                  </button>
                  <div className="flex flex-wrap items-center gap-2 mt-1">
                    <span className="font-mono text-[10px] px-1.5 py-0.5 rounded bg-slate-100 text-slate-600">{j.reqCode || `JOB-${j.id}`}</span>
                    {j.employmentType && <span className="text-[11px] text-slate-500">{j.employmentType}</span>}
                    {j.experienceLevel && <span className="text-[11px] text-slate-400">· {j.experienceLevel}</span>}
                  </div>
                </td>
                <td className="py-3.5 px-4">
                  <div className="font-medium text-slate-800">{j.department || '—'}</div>
                  <div className="text-[11px] text-slate-500 mt-0.5 inline-flex items-center gap-1">
                    <UserCheck className="w-3 h-3 text-slate-400" />
                    {j.assignedRecruiterName || j.assignedHiringManagerName || 'Unassigned'}
                  </div>
                </td>
                <td className="py-3.5 px-4">
                  <div className="text-slate-800">{[j.location, j.workMode].filter(Boolean).join(' · ') || '—'}</div>
                  <div className="text-[11px] text-slate-500 mt-0.5">{formatCompensation(j)}</div>
                </td>
                <td className="py-3.5 px-4">
                  <div className="font-mono font-semibold text-slate-900">{j.applicationsCount ?? 0}</div>
                  {j.openingsCount != null && <div className="text-[10px] text-slate-400">{j.openingsCount} opening(s)</div>}
                </td>
                <td className="py-3.5 px-4">
                  <div className="flex flex-col items-start gap-1">
                    <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-semibold border ${statusClasses(j.status)}`}>
                      {j.status || 'DRAFT'}
                    </span>
                    {j.isExpiringSoon && <span className="text-[10px] font-medium text-amber-700">Expiring soon</span>}
                  </div>
                </td>
                <td className="py-3.5 px-4 text-right whitespace-nowrap">
                  <div className="inline-flex items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => onOpenDetail(j, 'pipeline')}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-blue-200 bg-blue-50 text-blue-700 hover:bg-blue-100 text-[11px] font-medium cursor-pointer"
                      title="Open Job Kanban Pipeline"
                    >
                      <Kanban className="w-3.5 h-3.5" /> Pipeline
                    </button>
                    <button type="button" onClick={() => onOpenDetail(j, 'overview')} className="p-1.5 rounded-lg text-slate-500 hover:bg-slate-100 cursor-pointer" title="Manage Job"><Eye className="w-4 h-4" /></button>
                    <button type="button" onClick={() => onEdit(j)} className="p-1.5 rounded-lg text-slate-500 hover:bg-slate-100 cursor-pointer" title="Edit Job"><Pencil className="w-4 h-4" /></button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
