import React from 'react';
import {
  Briefcase,
  Building2,
  MapPin,
  Users,
  Eye,
  DollarSign,
  ExternalLink,
  Calendar,
  Layers,
  Sparkles,
  CheckCircle2,
  Clock,
} from 'lucide-react';
import { SystemAdminJobItem } from '../../types/system-admin.types';

export interface SystemAdminJobCardProps {
  job: SystemAdminJobItem;
  onSelect: (job: SystemAdminJobItem) => void;
}

export const SystemAdminJobCard: React.FC<SystemAdminJobCardProps> = ({ job, onSelect }) => {
  const initials = (job.title || 'Job')
    .split(' ')
    .filter(Boolean)
    .map((word) => word[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  const isActive = job.status === 'ACTIVE' || job.status === 'PUBLISHED';
  const isPaused = job.status === 'PAUSED';

  const formattedDate = job.createdAt
    ? String(job.createdAt).slice(0, 10)
    : 'Recently';

  const skillList = job.skills
    ? job.skills.split(',').map((s) => s.trim()).filter(Boolean).slice(0, 2).join(', ')
    : null;

  return (
    <div className="relative h-[155px] w-full group">
      <div
        onClick={() => onSelect(job)}
        className="absolute inset-x-0 top-0 bg-white rounded-2xl p-4 border border-slate-200/90 shadow-2xs min-h-[155px] flex flex-col justify-between transition-all duration-300 ease-[cubic-bezier(0.16,1,0.3,1)] group-hover:shadow-2xl group-hover:border-blue-400 group-hover:scale-[1.02] group-hover:z-30 group-hover:-translate-y-1.5 cursor-pointer"
      >
        {/* Top Content: Avatar, Job Title, Company, Status */}
        <div>
          <div className="flex items-start justify-between gap-2.5">
            <div className="flex items-center gap-3 min-w-0">
              <div className="w-10 h-10 rounded-xl bg-blue-600 text-white font-bold text-xs flex items-center justify-center shrink-0 shadow-xs">
                {initials}
              </div>
              <div className="min-w-0">
                <div className="font-bold text-slate-900 text-sm truncate leading-snug group-hover:text-blue-600 transition-colors">
                  {job.title}
                </div>
                <div className="text-[11px] font-mono text-slate-400 truncate flex items-center gap-1.5">
                  <span className="truncate">{job.company}</span>
                  <span>•</span>
                  <span>REQ-#{job.id}</span>
                </div>
              </div>
            </div>

            <span
              className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider shrink-0 ${
                isActive
                  ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                  : isPaused
                  ? 'bg-amber-50 text-amber-700 border border-amber-200'
                  : 'bg-slate-100 text-slate-600 border border-slate-200'
              }`}
            >
              <span className={`w-1.5 h-1.5 rounded-full ${isActive ? 'bg-emerald-500' : isPaused ? 'bg-amber-500' : 'bg-slate-400'}`} />
              <span>{job.status}</span>
            </span>
          </div>

          <div className="mt-2.5 flex items-center gap-2 flex-wrap">
            {job.department && (
              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded text-xs font-bold border bg-blue-50/70 text-blue-700 border-blue-200">
                <span>{job.department}</span>
              </span>
            )}
            <span className="inline-flex items-center gap-1 text-[11px] font-medium text-slate-500">
              <Briefcase className="w-3 h-3 text-slate-400" />
              <span>{job.openingsCount ?? 1} openings</span>
            </span>
          </div>
        </div>

        {/* Resting Bottom Bar: Applications Count & Creation Date */}
        <div className="pt-2.5 border-t border-slate-100 flex items-center justify-between gap-2">
          <span className="text-[11px] font-semibold text-slate-700 flex items-center gap-1.5">
            <Users className="w-3.5 h-3.5 text-slate-400" />
            <span>{job.applicationsCount ?? 0} applicants</span>
          </span>
          <span className="text-[11px] font-mono text-slate-400 flex items-center gap-1 shrink-0">
            <Calendar className="w-3 h-3 text-slate-400" />
            <span>{formattedDate}</span>
          </span>
        </div>

        {/* Microsoft Store Style Smooth Hover Expansion */}
        <div className="grid grid-rows-[0fr] group-hover:grid-rows-[1fr] transition-[grid-template-rows] duration-300 ease-[cubic-bezier(0.16,1,0.3,1)]">
          <div className="overflow-hidden">
            <div className="pt-3 opacity-0 -translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition-all duration-300 ease-out delay-75 space-y-2.5">
              {/* Quick Summary Info Grid */}
              <div className="grid grid-cols-2 gap-2 text-[11px] bg-slate-50 p-2.5 rounded-xl border border-slate-100">
                <div className="flex items-center gap-1.5 text-slate-700 truncate">
                  <DollarSign className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
                  <span className="truncate font-semibold text-emerald-700">
                    {job.salaryRange || 'Disclosed in review'}
                  </span>
                </div>
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <Eye className="w-3.5 h-3.5 text-violet-600 shrink-0" />
                  <span className="truncate font-medium">{job.viewsCount ?? 0} views</span>
                </div>
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <MapPin className="w-3.5 h-3.5 text-blue-600 shrink-0" />
                  <span className="truncate font-medium">{job.location || 'Remote'}</span>
                </div>
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <Sparkles className="w-3.5 h-3.5 text-amber-500 shrink-0" />
                  <span className="truncate font-medium text-[10px]" title={skillList || job.employmentType || 'General'}>
                    {skillList || job.employmentType || 'Full-time'}
                  </span>
                </div>
              </div>

              {/* Action Button: Opens the complete page on click */}
              <div className="flex items-center gap-2 pt-0.5">
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onSelect(job);
                  }}
                  className="flex-1 py-1.5 px-3 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs transition-colors cursor-pointer flex items-center justify-center gap-1.5 shadow-xs shadow-blue-600/20"
                >
                  <span>Open Full Job Details</span>
                  <ExternalLink className="w-3 h-3" />
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
