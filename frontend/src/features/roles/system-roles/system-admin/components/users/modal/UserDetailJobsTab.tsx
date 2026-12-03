import React from 'react';
import { Briefcase, MapPin, Users, Calendar, Clock, DollarSign, Building } from 'lucide-react';
import { UserJobPostingItem } from '../../../types/system-admin.types';

export interface UserDetailJobsTabProps {
  jobs: UserJobPostingItem[];
  userRole: string;
}

export const UserDetailJobsTab: React.FC<UserDetailJobsTabProps> = ({ jobs, userRole }) => {
  const isPosterRole = ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'SUPER_ADMIN', 'SYSTEM_ADMIN'].includes(userRole);

  if (jobs.length === 0) {
    return (
      <div className="bg-slate-50/80 rounded-2xl p-8 text-center border border-dashed border-slate-200">
        <div className="w-12 h-12 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center mx-auto mb-3">
          <Briefcase className="w-6 h-6" />
        </div>
        <div className="font-bold text-slate-800 text-sm">No Active Job Postings</div>
        <p className="text-xs text-slate-500 mt-1 max-w-sm mx-auto">
          {isPosterRole
            ? 'This enterprise administrator/recruiter has not authored or published any job requisitions in the platform directory.'
            : `User account has role ${userRole}. Job posting capabilities are designated for employer, recruiter, and administrator roles.`}
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between text-xs text-slate-500 px-1">
        <span>Showing {jobs.length} associated job postings</span>
        <span className="font-mono text-[11px] text-blue-600 font-bold">Live Platform Feed</span>
      </div>

      <div className="space-y-2.5 max-h-[380px] overflow-y-auto pr-1">
        {jobs.map((j) => (
          <div key={j.id} className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-2xs hover:border-blue-400 transition-colors">
            <div className="flex items-start justify-between gap-2">
              <div>
                <div className="font-bold text-slate-900 text-sm">{j.title}</div>
                <div className="flex items-center gap-2 mt-1 text-xs text-slate-500">
                  <span className="flex items-center gap-1 font-medium text-slate-700">
                    <Building className="w-3.5 h-3.5 text-slate-400" />
                    <span>{j.company || 'Independent'}</span>
                  </span>
                  {j.department && (
                    <>
                      <span>•</span>
                      <span>{j.department}</span>
                    </>
                  )}
                </div>
              </div>
              <span className={`px-2 py-0.5 rounded text-[11px] font-bold border ${
                j.status === 'PUBLISHED' || j.status === 'ACTIVE'
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                  : 'bg-amber-50 text-amber-700 border-amber-200'
              }`}>
                {j.status || 'PUBLISHED'}
              </span>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 mt-3 pt-2.5 border-t border-slate-100 text-[11px] text-slate-600">
              <div className="flex items-center gap-1 truncate">
                <MapPin className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                <span className="truncate">{j.location || 'Remote'}</span>
              </div>
              <div className="flex items-center gap-1 truncate">
                <Users className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                <span>{j.applicationsCount ?? 0} Applicants</span>
              </div>
              <div className="flex items-center gap-1 truncate">
                <DollarSign className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                <span className="truncate">{j.salaryRange || 'Undisclosed'}</span>
              </div>
              <div className="flex items-center gap-1 text-slate-400 font-mono text-[10px] justify-end">
                <Calendar className="w-3 h-3" />
                <span>{j.createdAt || 'N/A'}</span>
              </div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
