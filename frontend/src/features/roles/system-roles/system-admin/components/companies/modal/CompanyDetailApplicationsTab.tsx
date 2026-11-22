import React from 'react';
import { Send, Mail, Calendar, FileText, CheckCircle2, Award } from 'lucide-react';
import { CompanyApplicationItem } from '../../../types/system-admin.types';

export interface CompanyDetailApplicationsTabProps {
  applications: CompanyApplicationItem[];
}

export const CompanyDetailApplicationsTab: React.FC<CompanyDetailApplicationsTabProps> = ({ applications }) => {
  if (applications.length === 0) {
    return (
      <div className="py-12 text-center text-xs text-slate-400 bg-slate-50/50 rounded-2xl border border-dashed border-slate-200">
        <Send className="w-8 h-8 mx-auto mb-2 text-slate-300" />
        <p className="font-semibold text-slate-600">No candidate applications received yet</p>
        <p className="text-[11px] text-slate-400 mt-0.5">When candidates apply to this company's jobs, applications appear here.</p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between text-xs text-slate-500 font-semibold px-1">
        <span>Inbound Applications ({applications.length})</span>
        <span className="font-mono text-[11px]">Hiring Pipeline</span>
      </div>

      <div className="space-y-2.5">
        {applications.map((app) => (
          <div
            key={app.id}
            className="p-3.5 rounded-2xl border border-slate-200/90 bg-white hover:border-blue-300 transition-all shadow-2xs flex flex-col sm:flex-row sm:items-center justify-between gap-3"
          >
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <span className="font-bold text-slate-900 text-xs truncate">{app.candidateName}</span>
                <span className={`px-2 py-0.5 rounded text-[10px] font-bold border ${
                  app.stageClass || 'bg-blue-50 text-blue-700 border-blue-200'
                }`}>
                  {app.stageStatus || 'APPLIED'}
                </span>
                {app.matchPercentage && (
                  <span className="text-[10px] font-bold text-purple-700 bg-purple-50 px-1.5 py-0.2 rounded border border-purple-200 flex items-center gap-0.5">
                    <Award className="w-2.5 h-2.5" />
                    <span>{app.matchPercentage} match</span>
                  </span>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-3 text-[11px] text-slate-500 mt-1 font-mono">
                <span className="font-bold text-slate-700 font-sans">{app.appliedJobTitle || 'General Application'}</span>
                <span className="flex items-center gap-1 text-slate-400">
                  <Mail className="w-3 h-3" />
                  <span>{app.candidateEmail}</span>
                </span>
                {app.experience && (
                  <span className="text-slate-500 font-sans">{app.experience}</span>
                )}
              </div>
            </div>

            <div className="flex items-center gap-3 self-end sm:self-auto text-xs shrink-0 font-mono text-[11px]">
              {app.appliedDate && (
                <span className="text-slate-400 flex items-center gap-1">
                  <Calendar className="w-3 h-3" />
                  <span>{app.appliedDate}</span>
                </span>
              )}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
