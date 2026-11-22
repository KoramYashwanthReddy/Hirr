import React from 'react';
import { Briefcase, MapPin, Users, Calendar } from 'lucide-react';
import { CompanyJobItem } from '../../../types/system-admin.types';

export interface CompanyDetailJobsTabProps {
  jobs: CompanyJobItem[];
}

export const CompanyDetailJobsTab: React.FC<CompanyDetailJobsTabProps> = ({ jobs }) => {
  if (jobs.length === 0) {
    return (
      <div className="py-12 text-center text-xs text-slate-400 bg-slate-50/50 rounded-2xl border border-dashed border-slate-200">
        <Briefcase className="w-8 h-8 mx-auto mb-2 text-slate-300" />
        <p className="font-semibold text-slate-600">No active or archived job postings</p>
        <p className="text-[11px] text-slate-400 mt-0.5">This company has not created any job listings yet.</p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between text-xs text-slate-500 font-semibold px-1">
        <span>Job Listings ({jobs.length})</span>
        <span className="font-mono text-[11px]">Employer Requisitions</span>
      </div>

      <div className="space-y-2.5">
        {jobs.map((job) => (
          <div
            key={job.id}
            className="p-3.5 rounded-2xl border border-slate-200/90 bg-white hover:border-blue-300 transition-all shadow-2xs flex flex-col sm:flex-row sm:items-center justify-between gap-3"
          >
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <span className="font-bold text-slate-900 text-xs truncate">{job.title}</span>
                <span className={`px-2 py-0.5 rounded text-[10px] font-bold border ${
                  job.status === 'ACTIVE' || job.status === 'OPEN'
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-slate-100 text-slate-600 border-slate-200'
                }`}>
                  {job.status || 'ACTIVE'}
                </span>
              </div>
              <div className="flex items-center gap-3 text-[11px] text-slate-500 mt-1">
                {job.department && <span>{job.department}</span>}
                {job.location && (
                  <span className="flex items-center gap-1">
                    <MapPin className="w-3 h-3 text-slate-400" />
                    <span>{job.location}</span>
                  </span>
                )}
                {job.type && <span className="font-mono">{job.type}</span>}
              </div>
            </div>

            <div className="flex items-center gap-3 self-end sm:self-auto text-xs shrink-0 font-mono text-[11px]">
              <span className="flex items-center gap-1 text-slate-600 font-bold">
                <Users className="w-3.5 h-3.5 text-blue-600" />
                <span>{job.applicationsCount ?? 0} applicants</span>
              </span>
              {job.postedDate && (
                <span className="text-slate-400 flex items-center gap-1">
                  <Calendar className="w-3 h-3" />
                  <span>{job.postedDate}</span>
                </span>
              )}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
