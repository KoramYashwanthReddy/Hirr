import React from 'react';
import {
  Users,
  Mail,
  Phone,
  Calendar,
  DollarSign,
  Tag,
  FileText,
  Clock,
  Briefcase,
} from 'lucide-react';
import { JobApplicationItem } from '../../types/system-admin.types';

export interface JobDetailApplicationsTabProps {
  applications: JobApplicationItem[];
  jobTitle?: string;
}

export const JobDetailApplicationsTab: React.FC<JobDetailApplicationsTabProps> = ({
  applications,
  jobTitle,
}) => {
  const getStatusBadge = (status?: string) => {
    switch (status) {
      case 'OFFER':
      case 'HIRED':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'INTERVIEW':
        return 'bg-violet-50 text-violet-700 border-violet-200';
      case 'SCREENING':
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'REJECTED':
      case 'WITHDRAWN':
        return 'bg-rose-50 text-rose-700 border-rose-200';
      default:
        return 'bg-amber-50 text-amber-700 border-amber-200';
    }
  };

  if (applications.length === 0) {
    return (
      <div className="bg-white rounded-3xl p-12 text-center border border-dashed border-slate-200 shadow-2xs">
        <div className="w-14 h-14 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center mx-auto mb-3.5">
          <Users className="w-7 h-7" />
        </div>
        <h3 className="font-display font-bold text-slate-800 text-base">No Applications Received Yet</h3>
        <p className="text-xs text-slate-500 mt-1 max-w-md mx-auto">
          No candidates have submitted an application for &ldquo;{jobTitle || 'this position'}&rdquo; yet. Once candidates apply through the talent discovery portal, their dossiers will be listed here.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between text-xs text-slate-500 px-1">
        <span>Showing <strong className="text-slate-800">{applications.length}</strong> candidate applications</span>
        <span className="font-mono text-[11px] text-blue-600 font-bold">Enterprise Applicant Pipeline</span>
      </div>

      <div className="space-y-3">
        {applications.map((app) => {
          const initials = (app.applicantName || 'Candidate')
            .split(' ')
            .map((n) => n[0])
            .join('')
            .slice(0, 2)
            .toUpperCase();

          const tags = app.candidateTags
            ? app.candidateTags.split(',').map((t) => t.trim()).filter(Boolean)
            : [];

          return (
            <div
              key={app.id}
              className="bg-white rounded-2xl p-4 sm:p-5 border border-slate-200/90 shadow-2xs hover:border-blue-400 transition-colors"
            >
              {/* Header: Candidate Identity, Contact, Status */}
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div className="flex items-center gap-3">
                  <div className="w-11 h-11 rounded-xl bg-blue-600 text-white font-bold text-xs flex items-center justify-center shrink-0 shadow-xs">
                    {initials}
                  </div>
                  <div>
                    <div className="flex items-center gap-2">
                      <h4 className="font-bold text-slate-900 text-sm">
                        {app.applicantName || 'Applicant'}
                      </h4>
                      <span className="font-mono text-[10px] text-slate-400">APP-#{app.id}</span>
                    </div>
                    <div className="flex items-center gap-3 text-xs text-slate-500 mt-0.5 flex-wrap">
                      {app.applicantEmail && (
                        <span className="flex items-center gap-1">
                          <Mail className="w-3 h-3 text-slate-400" />
                          {app.applicantEmail}
                        </span>
                      )}
                      {app.candidatePhone && (
                        <>
                          <span>•</span>
                          <span className="flex items-center gap-1 font-mono text-[11px]">
                            <Phone className="w-3 h-3 text-slate-400" />
                            {app.candidatePhone}
                          </span>
                        </>
                      )}
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2">
                  <span className={`px-2.5 py-1 rounded-full text-xs font-bold border ${getStatusBadge(app.status)}`}>
                    {app.status || 'APPLIED'}
                  </span>
                </div>
              </div>

              {/* Sub-meta: Applied Date, Expected Salary, Stage */}
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 mt-3.5 pt-3 border-t border-slate-100 text-xs text-slate-600">
                <div className="flex items-center gap-1.5">
                  <Calendar className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                  <span>Applied {app.appliedDate || (app.createdAt ? String(app.createdAt).slice(0, 10) : 'Recorded')}</span>
                </div>
                {app.salary && (
                  <div className="flex items-center gap-1.5 font-medium text-emerald-700">
                    <DollarSign className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
                    <span>Expected: ₹{(Number(app.salary) / 100000).toFixed(1)}L / yr</span>
                  </div>
                )}
                {app.employmentType && (
                  <div className="flex items-center gap-1.5 font-mono text-[11px] text-slate-500 justify-end">
                    <Clock className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                    <span>{app.employmentType}</span>
                  </div>
                )}
              </div>

              {/* Tags */}
              {tags.length > 0 && (
                <div className="mt-3 flex items-center gap-1.5 flex-wrap">
                  <Tag className="w-3 h-3 text-blue-500 shrink-0" />
                  {tags.map((tag, idx) => (
                    <span
                      key={idx}
                      className="px-2 py-0.5 rounded-md text-[10px] font-semibold bg-blue-50 text-blue-700 border border-blue-200/60"
                    >
                      {tag}
                    </span>
                  ))}
                </div>
              )}

              {/* Cover Letter / Pitch Snippet */}
              {app.coverLetterContent && (
                <div className="mt-3 p-3 bg-slate-50/80 rounded-xl border border-slate-100 text-xs text-slate-700 leading-relaxed">
                  <div className="flex items-center gap-1 font-semibold text-[11px] text-slate-500 mb-1">
                    <FileText className="w-3 h-3 text-slate-400" />
                    <span>Candidate Pitch & Statement</span>
                  </div>
                  <p>{app.coverLetterContent}</p>
                </div>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
};
