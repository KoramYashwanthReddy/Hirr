import React from 'react';
import { Send, Building2, MapPin, Calendar, Clock, CheckCircle2, AlertTriangle, FileText } from 'lucide-react';
import { UserJobApplicationItem } from '../../../types/system-admin.types';

export interface UserDetailApplicationsTabProps {
  applications: UserJobApplicationItem[];
  userRole: string;
}

export const UserDetailApplicationsTab: React.FC<UserDetailApplicationsTabProps> = ({ applications, userRole }) => {
  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'HIRED':
      case 'OFFERED':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'INTERVIEWING':
      case 'SCREENING':
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'REJECTED':
      case 'WITHDRAWN':
        return 'bg-rose-50 text-rose-700 border-rose-200';
      default:
        return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  };

  if (applications.length === 0) {
    return (
      <div className="bg-slate-50/80 rounded-2xl p-8 text-center border border-dashed border-slate-200">
        <div className="w-12 h-12 rounded-2xl bg-indigo-50 text-indigo-600 flex items-center justify-center mx-auto mb-3">
          <Send className="w-6 h-6" />
        </div>
        <div className="font-bold text-slate-800 text-sm">No Submitted Applications</div>
        <p className="text-xs text-slate-500 mt-1 max-w-sm mx-auto">
          {userRole === 'USER' || userRole === 'CANDIDATE'
            ? 'This candidate profile has not submitted any job applications to employer postings in the platform directory.'
            : `User account is registered under administrative role ${userRole}. Candidates and job seekers submit applications.`}
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between text-xs text-slate-500 px-1">
        <span>Showing {applications.length} submitted job applications</span>
        <span className="font-mono text-[11px] text-indigo-600 font-bold">Candidate Pipeline</span>
      </div>

      <div className="space-y-2.5 max-h-[380px] overflow-y-auto pr-1">
        {applications.map((app) => (
          <div key={app.id} className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-2xs hover:border-indigo-400 transition-colors">
            <div className="flex items-start justify-between gap-2">
              <div>
                <div className="font-bold text-slate-900 text-sm">{app.jobTitle}</div>
                <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-600 font-medium">
                  <Building2 className="w-3.5 h-3.5 text-slate-400" />
                  <span>{app.companyName || 'Enterprise Workspace'}</span>
                </div>
              </div>
              <span className={`px-2 py-0.5 rounded text-[11px] font-bold border ${getStatusBadge(app.status || 'APPLIED')}`}>
                {app.status || 'APPLIED'}
              </span>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 mt-3 pt-2.5 border-t border-slate-100 text-[11px] text-slate-600">
              <div className="flex items-center gap-1 truncate">
                <MapPin className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                <span className="truncate">{app.location || 'Remote'}</span>
              </div>
              <div className="flex items-center gap-1">
                <Clock className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                <span>{app.employmentType || 'Full-time'}</span>
              </div>
              <div className="flex items-center gap-1 text-slate-400 font-mono text-[10px] justify-end">
                <Calendar className="w-3 h-3" />
                <span>Applied {app.appliedDate || '2026-11-18'}</span>
              </div>
            </div>

            {app.coverLetterContent && (
              <div className="mt-2.5 p-2 bg-slate-50 rounded-lg border border-slate-100 text-[11px] text-slate-600 line-clamp-2">
                <FileText className="w-3 h-3 inline mr-1 text-slate-400" />
                <span>{app.coverLetterContent}</span>
              </div>
            )}
          </div>
        ))}
      </div>
    </div>
  );
};
